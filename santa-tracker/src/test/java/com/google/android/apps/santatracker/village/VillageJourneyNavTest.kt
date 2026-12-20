// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.tracker.JourneySchedule
import org.junit.Assert.*
import org.junit.Test

class VillageJourneyNavTest {
    private val start = JourneySchedule.start(2026)
    private val end = start.plusMillis(JourneySchedule.DURATION_MS)
    private val flying = VillageCountdown.at(start)
    private val before = VillageCountdown.at(start.minusMillis(1))
    private val landing = VillageCountdown.at(end)
    private val nextSeason = VillageCountdown.at(JourneySchedule.start(2027))
    private val headers = listOf(Stop.MENU, Stop.SOUND, Stop.CLOCK)
    private val nav = VillageJourneyNav()

    @Test fun onlyUpFromTheHeaderCanEnterDuringTheFlight() {
        for (stop in Stop.values()) {
            assertFalse(nav.enter(stop, before))
            assertFalse(nav.enter(stop, landing))
            assertEquals(stop.name, stop in headers, nav.enter(stop, flying))
            nav.close()
        }
        val village = VillageModel()
        village.select(village.move(Way.UP))
        for (header in headers) {
            assertEquals(header, village.focus)
            assertTrue(nav.enter(village.focus, flying))
            assertFalse(nav.mailboxFocused)
            nav.move(Way.RIGHT)
            nav.move(Way.DOWN)
            assertFalse(nav.open)
            assertEquals(header, village.focus)
            assertEquals(Stop.PLAY, village.move(Way.DOWN))
            village.select(village.move(Way.RIGHT))
        }
    }

    @Test fun upKeepsTheSelectedActionBeforeTheFirstArrival() {
        nav.move(Way.RIGHT)
        nav.move(Way.UP, 1)
        assertNull(nav.selectedIndex)
        assertFalse(nav.mailboxFocused)
        assertTrue(nav.enter(Stop.CLOCK, flying))
        nav.move(Way.LEFT)
        assertFalse(nav.mailboxFocused)
        repeat(2) { nav.move(Way.RIGHT) }
        nav.move(Way.UP)
        assertNull(nav.selectedIndex)
        assertFalse(nav.enter(Stop.CLOCK, flying))
        assertTrue(nav.mailboxFocused)
        nav.move(Way.LEFT)
        assertFalse(nav.mailboxFocused)
        assertTrue(nav.open)
    }

    @Test fun browseOnlyDeliveredCitiesAndRestoreEitherAction() {
        for (mailbox in listOf(false, true)) {
            assertTrue(nav.enter(Stop.MENU, flying))
            if (mailbox) nav.move(Way.RIGHT)
            nav.move(Way.UP, 2)
            assertEquals(2, nav.selectedIndex)
            nav.move(Way.RIGHT, 2)
            assertEquals(2, nav.selectedIndex)
            repeat(2) { nav.move(Way.LEFT, 2) }
            assertEquals(1, nav.selectedIndex)
            nav.updateSelection(3, 500L, reading = false)
            assertEquals(1, nav.selectedIndex)
            repeat(2) { nav.move(Way.RIGHT, 3, 600L) }
            assertEquals(3, nav.selectedIndex)
            nav.move(Way.DOWN, 3, 700L)
            assertNull(nav.selectedIndex)
            assertTrue(nav.open)
            assertEquals(mailbox, nav.mailboxFocused)
            nav.move(Way.UP, 600)
            assertEquals(600, nav.selectedIndex)
            assertTrue(nav.leaveSelection())
            assertFalse(nav.leaveSelection())
            assertEquals(mailbox, nav.mailboxFocused)
            nav.move(Way.DOWN)
            assertFalse(nav.open)
        }
    }

    @Test fun readingAndInputAtTheListEdgeRestartTheTwentySecondDelay() {
        nav.enter(Stop.CLOCK, flying)
        nav.move(Way.RIGHT)
        nav.move(Way.UP, 1, 100L)
        nav.move(Way.RIGHT, 1, 15_000L)
        nav.updateSelection(1, 34_999L, reading = false)
        assertEquals(1, nav.selectedIndex)
        nav.updateSelection(5, 90_000L, reading = true)
        nav.updateSelection(5, 109_999L, reading = false)
        assertEquals(1, nav.selectedIndex)
        nav.updateSelection(5, 110_000L, reading = false)
        assertNull(nav.selectedIndex)
        assertTrue(nav.open)
        assertTrue(nav.mailboxFocused)
    }

    @Test fun restoredPinMustStillBeDeliveredEvenWhileReading() {
        nav.restore(Stop.CLOCK, flying, start.epochSecond, false, selected = 2, now = 50_000L)
        nav.updateSelection(3, 50_001L, reading = false)
        assertEquals(2, nav.selectedIndex)
        nav.updateSelection(1, 50_002L, reading = true)
        assertNull(nav.selectedIndex)
        nav.restore(Stop.CLOCK, flying, start.epochSecond, true, selected = 0)
        assertNull(nav.selectedIndex)
        nav.restore(Stop.CLOCK, nextSeason, start.epochSecond, true, selected = 2)
        assertNull(nav.selectedIndex)
    }

    @Test fun backFromMailboxFocusLeavesEveryGameColumnIntact() {
        for (section in villageSections) for (card in section.cards) {
            val village = VillageModel().apply { select(card) }
            val previous = village.move(Way.UP)
            assertFalse(nav.enter(card, flying))
            village.select(Stop.MENU)
            assertTrue(nav.enter(village.focus, flying))
            nav.move(Way.RIGHT)
            nav.close()
            assertEquals(Stop.MENU, village.focus)
            assertEquals(card, village.back())
            village.select(village.move(Way.DOWN))
            assertEquals(card, village.focus)
            assertEquals(previous, village.move(Way.UP))
        }
    }

    @Test fun aClockJumpOrLandingClearsBothFocusAndSeason() {
        for (clock in listOf(before, landing, nextSeason)) {
            assertTrue(nav.enter(Stop.SOUND, flying))
            nav.move(Way.RIGHT)
            nav.move(Way.UP, 2)
            nav.sync(VillageCountdown.at(end.minusMillis(1)))
            assertEquals(2, nav.selectedIndex)
            assertTrue(nav.mailboxFocused)
            assertEquals(start.epochSecond, nav.departure)
            nav.sync(clock)
            assertFalse(nav.open)
            assertNull(nav.selectedIndex)
            assertFalse(nav.mailboxFocused)
            assertEquals(0L, nav.departure)
            nav.sync(flying)
            assertFalse(nav.open)
        }
    }

    @Test fun rememberTheLastDeliveryOnlyWithinOneVillagePreview() {
        assertTrue(nav.enter(Stop.MENU, flying))
        nav.lastPicture = 2
        nav.move(Way.RIGHT)
        nav.restore(Stop.MENU, flying, nav.departure, nav.mailboxFocused, nav.lastPicture)
        assertEquals(2, nav.lastPicture)
        nav.move(Way.DOWN)
        assertTrue(nav.enter(Stop.MENU, flying))
        assertEquals(0, nav.lastPicture)
        nav.restore(Stop.MENU, nextSeason, start.epochSecond, true, 2)
        assertEquals(0, nav.lastPicture)
    }

    @Test fun recreationRequiresAHeaderAndTheSameActiveJourney() {
        for (mailbox in listOf(false, true)) {
            nav.restore(Stop.CLOCK, flying, start.epochSecond, mailbox)
            assertTrue(nav.open)
            assertEquals(mailbox, nav.mailboxFocused)
        }
        nav.restore(Stop.CLOCK, nextSeason, start.epochSecond, true)
        assertFalse(nav.open)
        assertFalse(nav.mailboxFocused)
        nav.restore(Stop.CLOCK, landing, start.epochSecond, true)
        assertFalse(nav.open)
        nav.restore(Stop.PLAY, flying, start.epochSecond, true)
        assertFalse(nav.open)
        nav.restore(Stop.MENU, flying, 0L, true)
        assertFalse(nav.open)
    }
}
