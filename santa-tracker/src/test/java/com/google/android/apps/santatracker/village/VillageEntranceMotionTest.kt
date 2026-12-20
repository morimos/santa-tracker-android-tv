// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import org.junit.Assert.assertEquals
import org.junit.Test

class VillageEntranceMotionTest {
    @Test fun buttonsStayPinnedWhileTheArrowDisappearsThenTravelWithTheSquare() {
        assertEquals(1f, villageArrowOpacity(0f), 0f)
        assertEquals(.5f, villageArrowOpacity(75f), 0f)
        assertEquals(0f, villageArrowOpacity(150f), 0f)
        assertEquals(0f, villageArrowOpacity(400f), 0f)
        assertEquals(0f, villageFooterTravel(0f), 0f)
        assertEquals(0f, villageFooterTravel(150f), 0f)
        assertEquals(1f, villageFooterTravel(151f), 0f)
        assertEquals(40f, villageFooterTravel(190f), 0f)
        assertEquals(1f, villageFooterOpacity(villageFooterTravel(190f)), 0f)
    }

    @Test fun bothControlsFadeBeforeReachingTheFixedHeaderInEitherDirection() {
        val cameras = listOf(0f, 530f, 650f, 770f, 1050f, 770f, 650f, 530f, 0f)
        assertEquals(listOf(1f, 1f, .5f, 0f, 0f, 0f, .5f, 1f, 1f),
            cameras.map { villageFooterOpacity(villageFooterTravel(it)) })
    }

    @Test fun dividersAloneDoNotAdvanceEitherLoop() {
        val loops = VillageEntranceLoops()
        loops.advance((MOVIES - VH).toFloat(), 100, true, true, true)
        assertEquals(0f, loops.cinemaProgress, 0f)
        loops.advance((MOVIES - VH + 1).toFloat(), 100, true, true, true)
        assertEquals(3f / 149, loops.cinemaProgress, .00001f)
        loops.advance((TRANSIT - VH).toFloat(), 100, true, true, true)
        assertEquals(0f, loops.stationProgress, 0f)
        loops.advance((TRANSIT - DIVIDER_HEIGHT).toFloat(), 100, true, true, true)
        assertEquals(6f / 149, loops.cinemaProgress, .00001f)
        assertEquals(2.4f / 222, loops.stationProgress, .00001f)
        loops.advance((SCIENCE - DIVIDER_HEIGHT).toFloat(), 100, true, true, true)
        assertEquals(2.4f / 222, loops.stationProgress, .00001f)
    }

    @Test fun eachRoomResumesOnlyItsOwnLoadedAnimation() {
        val loops = VillageEntranceLoops()
        val overlap = TRANSIT - VH / 2f
        loops.advance(overlap, 1000, true, true, false)
        assertEquals(0f, loops.stationProgress, 0f)
        loops.advance(overlap, 1000, true, false, true)
        loops.advance(overlap, 5000, false, true, true)
        loops.advance(0f, 5000, true, true, true)
        assertEquals(30f / 149, loops.cinemaProgress, .00001f)
        assertEquals(24f / 222, loops.stationProgress, .00001f)
        loops.advance(overlap, 500, true, true, true)
        assertEquals(45f / 149, loops.cinemaProgress, .00001f)
        assertEquals(36f / 222, loops.stationProgress, .00001f)
    }

    @Test fun repeatingTheCinemaAndElevatorLoopsHasNoRoundingDrift() {
        val loops = VillageEntranceLoops()
        repeat(149) { loops.advance(MOVIES.toFloat(), 100, true, true, true) }
        repeat(185) { loops.advance(TRANSIT.toFloat(), 50, true, true, true) }
        assertEquals(0f, loops.cinemaProgress, 0f)
        assertEquals(0f, loops.stationProgress, 0f)
    }
}
