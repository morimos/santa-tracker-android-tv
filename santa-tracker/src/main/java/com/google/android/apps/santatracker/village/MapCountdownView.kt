// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.view.View
import java.time.Instant

/**
 * Give the countdown its own display list. The map supplies the second ticks and the
 * existing finale cadence. Only this child needs intermediate frames for a number roll.
 */
@android.annotation.SuppressLint("ViewConstructor")
internal class MapCountdownView(activity: VillageScreen, departure: Instant, top: Float) : View(activity) {
    private val clock by lazy { LaunchClock(context, activity.ui, top) }
    private val deadline = departure.toEpochMilli()
    private var remaining = 0L
    val description get() = clock.description

    init {
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO // Announced by the map.
    }

    fun update(next: Long) {
        if (next == remaining) return
        remaining = next
        val tick = clock.update(next)
        // Clear the last recorded ribbon on the first flight or recap frame.
        if (tick || next <= LAUNCH_WINDOW_MS) invalidate()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (remaining > 0L) {
            // A dialog can interrupt a roll and close before the next tick.
            clock.reset()
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        if (remaining <= 0L) return
        val remainingMs = deadline - JourneyTime.now().toEpochMilli()
        if (remainingMs <= 0L) return
        val scale = minOf(width.toFloat() / VW, height.toFloat() / VH)
        canvas.save()
        canvas.translate((width - VW * scale) / 2f, (height - VH * scale) / 2f)
        canvas.scale(scale, scale)
        val motion = hasWindowFocus() && JourneyTime.rate == 1 && ValueAnimator.areAnimatorsEnabled()
        if (clock.draw(canvas, remainingMs, motion)) postInvalidateOnAnimation()
        canvas.restore()
    }
}
