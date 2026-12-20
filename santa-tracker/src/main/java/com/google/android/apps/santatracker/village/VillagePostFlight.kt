/*
 * Copyright 2026 Google LLC
 * Copyright 2026 Christmas Village TV contributors
 * SPDX-License-Identifier: Apache-2.0
 *
 * Adapted from modvil-tracker-mailbox.js for a single persistent TV thumbnail.
 * See LICENSE and assets/legal/tracker-postcards.json.
 */
package com.google.android.apps.santatracker.village

import android.animation.TimeInterpolator
import android.view.animation.PathInterpolator
import com.google.android.apps.santatracker.tracker.JourneyFrame
import com.google.android.apps.santatracker.tracker.PostcardDelivery

/** Reposition the village's existing picture without ever opening or moving the reader. */
internal class VillagePostFlight(
    private val alreadySeen: Int = 0,
    private val arrive: TimeInterpolator = PathInterpolator(.16f, 1f, .3f, 1f),
    private val leave: TimeInterpolator = PathInterpolator(.32f, 0f, .2f, 1f)
) {
    private val delivery = PostcardDelivery()
    private var tucking = false
    private var restoreAt = -1L
    private var fromX = 0f
    private var fromY = 0f
    private var fromScale = 1f
    private var fromRotation = 3f
    private var fromAlpha = 1f

    var x = CENTER_X
        private set
    var y = CENTER_Y
        private set
    var scale = 1f
        private set
    var rotation = 3f
        private set
    var alpha = 1f
        private set
    val visible get() = alpha > 0f

    fun update(frame: JourneyFrame, now: Long, latestPicture: Int, motionEnabled: Boolean,
               anchorX: Float, anchorY: Float) {
        val enabled = motionEnabled && latestPicture != 0 && latestPicture != alreadySeen && !frame.finished
        // Observe every visit, including text-only stops, so only a real landing waits five seconds.
        delivery.update(frame, now, enabled)
        if (!enabled || frame.visiting) restoreAt = -1L
        if (!enabled || delivery.stop != latestPicture) {
            if (tucking && enabled && !frame.visiting) restoreAt = now
            tucking = false
            x = CENTER_X
            y = CENTER_Y
            rotation = 3f
            scale = 1f
            // Once the moving picture has disappeared, restore the latest picture in its slot.
            alpha = if (restoreAt < 0L) 1f else ((now - restoreAt) / 280f).coerceIn(0f, 1f)
        } else if (frame.visiting) {
            tucking = false
            val t = arrive.getInterpolation(delivery.arriving(now))
            if (t == 0f) {
                // Follow the landing camera until launch, then keep the origin fixed.
                fromX = anchorX
                fromY = anchorY
            }
            x = key(t, .4f, fromX, CENTER_X + (fromX - CENTER_X) * .42f, CENTER_X)
            y = key(t, .4f, fromY, CENTER_Y + (fromY - CENTER_Y) * .42f - 42f, CENTER_Y)
            scale = key(t, .4f, .1f, .62f, 1f)
            rotation = key(t, .4f, -14f, -4f, 3f)
            alpha = key(t, .4f, 0f, .96f, 1f)
        } else {
            // A viewer may have joined just before departure, partway through the flight in.
            if (!tucking) {
                tucking = true
                fromX = x
                fromY = y
                fromScale = scale
                fromRotation = rotation
                fromAlpha = alpha
            }
            val t = leave.getInterpolation(delivery.leaving(now))
            x = fromX + (1229f - fromX) * t
            y = key(t, .45f, fromY, fromY + (90f - fromY) * .45f - 18f, 90f)
            scale = key(t, .45f, fromScale, fromScale * .55f, fromScale * .1f)
            rotation = key(t, .45f, fromRotation, 6f, 11f)
            alpha = key(t, .45f, fromAlpha, fromAlpha * .88f, 0f)
        }
    }

    private fun key(t: Float, offset: Float, start: Float, middle: Float, end: Float): Float =
        if (t < offset) start + (middle - start) * (t / offset)
        else middle + (end - middle) * ((t - offset) / (1f - offset))

    private companion object {
        const val CENTER_X = 1216f
        const val CENTER_Y = 516f
    }
}
