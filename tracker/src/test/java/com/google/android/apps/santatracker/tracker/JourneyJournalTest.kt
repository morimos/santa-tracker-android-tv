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

    @Test fun returnLegKeepsEveryCityUntilLandingAndExcludesBothPoles() {
        val returning = route.at(JourneySchedule.DURATION_MS - 1)
        mail.update(returning)
        journal.show(returning, route.stops.lastIndex)
        assertEquals(600, journal.newest)
        assertEquals(lastCity, journal.selected)
        assertTrue(journal.readable(mail))
        journal.move(Int.MAX_VALUE)
        assertEquals(1, journal.selected)
        journal.move(Int.MIN_VALUE)
        assertEquals(lastCity, journal.selected)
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
        journal.move(10)
        journal.update(landing, review = true)
        assertEquals(lastCity - 10, journal.selected)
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
        assertEquals(1, journal.selected)
        journal.move(-10)
        assertEquals(11, journal.selected)
        repeat(2) { journal.move(-10) }
        assertEquals(22, journal.selected)
        for (invalid in listOf(0, -1, 23)) {
            journal.show(frame, invalid)
            assertEquals(22, journal.selected)
        }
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
