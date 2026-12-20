// SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import org.junit.Assert.*
import org.junit.Test

class RecordNavigationTest {
    @Test fun onlySelectableBoardsSuggestAnInitialChoiceAndOnlyFromPlay() {
        val nav = RecordNavigation(0)
        val choices = mutableListOf<Pair<Stop, Int>>()
        repeat(nav.boards.size) {
            val board = nav.current
            nav.launchVariant?.let { choices.add(board.game to it) }
            assertTrue(nav.move(Way.DOWN))
            assertNull(nav.launchVariant)
            assertFalse(nav.move(Way.LEFT))
            assertTrue(nav.move(Way.RIGHT))
            assertNull(nav.launchVariant)
            assertFalse(nav.move(Way.RIGHT))
            assertFalse(nav.move(Way.DOWN))
            assertEquals(board, nav.current)
            assertTrue(nav.move(Way.UP))
            assertEquals(RecordAction.PLAY, nav.action)
            assertEquals(board, nav.current)
            assertTrue(nav.move(Way.RIGHT))
        }
        assertEquals(listOf(Stop.SNOWBALL to 0, Stop.SNOWBALL to 1, Stop.BUILD to 0, Stop.BUILD to 1,
            Stop.SEARCH to 0, Stop.SEARCH to 1, Stop.SEARCH to 2, Stop.SEARCH to 3), choices)
    }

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
