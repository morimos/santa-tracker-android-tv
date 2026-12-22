// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

// The end coordinate includes the divider. Audio crossfades follow the whole section,
// but a divider alone must never trigger the preceding room's animation buffers.
internal fun villageRoomVisible(camera: Float, start: Int, end: Int) =
    camera + VH > start && camera < end - DIVIDER_HEIGHT

internal fun villageDividerVisible(camera: Float, end: Int) =
    camera + VH > end - DIVIDER_HEIGHT && camera < end

// The nursery and toy workshop use a centred 1444-unit composition, from -2 to 1442.
// Leave the crop to the room clip after translating the full layer into place.
internal const val SCROLL_TEXTURE_HEIGHT = MODULE_HEIGHT + 4
internal const val SCROLL_TEXTURE = "scroll"
private val cardLayers = animatedCards.mapTo(HashSet()) { it.asset }

/** Reuse one pose per card and a single scroll pose across all resting rooms. */
internal fun villageTextureKey(layer: String, moving: Boolean): String? = when (layer) {
    "transithub_2" -> layer
    "transithub_3", "sciencelab_2", "toymaking_2", "nursery_3",
    "greenhouse_2", "wrapping_2", "disco_2" -> if (moving) null else SCROLL_TEXTURE
    in cardLayers -> layer
    else -> null
}
