// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import kotlin.math.abs
import kotlin.math.log10
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TvSoundLevelsTest {
    // Measured mean-square levels of the bundled PCM tracks in dBFS, before app gain.
    private fun playback(db: Double, gain: Float) = db + 20 * log10(gain.toDouble())

    @Test fun dancingStaysWithinThreeDecibelsOfEditingInEachLessonSet() {
        val edit = listOf(-20.03, -16.47, -17.54)
        val dance = listOf(-9.18, -8.59, -8.59)
        for (i in edit.indices) {
            val jump = playback(dance[i], TvSoundLevels.boogieMusic(true)) -
                playback(edit[i], TvSoundLevels.boogieMusic(false))
            assertTrue("Boogie stage ${i + 1} jumps by $jump dB", abs(jump) <= 3.0)
        }
    }

    @Test fun mainTracksStayCloseToTheCommonGameTheme() {
        val game = playback(-12.45, .26f) // rail_game
        for (db in listOf(-8.58, -8.79, -8.43, -12.93)) {
            assertTrue(abs(playback(db, TvSoundLevels.BATTLE_MAIN) - game) <= 4.0)
        }
        assertEquals(TvSoundLevels.BATTLE_LAYER, 12 * TvSoundLevels.BATTLE_FADE_STEP, .00001f)
    }

    @Test fun prominentCuesLeaveRoomForMusic() {
        val win = playback(-16.66, TvSoundLevels.boogieCue(BoogieCue.WIN))
        assertTrue(win <= -21.0)
        assertTrue(playback(-15.59, TvSoundLevels.LEVEL) <= -21.0)
        assertTrue(playback(-9.05, TvSoundLevels.battleCue(BattleCue.MEGA_IN)) <= -21.0)
        assertTrue(playback(-10.43, TvSoundLevels.battleCue(BattleCue.MEGA_OUT)) <= -21.0)
        assertTrue(BoogieCue.values().all { TvSoundLevels.boogieCue(it) in 0f..1f })
        assertTrue(BattleCue.values().all { TvSoundLevels.battleCue(it) in 0f..1f })
    }

    @Test fun loudMenuEffectsStayCloseToTheGenericTap() {
        val generic = playback(-16.61, VillageFocusSound.volume(Stop.MATCHING)) // Loudest 100 ms
        assertTrue(abs(playback(-10.85, VillageFocusSound.volume(Stop.GUMBALL)) - generic) < 3)
        assertTrue(abs(playback(-14.04, VillageFocusSound.volume(Stop.CANVAS)) - generic) < 3)
    }
}
