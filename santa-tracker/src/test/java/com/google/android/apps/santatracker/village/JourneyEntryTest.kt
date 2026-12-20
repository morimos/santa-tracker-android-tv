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

    @Test fun launchingDuringTravelAndEachNewPreviewOpenImmediately() {
        assertEquals(JourneyEntry.Action.OPEN, entry.step(end.minusMillis(1), 0, true))
        assertEquals(JourneyEntry.Action.OPEN, entry.step(start.plusSeconds(2), 42, true))
        assertEquals(JourneyEntry.Action.NONE, entry.step(start.plusSeconds(3), 42, true))
        assertEquals(JourneyEntry.Action.OPEN, entry.step(start, 43, true))
        assertEquals(JourneyEntry.Action.NONE, JourneyEntry().step(end, 0, true))
    }
}
