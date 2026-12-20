// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.tracker.GeoPoint
import com.google.android.apps.santatracker.tracker.JourneySchedule
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class VillageJourneyNavTest {
    private val start = JourneySchedule.start(2026)
    private val end = start.plusMillis(JourneySchedule.DURATION_MS)
    private val flying = VillageCountdown.at(start)
    private val november = VillageCountdown.at(Instant.parse("2026-11-29T12:00:00Z"))
    private val before = VillageCountdown.at(start.minusMillis(1))
    private val landing = VillageCountdown.at(end)
    private val nextSeason = VillageCountdown.at(JourneySchedule.start(2027))
    private val headers = listOf(Stop.MENU, Stop.SOUND, Stop.CLOCK)
    private val nav = VillageJourneyNav()

    @Test fun fullscreenStaysBetweenExploreAndMailboxAndUpStillBrowsesPins() {
        nav.enter(Stop.MENU, flying)
        assertFalse(nav.exploreFocused)
        assertFalse(nav.mailboxFocused)
        repeat(2) { nav.move(Way.LEFT) }
        assertTrue(nav.exploreFocused)
        assertFalse(nav.mailboxFocused)
        assertNull(nav.center)
        nav.move(Way.UP, 3)
        assertEquals(3, nav.selectedIndex)
        nav.move(Way.DOWN, 3)
        assertTrue(nav.exploreFocused)
        nav.move(Way.RIGHT)
        assertFalse(nav.exploreFocused)
        assertFalse(nav.mailboxFocused)
        repeat(2) { nav.move(Way.RIGHT) }
        assertTrue(nav.mailboxFocused)
        nav.move(Way.LEFT)
        assertFalse(nav.exploreFocused)
        assertFalse(nav.mailboxFocused)
    }

    @Test fun allFourArrowsPanBeforeTheFirstDeliveryAndBackKeepsExploreFocused() {
        val start = GeoPoint(0.0, 0.0)
        nav.enter(Stop.SOUND, flying)
        nav.explore(start, 4, 0L)
        nav.move(Way.DOWN)
        assertTrue(nav.open)
        assertTrue(nav.center!!.lat < 0)
        nav.move(Way.UP, through = 1)
        assertNull(nav.selectedIndex)
        assertEquals(0.0, nav.center!!.lat, 1e-8)
        nav.move(Way.RIGHT)
        val tap = nav.center!!.lng
        assertTrue(tap > 0)
        nav.move(Way.LEFT, repeat = 10)
        assertTrue(nav.center!!.lng < 0)
        assertTrue(nav.leaveSelection())
        assertNull(nav.center)
        assertTrue(nav.exploreFocused)
        assertFalse(nav.leaveSelection())
        nav.move(Way.DOWN)
        assertFalse(nav.open)
        assertFalse(nav.exploreFocused)
    }

    @Test fun zoomKeepsTheCenterAndPanWrapsAtTheDateLineAndStopsAtThePole() {
        nav.enter(Stop.CLOCK, flying)
        nav.explore(GeoPoint(90.0, 179.99), 7, 0L)
        assertEquals(4, nav.zoom)
        nav.move(Way.RIGHT)
        assertTrue(nav.center!!.lng in -180.0..-179.0)
        val center = nav.center
        nav.move(Way.UP)
        assertEquals(center, nav.center)
        for (level in 4 downTo 0) {
            nav.setZoom(level, 100L)
            assertEquals(level, nav.zoom)
            assertEquals(center, nav.center)
        }
        nav.setZoom(-1, 200L)
        assertEquals(0, nav.zoom)
    }

    @Test fun countdownWarnsForFiveSecondsAndResetsForPanningZoomAndReading() {
        nav.enter(Stop.MENU, flying)
        nav.explore(GeoPoint(1.0, 2.0), 2, 100L)
        nav.updateSelection(1, 15_099L, false)
        assertEquals(0, nav.countdownSeconds)
        for (i in 0..4) {
            nav.updateSelection(2, 15_100L + i * 1000, false)
            assertEquals(5 - i, nav.countdownSeconds)
        }
        nav.move(Way.UP, 2, 20_099L)
        assertEquals(0, nav.countdownSeconds)
        nav.updateSelection(3, 40_098L, false)
        assertEquals(1, nav.countdownSeconds)
        nav.setZoom(1, 40_098L)
        assertEquals(0, nav.countdownSeconds)
        nav.updateSelection(4, 60_097L, false)
        assertEquals(1, nav.countdownSeconds)
        nav.updateSelection(5, 120_000L, true)
        assertEquals(0, nav.countdownSeconds)
        nav.updateSelection(5, 139_999L, false)
        assertNotNull(nav.center)
        assertEquals(1, nav.countdownSeconds)
        nav.updateSelection(5, 140_000L, false)
        assertNull(nav.center)
        assertEquals(0, nav.countdownSeconds)
        assertTrue(nav.exploreFocused)
    }

    @Test fun aRestoredPointRequiresTheSameFlightAndDoesNotSurviveLanding() {
        val point = GeoPoint(52.52, 13.405)
        nav.restore(Stop.CLOCK, flying, start.epochSecond, false, exploreFocused = true)
        assertTrue(nav.exploreFocused)
        nav.explore(point, 3, 123L)
        assertEquals(point, nav.center)
        assertEquals(3, nav.zoom)
        nav.sync(landing)
        assertNull(nav.center)
        assertFalse(nav.exploreFocused)
        nav.restore(Stop.CLOCK, nextSeason, start.epochSecond, false, exploreFocused = true)
        nav.explore(point, 3, 123L)
        assertNull(nav.center)
        assertFalse(nav.open)
        nav.enter(Stop.CLOCK, nextSeason)
        nav.explore(GeoPoint(Double.NaN, 0.0), 3, 123L)
        assertNull(nav.center)
        assertFalse(nav.exploreFocused)
    }

    @Test fun onlyTheHeaderOpensTheMapInDecemberBeforeAndDuringTheFlight() {
        for (stop in Stop.values()) {
            assertFalse(nav.enter(stop, november))
            assertFalse(nav.enter(stop, landing))
            assertEquals(stop.name, stop in headers, nav.enter(stop, before))
            nav.close()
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

    @Test fun poleOffersOnlyFullscreenAndDownRestoresTheSameHeader() {
        val village = VillageModel()
        for (header in headers) {
            village.select(header)
            assertTrue(nav.enter(village.focus, before))
            assertTrue(nav.waiting)
            for (way in listOf(Way.LEFT, Way.RIGHT, Way.UP)) {
                nav.move(way, through = 600)
                assertTrue(nav.open)
                assertFalse(nav.exploreFocused)
                assertFalse(nav.mailboxFocused)
                assertNull(nav.selectedIndex)
            }
            assertFalse(nav.leaveSelection())
            nav.move(Way.DOWN)
            assertFalse(nav.open)
            assertFalse(nav.waiting)
            assertEquals(header, village.focus)
        }
    }

    @Test fun poleRestorationCannotRestoreFlightActionsOrAnExplorerPosition() {
        nav.restore(Stop.SOUND, before, start.epochSecond, true, picture = 9, selected = 7)
        assertTrue(nav.waiting)
        assertFalse(nav.mailboxFocused)
        assertEquals(0, nav.lastPicture)
        assertNull(nav.selectedIndex)
        nav.restore(Stop.SOUND, before, start.epochSecond, false, exploreFocused = true)
        nav.explore(GeoPoint(52.52, 13.405), 4, 0)
        assertTrue(nav.waiting)
        assertFalse(nav.exploreFocused)
        assertNull(nav.center)
        nav.restore(Stop.SOUND, before, nextSeason.departure.epochSecond, false)
        assertFalse(nav.open)
    }

    @Test fun takeoffEnablesTheFlightActionsWithoutLeavingTheMap() {
        nav.enter(Stop.CLOCK, before)
        nav.sync(before)
        assertTrue(nav.waiting)
        nav.sync(flying)
        assertTrue(nav.open)
        assertFalse(nav.waiting)
        assertFalse(nav.exploreFocused)
        assertFalse(nav.mailboxFocused)
        nav.move(Way.RIGHT)
        nav.sync(flying)
        assertTrue(nav.mailboxFocused)
        repeat(2) { nav.move(Way.LEFT) }
        assertTrue(nav.exploreFocused)
    }

    @Test fun aClockJumpOutsideTheSeasonClosesThePolePreview() {
        for (clock in listOf(november, landing, nextSeason)) {
            nav.enter(Stop.MENU, before)
            nav.sync(clock)
            assertFalse(nav.open)
            assertFalse(nav.waiting)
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
