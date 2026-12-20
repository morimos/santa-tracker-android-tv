/* Licensed under Apache-2.0. */
package com.google.android.apps.santatracker.village

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VillageEntranceAudioTest {
    @Test fun squareStartsAtFullVolumeAndFadesToSilence() {
        val height = (PLAYROOM - DIVIDER_HEIGHT).toFloat()
        assertEquals(1f, villageSquareGain(-10f), 0f)
        assertEquals(1f, villageSquareGain(0f), 0f)
        assertEquals(.5f, villageSquareGain(height / 2), .00001f)
        assertEquals(0f, villageSquareGain(height), 0f)
        assertEquals(0f, villageSquareGain(PLAYROOM.toFloat()), 0f)
    }

    @Test fun cinemaAndStationPeakAtCentreAndOverlapOnlyAtTheDivider() {
        val cinemaEnd = TRANSIT - DIVIDER_HEIGHT
        val stationEnd = TRANSIT + MODULE_HEIGHT
        assertEquals(0f, cinemaGain((MOVIES - VH).toFloat()), 0f)
        assertEquals(1f, cinemaGain((MOVIES + cinemaEnd - VH) / 2f), .00001f)
        assertEquals(0f, cinemaGain(cinemaEnd.toFloat()), 0f)
        assertEquals(0f, stationGain((TRANSIT - VH).toFloat()), 0f)
        assertEquals(1f, stationGain((TRANSIT + stationEnd - VH) / 2f), .00001f)
        assertEquals(0f, stationGain(stationEnd.toFloat()), 0f)
        val between = (TRANSIT + cinemaEnd - VH) / 2f
        assertTrue(cinemaGain(between) in .01f..0.99f)
        assertTrue(stationGain(between) in .01f..0.99f)
        assertEquals(0f, cinemaGain(0f) + stationGain(0f), 0f)
        assertEquals(0f, cinemaGain(SCIENCE.toFloat()) + stationGain(SCIENCE.toFloat()), 0f)
    }

    @Test fun cuesFollowSpriteIterationsAndKlangDelays() {
        val cues = VillageSquareCues()
        val expected = mapOf(
            5800L to VillageSquareCues.FOUNTAIN,
            5900L to VillageSquareCues.SKIER,
            8500L to VillageSquareCues.SURPRISE,
            10800L to VillageSquareCues.FOUNTAIN,
            10900L to VillageSquareCues.SKIER,
            13000L to VillageSquareCues.SURPRISE,
            14000L to VillageSquareCues.BIKE,
            15800L to VillageSquareCues.FOUNTAIN,
            15900L to VillageSquareCues.SKIER,
            16500L to VillageSquareCues.SURPRISE,
            20800L to VillageSquareCues.FOUNTAIN,
            20900L to VillageSquareCues.SKIER,
            21000L to VillageSquareCues.SURPRISE
        )
        for (now in 1L..22000L) {
            assertEquals("at $now ms", expected[now] ?: 0, cues.advance(now - 1, now))
        }
    }

    @Test fun droppedFramesCanCrossTwoCuesWithoutRepeatingThem() {
        val cues = VillageSquareCues()
        assertEquals(0, cues.advance(0, 5799))
        assertEquals(VillageSquareCues.FOUNTAIN or VillageSquareCues.SKIER, cues.advance(5799, 5901))
        assertEquals(0, cues.advance(5901, 5901))
        assertEquals(0, cues.advance(5901, 5940))
    }

    @Test fun leavingOrMutingTheSquareDiscardsPendingSounds() {
        val cues = VillageSquareCues()
        cues.advance(0, 5500)
        cues.reset()
        assertEquals(0, cues.advance(5500, 5999))
        cues.advance(5999, 8200)
        cues.reset()
        assertEquals(0, cues.advance(8200, 8500))
        cues.advance(8500, 12999)
        assertEquals(0, cues.advance(12999, 13000))
        cues.advance(13000, 16499)
        assertEquals(VillageSquareCues.SURPRISE, cues.advance(16499, 16500))
    }
}
