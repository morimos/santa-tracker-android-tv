// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import kotlin.math.abs

/** Separate the translucent destination from collected pins. The anchor stays on the route. */
internal class NextMarker {
    var pole = false
        private set
    var x = 0f
        private set
    var y = 0f
        private set
    var anchorX = 0f
        private set
    var anchorY = 0f
        private set
    val halfWidth get() = if (pole) 55f else 20f
    val halfHeight get() = if (pole) 43f else 24f
    val centerY get() = if (pole) y else y - 20f

    fun place(px: Float, py: Float, northPole: Boolean, sx: Float, sy: Float,
              panel: Boolean, home: Boolean, badge: HomeMarker?, compact: Boolean = false): Boolean {
        pole = northPole
        anchorX = px
        anchorY = py
        val left = if (panel) 492f else 48f
        if (px !in left..1552f || py !in 112f..766f) return false
        val w = halfWidth
        val h = halfHeight
        x = px.coerceIn(left + w, 1552f - w)
        y = py.coerceIn(158f, if (pole) 720f else 754f)
        val caption = calloutCenter(sx, sy, panel, home)
        fun clear(): Boolean {
            if (x - w < left || x + w > 1552f || centerY - h < 112f || centerY + h > 766f) return false
            if (home && panel && x + w > 1186f && centerY + h > 508f) return false
            if (compact && x + w > 412f && x - w < 1188f && centerY + h > 570f) return false
            if (x + w > 1420f && centerY - h < 224f) return false
            if (abs(x - sx) < 84f + w && abs(centerY - sy) < 84f + h) return false
            if (abs(x - caption) < 208f + w && abs(centerY - sy - 110f) < 38f + h) return false
            return badge == null || abs(x - badge.x) >= w + 32f || abs(centerY - badge.y) >= h + 32f
        }
        if (clear()) return true
        // A house at the destination can cover the tip. Move away from Santa, then
        // recheck every obstacle before accepting the displacement.
        if (badge != null && abs(x - badge.x) < w + 31f && abs(centerY - badge.y) < h + 31f) {
            x = badge.x + if (badge.x < sx) -w - 36f else w + 36f
            if (clear()) return true
        }
        // Prefer the approach side below the flying parcels. JourneyMap connects
        // the displaced tip to its geographic anchor.
        val offset = (w + 110f) * if (px < sx) -1 else 1
        y = if (pole) sy - 20f else sy + 52f
        x = sx + offset
        if (clear()) return true
        x = sx - offset
        if (clear()) return true
        y = sy - 70f
        if (clear()) return true
        x = sx + offset
        return clear()
    }

    fun overlaps(px: Float, py: Float, scale: Float) =
        abs(x - px) < halfWidth + 12f * scale && abs(centerY - py + 14f * scale) < halfHeight + 15f * scale
}
