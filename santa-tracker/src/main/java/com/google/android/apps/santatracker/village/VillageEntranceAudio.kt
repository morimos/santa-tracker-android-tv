/* Licensed under Apache-2.0.
 * Native TV adaptation of Google Santa Tracker Web, Copyright 2020 Google LLC.
 * Original sources, modifications and credits are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import kotlin.math.PI
import kotlin.math.cos

// modvil/index.html clamps the top section to the start of the scroll range.
// The cinema and station use the same eased, centre-peaked curve as the lab.
internal fun villageSquareGain(camera: Float): Float {
    val height = PLAYROOM - DIVIDER_HEIGHT
    if (camera <= 0f) return 1f
    if (camera >= height) return 0f
    return ((1 + cos(PI * camera / height)) * .5).toFloat()
}

internal fun cinemaGain(camera: Float) = scienceGain(
    scrollProgress(camera, MOVIES.toFloat(), (TRANSIT - DIVIDER_HEIGHT - MOVIES).toFloat())
)

internal fun stationGain(camera: Float) = scienceGain(
    scrollProgress(camera, TRANSIT.toFloat(), MODULE_HEIGHT.toFloat())
)

/**
 * The village starts each Web sound on animationiteration, then Klang offsets it.
 * Use the same elapsed time as the foreground sprites. No delayed callbacks can
 * leak into a game or carry a pending cue across a mute or a loss of audio focus.
 */
internal class VillageSquareCues {
    companion object {
        const val FOUNTAIN = 1
        const val SKIER = 2
        const val SURPRISE = 4
        const val BIKE = 8
    }

    private var audibleSince = -1L

    fun reset() {
        audibleSince = -1L
    }

    fun advance(before: Long, now: Long): Int {
        if (audibleSince < 0 || before < audibleSince) audibleSince = before
        if (now <= before) return 0

        fun crossed(period: Long, delay: Long): Boolean {
            // A cue requires an iteration boundary during this audible interval.
            val iteration = (now - delay) / period
            return iteration > maxOf(before - delay, audibleSince) / period
        }

        var cues = 0
        if (crossed(5000, 800)) cues = cues or FOUNTAIN
        if (crossed(5000, 900)) cues = cues or SKIER
        if (crossed(8000, 500) || crossed(8000, 5000)) cues = cues or SURPRISE
        if (crossed(14000, 0)) cues = cues or BIKE
        return cues
    }
}
