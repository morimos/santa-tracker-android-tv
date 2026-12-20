/* Licensed under Apache-2.0. */
package com.google.android.apps.santatracker.village

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VillageFocusSoundTest {
    @Test fun oneCuePerRealFocusChange() {
        val sound = VillageFocusSound()
        assertNull(sound.take())
        assertEquals(90L, sound.move(Stop.SELFIE, 0))
        assertNull(sound.move(Stop.SELFIE, 50))
        assertEquals(Stop.SELFIE, sound.take())
        assertNull(sound.take())
        assertNull(sound.move(Stop.SELFIE, 800))
        assertEquals(90L, sound.move(Stop.ELF, 900))
        assertEquals(Stop.ELF, sound.take())
    }

    @Test fun quickScrollingReplacesThePendingCardAndWaitsForRelease() {
        val sound = VillageFocusSound()
        sound.move(Stop.CODE, 400)
        assertEquals(250L, sound.move(Stop.GUMBALL, 470))
        assertEquals(250L, sound.move(Stop.RAILROAD, 670))
        assertEquals(250L, sound.move(Stop.CODE, 870))
        assertEquals(Stop.CODE, sound.take())
        assertNull(sound.take())
        assertEquals(90L, sound.move(Stop.RAILROAD, 1200))
    }

    @Test fun cancelDiscardsPendingAudioAndResetsSelection() {
        val sound = VillageFocusSound()
        sound.move(Stop.MERCATOR, 100)
        sound.move(Stop.GLIDER, 150)
        sound.cancel()
        assertNull(sound.take())
        assertEquals(90L, sound.move(Stop.GLIDER, 190))
        assertEquals(Stop.GLIDER, sound.take())
    }

    @Test fun differentCardsWithTheSameGenericClipAreDistinctTargets() {
        val sound = VillageFocusSound()
        sound.move(Stop.MATCHING, 100)
        assertEquals(Stop.MATCHING, sound.take())
        sound.move(Stop.POSTCARD, 500)
        assertEquals(Stop.POSTCARD, sound.take())
        assertEquals(.2f, VillageFocusSound.volume(Stop.MATCHING), 0f)
        assertEquals(.2f, VillageFocusSound.volume(Stop.BUILD), 0f)
    }

    @Test fun appliesKlangLevelsWithinSoundPoolRange() {
        assertEquals(.89336f, VillageFocusSound.volume(Stop.SKETCH), .00001f)
        assertEquals(.1262f, VillageFocusSound.volume(Stop.GIVING), .00001f)
        assertTrue(Stop.values().all { VillageFocusSound.volume(it) in 0f..1f })
    }
}
