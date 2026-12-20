// SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class VillageMenuGridTest {
    @Test fun everyTileLoadsItsBundledArtworkRegardlessOfCaptionStyle() {
        val assets = File("src/main/assets")
        val paths = VillageMenuGrid().tiles.map { it.stop.menuArtPath() }
        assertEquals(7, paths.count { it.endsWith(".png") })
        assertEquals(listOf("dorf/avatar_photo.webp", "dorf/winner.webp"), paths.filter { it.endsWith(".webp") })
        assertEquals(29, paths.count { it.endsWith(".json") })
        paths.forEach { path -> assertTrue(path, File(assets, path).length() > 0) }
    }

    @Test fun allVillageCardsAppearExactlyOnceInVisualOrder() {
        val grid = VillageMenuGrid()
        val cards = villageSections.flatMap { it.cards }
        assertEquals(33, grid.tiles.count { it.stop !in films && it.stop !in collectionCards })
        assertEquals(3, grid.tiles.count { it.stop in films })
        assertEquals(cards.sortedBy { it.name }, grid.tiles.map { it.stop }.sortedBy { it.name })
        assertEquals(7, grid.rowCount)
        val rows = grid.tiles.groupBy { it.row }
        assertEquals(listOf(
            "LIGHT SELFIE BOOK BOOGIE JETPACK",
            "JAM SNOWBALL ELF EXPRESS CODE BATTLE",
            "DASH RAILROAD BUILD LOG DROP",
            "GUMBALL PRESENT GLIDER SKETCH CANVAS GIVING",
            "PENGUIN TRADITIONS SEARCH TRANSLATIONS RUNNER",
            "SNOWBOX MERCATOR SKI RACER DODGE BOATLOAD",
            "MATCHING POSTCARD LATLONG PICTURES RECORDS"
        ), rows.values.map { row -> row.joinToString(" ") { it.stop.name } })
        for ((index, row) in rows) {
            var column = 0
            for (tile in row) {
                assertEquals(column, tile.column)
                assertEquals(if (tile.stop in films) 2 else 1, tile.span)
                column += tile.span
            }
            assertEquals(if (index == grid.rowCount - 1) 5 else 6, column)
        }
    }

    @Test fun wideCardsWrapAndTheNextSingleCardFillsTheGap() {
        val firstFive = listOf(Stop.SELFIE, Stop.BOOK, Stop.BOOGIE, Stop.JETPACK, Stop.JAM)
        val order = firstFive + listOf(Stop.LOG, Stop.PENGUIN)
        val filmsOnly = listOf(MenuTile(Stop.LOG, 1, 0, 2), MenuTile(Stop.PENGUIN, 1, 2, 2))
        assertEquals(filmsOnly, VillageMenuGrid.pack(order).drop(5))
        assertEquals(listOf(MenuTile(Stop.DROP, 0, 5, 1)) + filmsOnly,
            VillageMenuGrid.pack(order + Stop.DROP).drop(5))
    }

    @Test fun horizontalMovementVisitsEachCardOnceWithoutWrappingOnKeyRepeat() {
        val grid = VillageMenuGrid()
        for (row in grid.tiles.groupBy { it.row }.values) {
            grid.select(row.first().stop)
            for (tile in row.drop(1)) {
                assertTrue(grid.move(Way.RIGHT))
                assertEquals(tile, grid.focused)
            }
            repeat(10) { assertFalse(grid.move(Way.RIGHT)) }
            assertEquals(row.last(), grid.focused)
            for (tile in row.asReversed().drop(1)) {
                assertTrue(grid.move(Way.LEFT))
                assertEquals(tile, grid.focused)
            }
            repeat(10) { assertFalse(grid.move(Way.LEFT)) }
            assertEquals(row.first(), grid.focused)
        }
    }

    @Test fun verticalRoundTripKeepsEveryColumnAcrossWideCardsAndTheShortFinalRow() {
        val grid = VillageMenuGrid()
        for (start in grid.tiles.filter { it.row == 1 }) {
            grid.select(start.stop)
            fun step(way: Way, row: Int) {
                assertTrue(grid.move(way))
                val column = if (row == 6) minOf(4, start.column) else start.column
                val tile = grid.focused
                assertEquals(row, tile.row)
                assertTrue(column in tile.column until tile.column + tile.span)
                grid.select(tile.stop) // A focus callback must not reset the entry column.
            }
            for (row in 2..6) step(Way.DOWN, row)
            repeat(10) { assertFalse(grid.move(Way.DOWN)) }
            for (row in 5 downTo 0) step(Way.UP, row)
            repeat(10) { assertFalse(grid.move(Way.UP)) }
            step(Way.DOWN, 1)
            assertEquals(start, grid.focused)
        }
    }

    @Test fun horizontalEntryIntoFilmUsesNearestEdgeForTheNextVerticalMove() {
        val grid = VillageMenuGrid()
        assertEquals(Stop.SELFIE, grid.focused.stop)
        assertTrue(grid.move(Way.LEFT))
        assertEquals(Stop.LIGHT, grid.focused.stop)
        assertTrue(grid.move(Way.DOWN))
        assertEquals(Stop.SNOWBALL, grid.focused.stop)
        grid.select(Stop.BUILD)
        assertTrue(grid.move(Way.RIGHT))
        assertEquals(Stop.LOG, grid.focused.stop)
        assertTrue(grid.move(Way.UP))
        assertEquals(Stop.EXPRESS, grid.focused.stop)
        grid.select(Stop.DROP)
        assertTrue(grid.move(Way.LEFT))
        assertEquals(Stop.LOG, grid.focused.stop)
        assertTrue(grid.move(Way.UP))
        assertEquals(Stop.CODE, grid.focused.stop)
    }

    @Test fun selectionRestoresAnyMenuCardAndIgnoresUnrelatedVillageControls() {
        val grid = VillageMenuGrid(Stop.MENU)
        assertEquals(Stop.SELFIE, grid.focused.stop)
        for (tile in grid.tiles) {
            assertEquals(tile, VillageMenuGrid(tile.stop).focused)
            grid.select(tile.stop)
            grid.select(Stop.TOP)
            assertEquals(tile, grid.focused)
        }
    }
}
