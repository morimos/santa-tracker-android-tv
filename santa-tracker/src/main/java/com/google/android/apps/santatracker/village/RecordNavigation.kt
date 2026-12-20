// SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

internal enum class RecordAction { PLAY, CLEAR_BOARD, CLEAR_ALL }

internal class RecordNavigation(initial: Int) {
    val boards = RecordBoard.games.flatMap(RecordBoard::forGame)
    var page = initial.coerceIn(boards.indices)
        private set
    val current get() = boards[page]
    var action = RecordAction.PLAY
        private set
    // Only genuine choices on a game's start screen can be preselected.
    // Dodge levels and Penguin's scoring metrics are never entry points.
    val launchVariant: Int?
        get() = when (current.game) {
            Stop.SEARCH, Stop.SNOWBALL, Stop.BUILD -> current.variant.takeIf { action == RecordAction.PLAY }
            else -> null
        }

    fun move(way: Way): Boolean {
        val old = action
        when (way) {
            Way.UP -> action = RecordAction.PLAY
            Way.DOWN -> if (action == RecordAction.PLAY) action = RecordAction.CLEAR_BOARD
            Way.LEFT, Way.RIGHT -> if (action == RecordAction.PLAY) {
                page = Math.floorMod(page + if (way == Way.LEFT) -1 else 1, boards.size)
                return true
            } else action = if (way == Way.LEFT) RecordAction.CLEAR_BOARD else RecordAction.CLEAR_ALL
        }
        return action != old
    }

    fun back(): Boolean {
        if (action == RecordAction.PLAY) return false
        action = RecordAction.PLAY
        return true
    }
}
