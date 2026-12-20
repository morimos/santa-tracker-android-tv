// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

/** Keys use stable game IDs, never a translated title, enum ordinal or a Christmas year. */
internal data class RecordBoard(val game: Stop, val variant: Int = 0, val timed: Boolean = game == Stop.SEARCH) {
    val key = "${game.asset}.$variant." + if (timed) "time" else "score"

    fun better(value: Int, previous: Int) = if (timed) value < previous else value > previous

    fun format(value: Int): String = when {
        timed -> "%d:%02d.%03d".format(java.util.Locale.ROOT, value / 60000, value / 1000 % 60, value % 1000)
        game == Stop.DODGE -> "$value%"
        game == Stop.SKETCH -> "$value/4"
        else -> value.toString()
    }

    companion object {
        val games = listOf(Stop.BOATLOAD, Stop.MATCHING, Stop.LATLONG, Stop.GUMBALL, Stop.RAILROAD,
            Stop.PRESENT, Stop.EXPRESS, Stop.SNOWBALL, Stop.BUILD, Stop.SKETCH, Stop.JETPACK, Stop.SEARCH,
            Stop.DASH, Stop.SKI, Stop.RACER, Stop.BATTLE, Stop.MERCATOR, Stop.GLIDER, Stop.RUNNER,
            Stop.DODGE, Stop.DROP)

        fun forGame(game: Stop): List<RecordBoard> = when (game) {
            Stop.DASH -> listOf(RecordBoard(game), RecordBoard(game, timed = true))
            Stop.SEARCH -> List(4) { RecordBoard(game, it) }
            Stop.BUILD, Stop.SNOWBALL -> List(2) { RecordBoard(game, it) }
            Stop.DODGE -> List(3) { RecordBoard(game, it + 1) }
            else -> if (game in games) listOf(RecordBoard(game)) else emptyList()
        }
    }
}

internal data class RoundScore(val board: RecordBoard, val value: Int, val player: Int = 0)

/** A result screen can be redrawn indefinitely. Only a new playable round rearms scoring. */
internal class RoundObserver(
    private val game: Stop,
    restored: Boolean,
    private val start: (List<RecordBoard>) -> Unit,
    private val result: (List<RoundScore>) -> Unit
) {
    private val boards = RecordBoard.forGame(game)
    private var current = -1
    var finished = restored
        private set

    var atResult = false
        private set

    fun sample(observe: RoundObserver.() -> Unit) {
        atResult = false
        observe()
    }

    fun playing(variant: Int = 0) {
        if (variant == current && !finished) return
        current = variant
        finished = false
        start(boards.filter { it.variant == variant })
    }

    fun finishRound(value: Int, variant: Int = 0, timeMs: Int = 0, opponent: Int = -1) {
        atResult = true
        if (finished) return
        val board = boards.firstOrNull { it.variant == variant } ?: return
        finished = true
        val duel = game == Stop.BUILD && variant == 1
        val scores = buildList {
            if (value > 0) add(RoundScore(board, value, if (duel) 1 else 0))
            if (duel && opponent > 0) add(RoundScore(board, opponent, 2))
            if (game == Stop.DASH && timeMs > 0) add(RoundScore(boards.last(), timeMs))
        }
        result(scores)
    }
}
