// SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import org.junit.Assert.*
import org.junit.Test

class RecordNavigationTest {
    @Test fun everyBoardIsOneStepFromPlayAndBackNeverClears() {
        val nav = RecordNavigation(-1)
        val seen = mutableSetOf<RecordBoard>()
        repeat(nav.boards.size) {
            assertEquals(RecordAction.PLAY, nav.action)
            assertTrue(seen.add(nav.current))
            assertTrue(nav.move(Way.DOWN))
            assertEquals(RecordAction.CLEAR_BOARD, nav.action)
            assertTrue(nav.move(Way.RIGHT))
            assertEquals(RecordAction.CLEAR_ALL, nav.action)
            assertTrue(nav.back())
            assertFalse(nav.back())
            assertTrue(nav.move(Way.RIGHT))
        }
        assertEquals(29, seen.size)
        assertEquals(0, nav.page)
        nav.move(Way.LEFT)
        assertEquals(nav.boards.last(), nav.current)
        assertEquals(nav.current, RecordNavigation(1000).current)
    }
}
