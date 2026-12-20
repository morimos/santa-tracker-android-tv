// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.tracker.HomeMapSelection

/** The cursor is temporary. Only a separate confirmation of row zero returns a city. */
internal class HomeMapControls(val selection: HomeMapSelection) {
    var row: Int? = null
        private set

    fun move(way: Way, repeat: Int) {
        val dx = when (way) { Way.LEFT -> -1; Way.RIGHT -> 1; else -> 0 }
        val dy = when (way) { Way.UP -> -1; Way.DOWN -> 1; else -> 0 }
        val action = row
        if (action == null) selection.move(dx, dy, repeat)
        else if (repeat % 4 == 0) row = (action + dy).coerceIn(0, 5)
    }

    fun ok(repeat: Int): Int? {
        if (repeat != 0) return null
        when (val action = row) {
            null -> row = 0
            0 -> return selection.nearest
            else -> {
                selection.setZoom(action - 1)
                row = null
            }
        }
        return null
    }

    fun closeActions(): Boolean {
        if (row == null) return false
        row = null
        return true
    }
}
