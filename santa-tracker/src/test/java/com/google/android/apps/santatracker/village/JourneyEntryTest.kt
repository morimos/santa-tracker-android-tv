// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.tracker.JourneySchedule
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class JourneyEntryTest {
    private val start = Instant.parse("2026-12-24T10:00:00Z")
    private val end = start.plusMillis(JourneySchedule.DURATION_MS)
    private val entry = JourneyEntry()

    @Test fun villagePreviewHandsOffToFullscreenOnceAndRestoresTheFlightActions() {
        val nav = VillageJourneyNav()
        val before = start.minusMillis(1)
        assertTrue(nav.enter(Stop.MENU, VillageCountdown.at(before)))
        assertEquals(JourneyEntry.Action.NONE, entry.step(before, 0, true))
        nav.sync(VillageCountdown.at(start))
        assertEquals(JourneyEntry.Action.OPEN, entry.step(start, 0, true))
        entry.covered(start, 0)
        val returned = start.plusSeconds(5)
        entry.resumed(returned)
        nav.sync(VillageCountdown.at(returned))
        assertEquals(JourneyEntry.Action.NONE, entry.step(returned, 0, true))
        assertTrue(nav.open)
        assertFalse(nav.waiting)
        nav.move(Way.RIGHT)
        assertTrue(nav.mailboxFocused)
    }

    @Test fun leavingThePoleBeforeLaunchDoesNotConsumeTheAutomaticStart() {
        val early = start.minusSeconds(30)
        val session = 10L
        val clock = VillageCountdown.at(early)
        assertTrue(clock.waiting)
        entry.mark(clock, session)
        entry.covered(early, session)
        entry.resumed(start.minusMillis(1))
        assertEquals(JourneyEntry.Action.OPEN, entry.step(start, session, true))
        assertEquals(JourneyEntry.Action.NONE, entry.step(start.plusSeconds(1), session, true))
    }

    @Test fun watchingTakeoffOnTheMapDoesNotReopenTheTrackerOrOfferItOnReturn() {
        val early = start.minusSeconds(30)
        entry.mark(VillageCountdown.at(early), 0)
        entry.covered(early, 0)
        entry.resumed(start.plusSeconds(3))
        assertEquals(JourneyEntry.Action.NONE, entry.step(start.plusSeconds(4), 0, true))
        assertFalse(VillageCountdown.at(end).waiting)
        assertEquals(JourneyEntry.Action.NONE, entry.step(end, 0, true))
    }

    @Test fun takesOffOnlyOnceAndRestoresTheVillageChoice() {
        assertEquals(JourneyEntry.Action.NONE, entry.step(start.minusMillis(1), 0, true))
        assertEquals(JourneyEntry.Action.OPEN, entry.step(start, 0, true))
        entry.covered(start, 0)
        assertEquals(JourneyEntry.Action.NONE, entry.step(start.plusSeconds(60), 0, true))
        val restored = JourneyEntry(entry.handled)
        assertEquals(JourneyEntry.Action.NONE, restored.step(end.minusMillis(1), 0, true))
        assertEquals(JourneyEntry.Action.NONE, restored.step(end, 0, true))
        assertEquals(JourneyEntry.Action.OPEN, restored.step(JourneySchedule.start(2027), 0, true))
    }

    @Test fun gamesAndDialogsAreNeverInterrupted() {
        entry.covered(start.minusMillis(1), 0)
        assertEquals(JourneyEntry.Action.NONE, entry.step(start, 0, false))
        entry.resumed(start.plusSeconds(8))
        assertEquals(JourneyEntry.Action.OFFER, entry.step(start.plusSeconds(8), 0, true))
        assertEquals(JourneyEntry.Action.NONE, entry.step(start.plusSeconds(9), 0, true))
    }

    @Test fun directAndCurtainLaunchesOfferTheFlightOnceEvenWhenAndroidStopsTheVillageLate() {
        val before = start.minusMillis(1)
        val after = start.plusMillis(1)
        for (animated in listOf(false, true)) {
            val entry = JourneyEntry()
            val launch = entry.onLaunch(before, 8)
            if (animated) {
                // A game curtain spans takeoff. Gallery and cinema launch immediately.
                assertEquals(JourneyEntry.Action.NONE, entry.step(start, 8, false))
            }
            launch()
            entry.covered(after, 8)
            val restored = JourneyEntry(entry.handled, entry.pending)
            restored.resumed(after)
            assertEquals(JourneyEntry.Action.NONE, restored.step(after, 8, false))
            assertEquals(JourneyEntry.Action.OFFER, restored.step(after, 8, true))
            assertTrue(restored.answer(VillageCountdown.at(after), 8))
            assertEquals(JourneyEntry.Action.NONE, restored.step(after, 8, true))
        }
    }

    @Test fun cancelledCurtainNeedsNoVisibleTickBeforeDeparture() {
        val before = start.minusMillis(1)
        for (villageVisible in listOf(false, true)) {
            val entry = JourneyEntry()
            // Back discards the launch callback. Menu, family or records can remain
            // open until after takeoff, with no interactive tick in between.
            entry.onLaunch(before, 0)
            assertNull(entry.pending)
            assertEquals(JourneyEntry.Action.NONE, entry.step(before, 0, villageVisible))
            assertEquals(JourneyEntry.Action.NONE, entry.step(start, 0, false))
            val restored = JourneyEntry(entry.handled, entry.pending)
            assertEquals(JourneyEntry.Action.OPEN, restored.step(start.plusSeconds(1), 0, true))
            assertEquals(JourneyEntry.Action.NONE, restored.step(start.plusSeconds(2), 0, true))
        }
    }

    @Test fun droppingAnotherLaunchDoesNotLoseAnEarlierGameOffer() {
        entry.covered(start.minusMillis(1), 3)
        entry.resumed(start)
        entry.onLaunch(start.plusSeconds(1), 3)
        assertEquals(JourneyEntry.Action.OFFER, entry.step(start.plusSeconds(2), 3, true))
    }

    @Test fun clockCorrectionInVisibleVillageRearmsTheSameSeasonWithoutOnStart() {
        assertEquals(JourneyEntry.Action.OPEN, entry.step(start, 0, true))
        entry.resumed(start.plusSeconds(1))
        assertEquals(JourneyEntry.Action.NONE, entry.step(start.minusSeconds(30), 0, true))
        assertNull(entry.handled)
        assertEquals(JourneyEntry.Action.OPEN, entry.step(start, 0, true))
        assertEquals(JourneyEntry.Action.NONE, entry.step(start.plusMillis(1), 0, true))
    }

    @Test fun preflightTicksBehindTheNorthPoleDoNotRearmItsDeparture() {
        val early = start.minusMillis(1)
        entry.mark(VillageCountdown.at(early), 0)
        assertEquals(JourneyEntry.Action.NONE, entry.step(early, 0, false))
        entry.covered(early, 0)
        entry.resumed(start)
        assertEquals(JourneyEntry.Action.NONE, entry.step(start, 0, true))
    }

    @Test fun aGameCoveringTakeoffSurvivesRecreationBeforeAndDuringTheOffer() {
        entry.covered(start.minusMillis(1), 0)
        // A hidden tick or a late onStop must not overwrite the pending departure.
        entry.step(start.minusMillis(1), 0, false)
        entry.covered(start.plusMillis(1), 0)
        val restored = JourneyEntry(entry.handled, entry.pending)
        restored.resumed(start)
        assertEquals(JourneyEntry.Action.NONE, restored.step(start, 0, false))
        assertEquals(JourneyEntry.Action.OFFER, restored.step(start, 0, true))
        assertEquals(JourneyEntry.Action.NONE, restored.step(start, 0, true))

        val reopened = JourneyEntry(restored.handled, restored.pending)
        assertEquals(JourneyEntry.Action.OFFER, reopened.step(start, 0, true))
        assertTrue(reopened.answer(VillageCountdown.at(start), 0))
        assertFalse(reopened.answer(VillageCountdown.at(start), 0))
        assertNull(reopened.pending)
        val answered = JourneyEntry(reopened.handled, reopened.pending)
        assertEquals(JourneyEntry.Action.NONE, answered.step(start.plusSeconds(5), 0, true))
    }

    @Test fun landingInvalidatesAnOfferEvenBeforeTheNextHiddenTick() {
        entry.covered(start.minusSeconds(1), 0)
        val last = end.minusMillis(1)
        assertEquals(JourneyEntry.Action.OFFER, entry.step(last, 0, true))
        assertTrue(entry.offers(VillageCountdown.at(last), 0))
        assertFalse(entry.answer(VillageCountdown.at(end), 0))
        assertFalse(entry.offers(VillageCountdown.at(end), 0))
        assertEquals(JourneyEntry.Action.NONE, entry.step(end, 0, false))
        assertNull(entry.pending)
        assertEquals(JourneyEntry.Action.OPEN, entry.step(JourneySchedule.start(2027), 0, true))
    }

    @Test fun aDifferentPreviewOrClockRewindCannotAcceptTheOldOffer() {
        val before = start.minusMillis(1)
        entry.covered(before, 42)
        assertEquals(JourneyEntry.Action.OFFER, entry.step(start, 42, true))
        assertFalse(entry.answer(VillageCountdown.at(start), 43))
        assertFalse(entry.answer(VillageCountdown.at(before), 42))
        assertEquals(JourneyEntry.Action.NONE, entry.step(before, 42, false))
        assertNull(entry.pending)
        assertEquals(JourneyEntry.Action.OPEN, entry.step(start, 42, true))

        val fresh = JourneyEntry()
        fresh.covered(before, 42)
        assertEquals(JourneyEntry.Action.OPEN, fresh.step(start, 43, true))
    }

    @Test fun returningFromTheGameBeforeTakeoffRearmsAutomaticEntry() {
        val before = start.minusMillis(1)
        entry.covered(before, 0)
        val restored = JourneyEntry(entry.handled, entry.pending)
        restored.resumed(before)
        assertNull(restored.pending)
        assertEquals(JourneyEntry.Action.OPEN, restored.step(start, 0, true))
    }

    @Test fun launchingDuringTravelAndEachNewPreviewOpenImmediately() {
        assertEquals(JourneyEntry.Action.OPEN, entry.step(end.minusMillis(1), 0, true))
        assertEquals(JourneyEntry.Action.OPEN, entry.step(start.plusSeconds(2), 42, true))
        assertEquals(JourneyEntry.Action.NONE, entry.step(start.plusSeconds(3), 42, true))
        assertEquals(JourneyEntry.Action.OPEN, entry.step(start, 43, true))
        assertEquals(JourneyEntry.Action.NONE, JourneyEntry().step(end, 0, true))
    }
}
