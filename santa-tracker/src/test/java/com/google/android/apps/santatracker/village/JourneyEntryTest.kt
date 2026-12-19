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
