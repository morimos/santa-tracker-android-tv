/* Licensed under Apache-2.0.
 * Native TV adaptation of Google Santa Tracker Web, Copyright 2020 Google LLC.
 * Source: static/src/elements/santa-cardnav.js. */
package com.google.android.apps.santatracker.village

internal data class MenuTile(val stop: Stop, val row: Int, val column: Int, val span: Int)

/** Artwork format is independent of the shading used for readable captions. */
internal fun Stop.menuArtPath(): String {
    val extension = when (this) {
        in collectionCards -> "webp"
        in films, in pictureCards -> "png"
        else -> "json"
    }
    return "dorf/$asset.$extension"
}

internal enum class VillageMenuAction { LANGUAGE, FAMILY, CREDITS }

/** Navigation for the menu overlay. Village sections keep their own focus and ordering. */
internal class VillageMenuGrid(
    initial: Stop = Stop.SELFIE,
    savedColumn: Int? = null,
    savedAction: VillageMenuAction? = null
) {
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
        ) + playroomCards + collectionCards)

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
    // A card in the short row can have been reached from any column to its right.
    var preferredColumn = savedColumn?.takeIf { column ->
        column in 0 until COLUMNS && tiles.lastOrNull { it.row == focused.row && it.column <= column } == focused
    } ?: focused.column
        private set
    var action = savedAction?.takeIf { focused.row == rowCount - 1 }
        private set

    fun select(stop: Stop) {
        action = null
        if (focused.stop == stop) return
        focused = tiles.firstOrNull { it.stop == stop } ?: return
        preferredColumn = focused.column
    }

    fun enterFooter(): Boolean {
        if (action != null || focused.row != rowCount - 1) return false
        // The three links each sit below a pair of the six grid columns.
        action = VillageMenuAction.entries[focused.column / 2]
        return true
    }

    fun select(item: VillageMenuAction) {
        if (action != null) action = item
    }

    /** Return false at the edges so the host can move up into the header. */
    fun move(way: Way): Boolean {
        val current = action
        if (current != null) {
            // Moving along the footer never changes the return card or the column above it.
            action = when (way) {
                Way.UP -> null
                Way.DOWN -> return false
                Way.LEFT -> VillageMenuAction.values().getOrNull(current.ordinal - 1) ?: return false
                Way.RIGHT -> VillageMenuAction.values().getOrNull(current.ordinal + 1) ?: return false
            }
            return true
        }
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
