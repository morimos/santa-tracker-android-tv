// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class JourneyJournalTest {
    private val data = File("src/main/assets/tracker")
    private val route = SantaRoute.read(data.resolve("route.tsv").inputStream())
    private val mail = JourneyMailbox(route, data.resolve("postcards/index.tsv").inputStream())
    private val journal = JourneyJournal(route)
    private val lastCity = route.stops.lastIndex - 1

    private fun advance(elapsed: Long) {
        val frame = route.at(elapsed)
        mail.update(frame)
        journal.update(frame)
    }

    private fun assertClosed() {
        assertFalse(journal.open)
        assertEquals(0, journal.newest)
        assertEquals(0, journal.selected)
        assertFalse(journal.readable(mail))
    }

    @Test fun recentEventsFollowTheClockInBothDirectionsWithoutOpeningTheJournal() {
        val source = JourneyTimeline(route, emptySet(), null).entries
        val end = JourneySchedule.DURATION_MS
        // Seek to each release, then back a millisecond, including in-flight gift milestones.
        for (at in source.map { it.at }.distinct()) {
            for (time in listOf(at, at - 1)) {
                val expected = if (time == end) emptyList() else
                    source.filter { it.at <= time }.takeLast(3).asReversed()
                assertEquals("at $time", expected, journal.recent(route.at(time)))
            }
        }
        assertClosed()
    }

    @Test fun recentRowsAreReusedUntilAnEventOrHomeChange() {
        val events = JourneyJournal(route, setOf("de"))
        val berlin = route.stops[218]
        events.selectHome(218)
        val rows = events.recent(route.at(berlin.arrival))
        assertEquals(listOf(JournalKind.HOME, JournalKind.FACT, JournalKind.CITY), rows.map { it.kind })
        assertTrue(rows.all { it.stop == 218 })
        // Flight to Potsdam changes the dashboard, but its mail is still locked.
        assertSame(rows, events.recent(route.at(berlin.departure)))
        events.selectHome(217)
        val changed = events.recent(route.at(berlin.arrival))
        assertEquals(JournalKind.FACT, changed.first().kind)
        assertEquals(217, changed.single { it.kind == JournalKind.HOME }.stop)
        events.selectHome(null)
        assertFalse(events.recent(route.at(berlin.arrival)).any { it.kind == JournalKind.HOME })
    }

    @Test fun passiveUpdatesLeaveTheReaderAndPendingTargetAlone() {
        val flight = route.at(0)
        journal.show(flight)
        val preview = journal.entry
        assertEquals(JournalKind.TAKEOFF, journal.recent(flight).single().kind)
        assertTrue(journal.pending)
        assertSame(preview, journal.entry)
        journal.move(1)
        journal.confirm(mail, JourneyFacts(route, emptySet()))
        val reading = journal.entry
        val returning = route.at(JourneySchedule.DURATION_MS - 1)
        assertEquals(JournalKind.LAST_STOP, journal.recent(returning).first().kind)
        assertSame(reading, journal.entry)
        assertEquals(1, journal.position)
        assertTrue(journal.newsOpen)
        journal.close()
        assertEquals(JournalKind.LAST_STOP, journal.recent(returning).first().kind)
        assertClosed()
    }

    @Test fun onlyAnExplicitRequestDuringTheTripOpensTheJournal() {
        journal.show(route.at(-1))
        journal.move(1)
        advance(0)
        assertClosed()
        journal.show(route.at(0))
        assertTrue(journal.open)
        assertEquals(1, journal.newest)
        assertEquals(1, journal.selected)
        assertFalse(journal.readable(mail))
        journal.close()
        advance(route.stops[1].arrival)
        journal.move(-1)
        assertClosed()
        journal.show(route.at(JourneySchedule.DURATION_MS))
        assertClosed()
    }

    @Test fun eachFlightPreviewsOneCityAndEachArrivalUnlocksItsOwnPictureOrNote() {
        for (i in 1..lastCity) {
            val stop = route.stops[i]
            val flight = route.at(stop.arrival - 1)
            mail.update(flight)
            journal.show(flight)
            assertEquals(i, journal.newest)
            assertEquals(i, journal.selected)
            assertFalse(journal.readable(mail))
            advance(stop.arrival)
            assertEquals(i, journal.newest)
            assertTrue(journal.readable(mail))
            mail.show(journal.selected)
            assertEquals(i, mail.selected)
            advance(stop.departure)
            assertEquals(minOf(i + 1, lastCity), journal.newest)
            assertEquals(i, journal.selected)
            assertTrue(journal.readable(mail))
            mail.close()
        }
    }

    @Test fun returnLegKeepsEveryCityAndOnlyTheTakeoffMessageAtThePole() {
        val returning = route.at(JourneySchedule.DURATION_MS - 1)
        mail.update(returning)
        journal.show(returning, route.stops.lastIndex)
        assertEquals(600, journal.newest)
        assertEquals(JournalKind.LAST_STOP, journal.entry?.kind)
        assertEquals(lastCity, journal.selected)
        journal.move(1)
        assertEquals(JournalKind.CITY, journal.entry?.kind)
        assertEquals(lastCity, journal.selected)
        assertTrue(journal.readable(mail))
        journal.move(Int.MAX_VALUE)
        assertEquals(JournalKind.TAKEOFF, journal.entry?.kind)
        journal.move(-1)
        assertEquals(1, journal.selected)
        assertEquals(JournalKind.CITY, journal.entry?.kind)
        journal.move(Int.MIN_VALUE)
        assertEquals(JournalKind.LAST_STOP, journal.entry?.kind)
        advance(JourneySchedule.DURATION_MS)
        assertClosed()
    }

    @Test fun reviewRequiresACompletedFlightEvenAfterAClockChange() {
        val returning = route.at(JourneySchedule.DURATION_MS - 1)
        val landing = route.at(JourneySchedule.DURATION_MS)
        journal.show(returning, review = true)
        assertClosed()
        journal.show(landing, route.stops.lastIndex, review = true)
        assertEquals(lastCity, journal.newest)
        assertEquals(JournalKind.RETURN, journal.entry?.kind)
        journal.move(10)
        val row = journal.entry
        journal.update(landing, review = true)
        assertEquals(10, journal.position)
        assertEquals(row, journal.entry)
        journal.update(returning, review = true)
        assertClosed()
    }

    @Test fun directionalAndPageStepsClampAndRestoreTheMapSelection() {
        val frame = route.at(route.stops[22].arrival)
        journal.show(frame, 18)
        assertEquals(18, journal.selected)
        journal.move(1)
        assertEquals(17, journal.selected)
        journal.move(-1)
        assertEquals(18, journal.selected)
        journal.move(10)
        assertEquals(8, journal.selected)
        journal.move(10)
        assertEquals(JournalKind.TAKEOFF, journal.entry?.kind)
        journal.move(-10)
        assertEquals(9, journal.selected)
        repeat(2) { journal.move(-10) }
        assertEquals(22, journal.selected)
        for (invalid in listOf(0, -1, 23)) {
            journal.show(frame, invalid)
            assertEquals(22, journal.selected)
        }
    }

    @Test fun berlinKeepsThePreviewUnderTheNewHomeMessageAndFactAndRestoresEachReader() {
        val events = JourneyJournal(route, setOf("de"))
        val facts = JourneyFacts(route, setOf("de"))
        events.selectHome(218)
        val berlin = route.stops[218]
        val approach = route.at(berlin.arrival - 1)
        events.show(approach)
        mail.update(approach)
        val preview = events.entry?.key
        assertTrue(events.pending)
        events.confirm(mail, facts)
        assertFalse(mail.open)
        val landed = route.at(berlin.arrival)
        events.update(landed)
        mail.update(landed)
        facts.update(landed, 0L, allowPreview = false)
        assertFalse(events.pending)
        assertEquals(preview, events.entry?.key)
        assertEquals(2, events.position)
        events.confirm(mail, facts)
        assertEquals(218, mail.selected)
        mail.close()
        events.move(-1)
        events.confirm(mail, facts)
        assertEquals("de", facts.selected)
        facts.close()
        events.move(-1)
        events.confirm(mail, facts)
        assertTrue(events.newsOpen)
        val key = events.entry?.key
        assertEquals(JournalKind.HOME, events.entry?.kind)
        events.move(10)
        val departure = route.at(berlin.departure)
        events.update(departure)
        assertEquals(1, events.position)
        assertEquals(key, events.entry?.key)
        events.show(departure, key = key, readingNews = true)
        assertTrue(events.newsOpen)
        assertEquals(key, events.entry?.key)
        events.update(approach)
        assertFalse(events.newsOpen)
        assertTrue(events.pending)
        events.selectHome(null)
        assertFalse(events.open)
        events.show(landed)
        assertEquals(JournalKind.FACT, events.entry?.kind)
    }

    @Test fun rewindClampsTheSelectionAndBothClocksMustAgreeBeforeOpeningMail() {
        val stop = route.stops[10]
        journal.show(route.at(stop.arrival))
        assertFalse(journal.readable(mail))
        advance(JourneySchedule.DURATION_MS - 1)
        assertEquals(10, journal.selected)
        assertTrue(journal.readable(mail))
        journal.update(route.at(stop.arrival - 1))
        assertFalse(journal.readable(mail))
        advance(route.stops[4].departure)
        assertEquals(5, journal.newest)
        assertEquals(5, journal.selected)
        assertFalse(journal.readable(mail))
        journal.move(1)
        assertTrue(journal.readable(mail))
        advance(-1)
        assertClosed()
    }
}
