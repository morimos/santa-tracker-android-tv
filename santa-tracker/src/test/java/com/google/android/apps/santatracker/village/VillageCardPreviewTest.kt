// SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class VillageCardPreviewTest {
    private val preview = VillageCardPreview(Random(57))

    @Test fun eightSecondsBetweenStartsAndOnlyTheArtworkGetsAShortPreview() {
        preview.reset(230)
        assertNull(preview.update(8_229, Stop.ELF, true) { error("Scanned before deadline") })
        val visible = setOf(Stop.SELFIE, Stop.ELF, Stop.BOOK, Stop.LIGHT)
        assertEquals(Stop.SELFIE, preview.update(8_230, Stop.ELF, true, visible::contains))
        val end = preview.nextAt
        assertTrue(end in 9_730L..10_730L)
        assertEquals(Stop.SELFIE, preview.update(end - 1, Stop.ELF, true, visible::contains))
        assertNull(preview.update(end, Stop.ELF, true, visible::contains))
        assertEquals(16_230L, preview.nextAt)
        assertNull(preview.update(16_229, Stop.ELF, true, visible::contains))
        assertEquals(Stop.SELFIE, preview.update(16_230, Stop.ELF, true, visible::contains))
    }

    @Test fun sectionsWithoutAnUnfocusedAnimationStayStill() {
        assertNull(preview.update(8_000, Stop.BOATLOAD, true, playroomCards::contains))
        assertNull(preview.update(16_000, null, true, films::contains))
        assertNull(preview.update(24_000, null, true) { false })
        assertEquals(Stop.BOATLOAD, preview.update(32_000, Stop.POSTCARD, true, playroomCards::contains))
    }

    @Test fun navigationCancelsThePreviewAndStartsANewIdlePeriod() {
        assertNotNull(preview.update(8_000, null, true) { true })
        preview.reset(8_500)
        assertNull(preview.stop)
        assertNull(preview.update(16_499, null, true) { true })
        assertNotNull(preview.update(16_500, null, true) { true })
    }

    @Test fun disablingAnimationsMovingFocusOrLosingVisibilityCancelsImmediately() {
        val onlyCode: (Stop) -> Boolean = { it == Stop.CODE }
        assertEquals(Stop.CODE, preview.update(8_000, null, true, onlyCode))
        assertNull(preview.update(8_050, Stop.CODE, true, onlyCode))
        assertEquals(Stop.CODE, preview.update(16_050, null, true, onlyCode))
        assertNull(preview.update(16_060, null, true) { false })
        assertEquals(Stop.CODE, preview.update(24_060, null, true, onlyCode))
        assertNull(preview.update(24_070, null, false) { error("Scanned while disabled") })
        assertNull(preview.update(32_070, null, false) { error("Scanned while disabled") })
        assertNull(preview.update(40_069, null, true, onlyCode))
        assertEquals(Stop.CODE, preview.update(40_070, null, true, onlyCode))
    }
}
