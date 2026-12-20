// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

/** The grid cursor survives a trip to the action button or the full-screen viewer. */
internal class PictureNavigation(
    focus: Long? = null,
    selected: Collection<Long> = emptyList(),
    selecting: Boolean = false,
    fullscreen: Boolean = false,
    header: Boolean = false
) {
    companion object {
        const val COLUMNS = 4
        const val ROWS = 2
    }

    private var ids = emptyList<Long>()
    private var column = 0
    private val marks = selected.toMutableSet()
    val selected: Set<Long> get() = marks
    var focus = focus
        private set
    var selecting = selecting
        private set
    var fullscreen = fullscreen
        private set
    var header = header
        private set
    var index = 0
        private set
    var firstRow = 0
        private set
    val visible get() = firstRow * COLUMNS until minOf((firstRow + ROWS) * COLUMNS, ids.size)

    fun replace(newestFirst: List<Long>) {
        ids = newestFirst
        val previous = ids.indexOf(focus)
        if (previous < 0) fullscreen = false
        marks.retainAll(ids.toSet())
        if (ids.isEmpty()) {
            selecting = false
            header = false
        }
        val lastStart = (ids.lastIndex / COLUMNS - ROWS + 1).coerceAtLeast(0)
        firstRow = firstRow.coerceAtMost(lastStart)
        seek(if (previous >= 0) previous else index.coerceAtMost(ids.lastIndex).coerceAtLeast(0))
    }

    private fun seek(next: Int, vertical: Boolean = false) {
        index = next
        focus = ids.getOrNull(index)
        if (!vertical) column = index % COLUMNS
        val row = index / COLUMNS
        firstRow = firstRow.coerceIn(row - ROWS + 1, row)
    }

    fun actions() {
        if (focus != null && !fullscreen) header = true
    }

    fun move(way: Way) {
        if (focus == null) return
        if (header) {
            if (way == Way.DOWN) header = false
            return
        }
        val row = index / COLUMNS
        when (way) {
            Way.LEFT -> if (index > 0 && (fullscreen || index % COLUMNS > 0)) seek(index - 1)
            Way.RIGHT -> if (index < ids.lastIndex && (fullscreen || index % COLUMNS < COLUMNS - 1)) seek(index + 1)
            Way.UP -> if (!fullscreen) {
                if (row == 0) actions() else seek((row - 1) * COLUMNS + column, vertical = true)
            }
            Way.DOWN -> if (!fullscreen && (row + 1) * COLUMNS < ids.size) {
                seek(minOf((row + 1) * COLUMNS + column, ids.lastIndex), vertical = true)
            }
        }
    }

    /** A nonempty result requests a confirmation dialog. Navigation itself cannot delete. */
    fun activate(): Set<Long> {
        val id = focus ?: return emptySet()
        when {
            fullscreen -> fullscreen = false
            header && marks.isNotEmpty() -> return marks.toSet()
            header -> {
                header = false
                selecting = !selecting
            }
            selecting -> if (!marks.add(id)) marks.remove(id)
            else -> fullscreen = true
        }
        return emptySet()
    }

    fun back(): Boolean {
        if (!fullscreen && !selecting && !header) return false
        fullscreen = false
        selecting = false
        header = false
        marks.clear()
        return true
    }
}
