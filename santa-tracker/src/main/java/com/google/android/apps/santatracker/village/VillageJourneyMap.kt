// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.graphics.Canvas
import android.graphics.PointF
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.tracker.JourneyFrame
import com.google.android.apps.santatracker.tracker.JourneyMap
import com.google.android.apps.santatracker.tracker.SantaArt
import com.google.android.apps.santatracker.tracker.SantaRoute

/** Owned by the visible village preview. The host supplies the same frame used by its stats. */
internal class VillageJourneyMap(activity: VillageScreen, route: SantaRoute) {
    private val art = SantaArt(activity)
    private val map = JourneyMap(activity, route, art, activity.ui.locale, activity.resources.getFont(R.font.sans))

    fun draw(canvas: Canvas, frame: JourneyFrame, now: Long, effects: Boolean, anchor: PointF,
             selectedIndex: Int? = null) {
        val accelerated = JourneyTime.rate > 1
        canvas.save()
        // Crop the 1600 × 900 compact camera without stretching the geography. Its usual
        // sleigh anchor at y=330 now sits at y=250, between the header and the action row.
        canvas.clipRect(0f, 0f, 1600f, 678f)
        val crop = 80f
        canvas.translate(0f, -crop)
        map.draw(canvas, frame, selectedIndex = selectedIndex, zoom = if (accelerated) 0 else 2,
            panelVisible = false, timeMs = now, automatic = effects, presents = effects,
            compact = true, villagePreview = true)
        canvas.restore()
        val focus = map.focusPoint()
        anchor.set(focus.x, focus.y - crop)
    }

    fun close() = art.pause()
}
