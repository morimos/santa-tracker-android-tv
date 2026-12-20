// SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import org.junit.Assert.*
import org.junit.Test

class VillageMenuFooterTest {
    @Test fun onlyTheLastRowEntersTheFooterAndEachCardSelectsTheNearestLink() {
        val entries = mapOf(
            Stop.MATCHING to VillageMenuAction.LANGUAGE,
            Stop.POSTCARD to VillageMenuAction.LANGUAGE,
            Stop.LATLONG to VillageMenuAction.FAMILY,
            Stop.PICTURES to VillageMenuAction.FAMILY,
            Stop.RECORDS to VillageMenuAction.CREDITS
        )
        for (tile in VillageMenuGrid().tiles) {
            val grid = VillageMenuGrid(tile.stop)
            grid.select(VillageMenuAction.FAMILY)
            assertNull(grid.action)
            assertEquals(tile.stop in entries, grid.enterFooter())
            assertEquals(entries[tile.stop], grid.action)
            assertEquals(tile, grid.focused)
        }
    }

    @Test fun linksStayInBoundsAndUpReturnsToTheExactEntryCard() {
        for (start in listOf(Stop.MATCHING, Stop.POSTCARD, Stop.LATLONG) + collectionCards) {
            val grid = VillageMenuGrid(start)
            assertTrue(grid.enterFooter())
            repeat(2) { grid.move(Way.LEFT) }
            assertFalse(grid.move(Way.LEFT))
            assertEquals(VillageMenuAction.LANGUAGE, grid.action)
            assertTrue(grid.move(Way.RIGHT))
            assertEquals(VillageMenuAction.FAMILY, grid.action)
            assertTrue(grid.move(Way.RIGHT))
            assertFalse(grid.move(Way.RIGHT))
            assertFalse(grid.move(Way.DOWN))
            assertFalse(grid.enterFooter())
            assertEquals(VillageMenuAction.CREDITS, grid.action)
            assertTrue(grid.move(Way.UP))
            assertNull(grid.action)
            assertEquals(start, grid.focused.stop)
        }
    }

    @Test fun recreatingOnAnyLinkPreservesTheCardAndAllSixColumnsAboveIt() {
        for (start in VillageMenuGrid().tiles.filter { it.row == 5 }) {
            val grid = VillageMenuGrid(start.stop)
            assertTrue(grid.move(Way.DOWN))
            assertTrue(grid.enterFooter())
            for (link in VillageMenuAction.values()) {
                grid.select(link)
                val restored = VillageMenuGrid(grid.focused.stop, grid.preferredColumn, grid.action)
                assertEquals(link, restored.action)
                assertTrue(restored.move(Way.UP))
                assertNull(restored.action)
                assertEquals(grid.focused, restored.focused)
                restored.select(restored.focused.stop)
                assertTrue(restored.move(Way.UP))
                assertEquals(start, restored.focused)
            }
        }
    }

    @Test fun staleFooterStateCannotStealFocusFromTheGrid() {
        val grid = VillageMenuGrid(Stop.SELFIE, 5, VillageMenuAction.LANGUAGE)
        assertNull(grid.action)
        assertTrue(grid.move(Way.DOWN))
        assertEquals(Stop.ELF, grid.focused.stop)
        grid.select(Stop.LATLONG)
        assertTrue(grid.enterFooter())
        grid.select(Stop.MATCHING)
        assertNull(grid.action)
        assertEquals(Stop.MATCHING, grid.focused.stop)
    }
}
