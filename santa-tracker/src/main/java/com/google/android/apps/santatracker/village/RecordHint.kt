// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

/** Free space on the 1600 × 900 stage during both the opening and play. Null left centers the hint. */
internal data class RecordHint(val top: Int, val maxWidth: Int = 240, val left: Int? = 80)

internal fun recordHint(game: Stop): RecordHint = when (game) {
    // Between Back or the scoreboard on the left and Pause on the right.
    Stop.SKI -> RecordHint(46, 410, null)
    Stop.DASH -> RecordHint(46, 480, null)
    // Keep the dispenser and the moving score panel clear.
    Stop.GUMBALL, Stop.PRESENT -> RecordHint(144)
    Stop.SEARCH, Stop.BUILD -> RecordHint(124)
    Stop.SKETCH -> RecordHint(124, 180)
    Stop.JETPACK, Stop.GLIDER, Stop.BATTLE -> RecordHint(180)
    // Beyond the last column marker, below the full-width score bar.
    Stop.LATLONG -> RecordHint(108, 136, 1384)
    Stop.DODGE -> RecordHint(46, 200)
    Stop.BOATLOAD, Stop.MATCHING, Stop.RAILROAD, Stop.EXPRESS, Stop.SNOWBALL,
    Stop.RACER, Stop.MERCATOR, Stop.RUNNER, Stop.DROP -> RecordHint(46)
    else -> error("No record hint for $game")
}

// Ski and Penguin keep their Back control at the top even after a run ends.
internal fun recordAtBottom(game: Stop, brief: Boolean): Boolean =
    !brief && (game == Stop.SKI || game == Stop.DASH)
