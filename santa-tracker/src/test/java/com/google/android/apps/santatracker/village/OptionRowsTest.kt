// SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OptionRowsTest {
    @Test fun sixWholeRowsStayVisibleAfterRoundingAt720p() {
        val rows = OptionRows(69)
        assertEquals(414, rows.pageHeight)
        assertEquals(0, rows.scrollDelta(0, 5 * 69))
        assertEquals(69, rows.scrollDelta(0, 6 * 69))
        assertEquals(-69, rows.scrollDelta(69, 0))
    }

    @Test fun restoredLanguageAndFiveRowJumpsRevealOnlyTheRowsNeeded() {
        // The system language entry precedes the 46 explicit language choices.
        for (height in listOf(69, 103, 206)) {
            val rows = OptionRows(height)
            var y = 0
            for ((focus, first) in listOf(46 to 41, 41 to 41, 36 to 36, 37 to 36, 42 to 37, 0 to 0)) {
                y += rows.scrollDelta(y, focus * height)
                assertEquals(first * height, y)
                assertTrue(focus * height >= y && (focus + 1) * height <= y + rows.pageHeight)
            }
        }
    }
}
