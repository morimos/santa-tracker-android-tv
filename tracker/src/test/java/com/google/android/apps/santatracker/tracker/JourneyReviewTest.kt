// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class JourneyReviewTest {
    private val data = File("src/main/assets/tracker")
    private val route = SantaRoute.read(data.resolve("route.tsv").inputStream())
    private val journal = JourneyJournal(route)
    private val mail = JourneyMailbox(route, data.resolve("postcards/index.tsv").inputStream())
    private val explorer = JourneyExplorer()
    private val facts = JourneyFacts(route, setOf("de", "uk", "nz"))
    private val review = JourneyReview(route, journal, mail, explorer, facts)
    private val landing = route.at(JourneySchedule.DURATION_MS)
    private val lastCity = route.stops.lastIndex - 1

    private fun restore() {
        review.restore(landing, review.focus, review.zoom, journal.selected, explorer.center,
            mail.selected, mail.flipped, facts.selected)
    }

    @Test fun noEarlyReviewOrCarryOverOfLiveSelections() {
        val flight = route.at(route.stops[2].arrival)
        mail.update(flight)
        journal.show(flight)
        mail.show(2)
        review.restore(flight, JourneyReview.JOURNAL, 2, lastCity, null, lastCity, false)
        review.move(1, 0)
        review.confirm()
        assertFalse(review.summary)
        assertEquals(2, journal.selected)
        assertEquals(2, mail.selected)
        assertFalse(mail.flipped)
        assertFalse(mail.delivered(lastCity))

        review.start(landing)
        assertTrue(review.summary)
        assertFalse(review.back())
        assertTrue(mail.delivered(lastCity))
        review.confirm()
        review.confirm()
        review.start(flight)
        assertFalse(review.summary)
        assertFalse(mail.open)
        assertFalse(journal.open)
        assertFalse(mail.delivered(lastCity))
    }

    @Test fun theJournalOpensAllPicturesAndNotesFromPagoPagoDownToTheFirstCity() {
        review.start(landing)
        assertEquals(JourneyReview.JOURNAL, review.focus)
        assertTrue(review.confirm())
        assertEquals("Pago Pago", route.stops[journal.selected].city)
        var pictures = 0
        var notes = 0
        for (i in lastCity downTo 1) {
            assertTrue(review.confirm())
            assertEquals(i, mail.selected)
            if (mail.picture(i) != null) pictures++ else notes++
            assertTrue(review.back())
            assertEquals(i, journal.selected)
            review.move(0, 1)
        }
        assertEquals(190, pictures)
        assertEquals(410, notes)
        assertEquals(1, journal.selected)
        assertTrue(review.back())
        assertTrue(review.summary)
    }

    @Test fun restoringAnOpenCardPreservesTheUnderlyingJournalRowAndFocus() {
        review.start(landing)
        review.confirm()
        review.move(1, 0)
        review.move(1, 0, repeat = 1)
        assertEquals(lastCity - 10, journal.selected)
        review.confirm()
        review.move(1, 0)
        val letter = mail.selected
        assertNotEquals(journal.selected, letter)
        review.confirm()
        restore()
        assertEquals(letter, mail.selected)
        assertTrue(mail.flipped)
        assertTrue(review.back())
        assertEquals(lastCity - 10, journal.selected)
        assertTrue(review.back())
        assertTrue(review.summary)
        assertEquals(JourneyReview.JOURNAL, review.focus)
    }

    @Test fun mailboxCarouselContainsAllPicturesAndBackReturnsToItsButton() {
        review.start(landing)
        review.move(1, 0)
        review.confirm()
        assertEquals(190, mail.count)
        assertEquals("hilo", mail.picture(mail.selected))
        val pictures = mutableSetOf<Int>()
        repeat(mail.count) {
            assertNotNull(mail.picture(mail.selected))
            assertTrue(pictures.add(mail.selected))
            review.move(1, 0)
        }
        assertEquals("hilo", mail.picture(mail.selected))
        review.confirm()
        restore()
        assertTrue(mail.flipped)
        assertTrue(review.back())
        assertTrue(review.summary)
        assertEquals(JourneyReview.MAILBOX, review.focus)
        assertFalse(review.back())
    }

    @Test fun mapKeepsItsCenterAndZoomUnderALetterAndReturnsToExplore() {
        review.start(landing)
        repeat(2) { review.move(1, 0) }
        review.confirm()
        assertFalse(review.confirm())
        assertEquals(route.mapPoints[lastCity], explorer.center)
        assertEquals(2, review.zoom)
        review.zoomBy(-3)
        assertEquals(0, review.zoom)
        review.zoomBy(5)
        assertEquals(4, review.zoom)
        review.move(1, 0)
        val center = requireNotNull(explorer.center)
        assertTrue(center.lng > route.mapPoints[lastCity].lng)
        val hits = JourneyTargets(route).nearby(center, review.zoom, landing, review = true)
        mail.show(hits.first())
        assertEquals(lastCity, mail.selected)
        review.move(-1, 0)
        review.zoomBy(-1)
        restore()
        assertTrue(mail.open)
        assertTrue(review.back())
        assertEquals(center, explorer.center)
        assertEquals(4, review.zoom)
        assertTrue(review.back())
        assertTrue(review.summary)
        assertEquals(JourneyReview.EXPLORE, review.focus)
        assertFalse(review.back())
    }

    @Test fun landingClosesLiveFactsAndRecapRestoresTheReaderAndItsButton() {
        facts.update(route.at(route.stops[218].arrival), 100L, true)
        facts.show()
        assertEquals("de", facts.selected)
        review.start(landing)
        assertTrue(review.summary)
        assertFalse(facts.open)
        repeat(4) { review.move(1, 0) }
        assertEquals(JourneyReview.FACTS, review.focus)
        restore()
        assertTrue(review.summary)
        assertTrue(review.confirm())
        assertFalse(review.summary)
        assertEquals("uk", facts.selected)
        review.move(1, 0)
        restore()
        assertEquals("de", facts.selected)
        assertTrue(review.confirm())
        assertEquals("de", facts.selected)
        assertTrue(review.back())
        assertTrue(review.summary)
        assertEquals(JourneyReview.FACTS, review.focus)
        assertFalse(review.back())
    }

    @Test fun restoringAPoleNeverSelectsFallbackMail() {
        for (pole in listOf(0, route.stops.lastIndex)) {
            review.restore(landing, JourneyReview.JOURNAL, 2, pole, null, pole, false)
            assertTrue(review.summary)
            review.restore(landing, JourneyReview.MAILBOX, 2, 0, null, pole, false)
            assertTrue(review.summary)
            assertFalse(mail.delivered(pole))
        }
    }
}
