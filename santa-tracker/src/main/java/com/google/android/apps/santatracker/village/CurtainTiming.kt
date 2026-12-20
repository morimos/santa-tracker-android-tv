// SPDX-License-Identifier: Apache-2.0
// Shortened TV timing for Google Santa Tracker Web's four interlude layers.
package com.google.android.apps.santatracker.village

internal object CurtainTiming {
    const val COVER = 240L
    private const val REVEAL = 200L

    fun duration(opening: Boolean) = if (opening) REVEAL else COVER

    // Blue, red, green, then the loader. On reveal the loader leaves first.
    fun progress(layer: Int, elapsed: Long, opening: Boolean): Float {
        val index = if (opening) 3 - layer else layer
        val length = duration(opening)
        val stagger = length / 8
        return ((elapsed - index * stagger).toFloat() / (length - 3 * stagger)).coerceIn(0f, 1f)
    }
}
