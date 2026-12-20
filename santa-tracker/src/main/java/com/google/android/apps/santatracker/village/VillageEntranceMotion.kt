/* Licensed under Apache-2.0. TV adaptation of Google Santa Tracker Web,
 * Copyright 2020 Google LLC. See modvil/sass/newtoday.scss and
 * modvil/elements/modvil-module.js. */
package com.google.android.apps.santatracker.village

// The bottom controls stay pinned until the 1050-unit square reaches the bottom of the TV.
private const val PINNED = PLAYROOM - DIVIDER_HEIGHT - VH

internal fun villageFooterTravel(camera: Float) = (camera - PINNED).coerceAtLeast(0f)

private fun fadeOut(progress: Float): Float {
    val t = progress.coerceIn(0f, 1f)
    return 1f - t * t * (3f - 2f * t)
}

internal fun villageArrowOpacity(camera: Float) = fadeOut(camera / PINNED)

// At 620 units the raised Featured badge is at y=139, just below the countdown and TV hints.
internal fun villageFooterOpacity(travel: Float) = fadeOut((travel - 380f) / 240f)

/** Separate clocks pause out of view. Count thousandths of a frame to keep the exact Web rates. */
internal class VillageEntranceLoops {
    private var cinemaTicks = 0L
    private var stationTicks = 0L
    val cinemaProgress get() = cinemaTicks / 149_000f
    val stationProgress get() = stationTicks / 222_000f

    fun advance(camera: Float, deltaMs: Long, animate: Boolean, cinemaReady: Boolean, stationReady: Boolean) {
        if (!animate || deltaMs <= 0L) return
        // A visible divider alone does not count as a visible scene.
        if (cinemaReady && camera + VH > MOVIES && camera < TRANSIT - DIVIDER_HEIGHT) {
            cinemaTicks = (cinemaTicks + deltaMs * 30L) % 149_000L
        }
        if (stationReady && camera + VH > TRANSIT && camera < SCIENCE - DIVIDER_HEIGHT) {
            stationTicks = (stationTicks + deltaMs * 24L) % 222_000L
        }
    }
}
