// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import kotlin.math.abs
import kotlin.math.min

/** Photos move along a single curved cord. All coordinates use the 1600 × 900 stage. */
internal class CinemaElvesRail {
    var first = 0
        private set
    var last = 0
        private set
    var x = 0f
        private set
    var width = 0f
        private set
    var height = 0f
        private set
    private var shift = 0f
    private var count = 0

    fun arrange(size: Int, direction: Int, elapsedMs: Long, animate: Boolean) {
        count = size
        val t = (elapsedMs / 860f).coerceIn(0f, 1f)
        // The player has already advanced its index. Start with the previous picture in place.
        shift = if (animate && size >= 2) direction * (1f - t * t * (3f - 2f * t)) else 0f
        first = (if (size >= 3) -1 else 0) - if (shift > 0) 1 else 0
        last = min(size - 1, 1) + if (shift < 0) 1 else 0
    }

    fun pictureOffset(slot: Int): Int = if (count == 2) slot and 1 else slot

    /** Keep the shape of the original artwork, including tall Elf Maker snapshots. */
    fun fit(slot: Int, aspect: Float) {
        val position = slot + shift
        val side = min(1f, abs(position))
        val maxHeight: Float
        val maxWidth: Float
        when (count) {
            1 -> {
                x = 800f
                maxWidth = 1000f
                maxHeight = 550f
            }
            2 -> {
                x = 800f + (position - .5f) * 740f
                maxWidth = 654f
                maxHeight = 475f
            }
            else -> {
                x = 800f + position * 556f
                maxWidth = 622f - 266f * side
                maxHeight = 502f - 92f * side
            }
        }
        width = min(maxWidth, aspect * maxHeight)
        height = width / aspect
    }

    fun cordY(x: Float): Float {
        val u = (x - 800f) / 800f
        return 121f - 79f * u * u
    }
}
