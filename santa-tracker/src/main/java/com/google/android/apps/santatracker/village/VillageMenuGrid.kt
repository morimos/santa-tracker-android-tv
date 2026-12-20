/* Licensed under Apache-2.0.
 * Native TV adaptation of Google Santa Tracker Web, Copyright 2020 Google LLC.
 * Source: static/src/elements/santa-cardnav.js. */
package com.google.android.apps.santatracker.village

internal data class MenuTile(val stop: Stop, val row: Int, val column: Int, val span: Int)

/** Navigation for the menu overlay. Village sections keep their own focus and ordering. */
internal class VillageMenuGrid(initial: Stop = Stop.SELFIE) {
    companion object {
        const val COLUMNS = 6

        // Stable offline order for the available TV cards. Film previews occupy two cells.
        private val layout = pack(listOf(
            Stop.LIGHT, Stop.SELFIE, Stop.BOOK, Stop.BOOGIE, Stop.JETPACK,
            Stop.JAM, Stop.SNOWBALL, Stop.ELF, Stop.EXPRESS, Stop.CODE, Stop.BATTLE,
            Stop.DASH, Stop.RAILROAD, Stop.BUILD, Stop.LOG, Stop.DROP,
            Stop.GUMBALL, Stop.PRESENT, Stop.GLIDER, Stop.SKETCH, Stop.CANVAS, Stop.GIVING,
            Stop.PENGUIN, Stop.TRADITIONS, Stop.SEARCH, Stop.TRANSLATIONS, Stop.RUNNER,
            Stop.SNOWBOX, Stop.MERCATOR, Stop.SKI, Stop.RACER, Stop.DODGE
        ) + playroomCards)

        internal fun pack(order: List<Stop>): List<MenuTile> = buildList {
            val pending = order.toMutableList()
            var cell = 0
            while (pending.isNotEmpty()) {
                val column = cell % COLUMNS
                // Fill a final single cell with the next narrow card, never split a film.
                val index = if (column == COLUMNS - 1) pending.indexOfFirst { it !in films } else 0
                if (index < 0) {
                    cell++
                    continue
                }
                val stop = pending.removeAt(index)
                val span = if (stop in films) 2 else 1
                add(MenuTile(stop, cell / COLUMNS, column, span))
                cell += span
            }
        }
    }

    val tiles: List<MenuTile> = layout
    val rowCount: Int = tiles.last().row + 1
    var focused: MenuTile = tiles.firstOrNull { it.stop == initial } ?: tiles.first { it.stop == Stop.SELFIE }
        private set
    private var preferredColumn = focused.column

    fun select(stop: Stop) {
        if (focused.stop == stop) return
        focused = tiles.firstOrNull { it.stop == stop } ?: return
        preferredColumn = focused.column
    }

    /** Return false at the edges so the host can move up into the header. */
    fun move(way: Way): Boolean {
        val next = when (way) {
            Way.LEFT -> tiles.firstOrNull { it.row == focused.row && it.column + it.span == focused.column }
            Way.RIGHT -> tiles.firstOrNull { it.row == focused.row && it.column == focused.column + focused.span }
            Way.UP, Way.DOWN -> {
                val row = focused.row + if (way == Way.UP) -1 else 1
                // Keep the intended column through wide cards and the incomplete last row.
                tiles.lastOrNull { it.row == row && it.column <= preferredColumn }
            }
        } ?: return false
        if (way == Way.LEFT) preferredColumn = next.column + next.span - 1
        if (way == Way.RIGHT) preferredColumn = next.column
        focused = next
        return true
    }
}
