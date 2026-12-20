// SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import org.junit.Assert.*
import org.junit.Test

class FamilyGuideTest {
    @Test fun allTenActivitiesAndHelpAreReachableWithoutWrapping() {
        val guide = FamilyGuide()
        assertFalse(guide.move(Way.UP))
        val stops = mutableListOf<Stop>()
        repeat(4) {
            assertFalse(guide.move(Way.LEFT))
            do { stops += guide.card!!.stop } while (guide.move(Way.RIGHT))
            assertTrue(guide.move(Way.DOWN))
        }
        assertEquals(listOf(Stop.CODE, Stop.BOOGIE, Stop.TRADITIONS, Stop.TRANSLATIONS, Stop.MERCATOR,
            Stop.CANVAS, Stop.SNOWBOX, Stop.ELF, Stop.SELFIE, Stop.BOOK), stops)
        assertNull(guide.card)
        assertFalse(guide.move(Way.DOWN))
        assertFalse(guide.move(Way.RIGHT))
        assertFalse(guide.move(Way.LEFT))
    }

    @Test fun restoreRemembersEachTopicAndRejectsBadColumns() {
        val guide = FamilyGuide()
        guide.move(Way.RIGHT)
        guide.move(Way.DOWN)
        assertEquals("family_traditions", guide.card!!.description)
        guide.move(Way.RIGHT)
        guide.move(Way.RIGHT)
        val restored = FamilyGuide(guide.row, guide.selections())
        assertEquals(Stop.MERCATOR, restored.card!!.stop)
        restored.move(Way.UP)
        assertEquals(Stop.BOOGIE, restored.card!!.stop)
        assertEquals(Stop.CODE, FamilyGuide(-1, intArrayOf(-2)).card!!.stop)
        assertNull(FamilyGuide(99).card)
    }
}
