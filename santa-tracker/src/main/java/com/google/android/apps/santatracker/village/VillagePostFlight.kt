/*
 * Copyright 2026 Google LLC
 * Copyright 2026 Christmas Village TV contributors
 * SPDX-License-Identifier: Apache-2.0
 *
 * Adapted from modvil-tracker-mailbox.js and .scss for the TV map and village.
 * See LICENSE and assets/legal/tracker-postcards.json.
 */
package com.google.android.apps.santatracker.village

import android.animation.TimeInterpolator
import android.view.animation.PathInterpolator
import com.google.android.apps.santatracker.tracker.JourneyFrame
import com.google.android.apps.santatracker.tracker.PostcardDelivery

/** The village restores a thumbnail after delivery. The full map only shows the flight. */
internal class VillagePostFlight(
    private val alreadySeen: Int = 0,
    private val arrive: TimeInterpolator = PathInterpolator(.16f, 1f, .3f, 1f),
    private val leave: TimeInterpolator = PathInterpolator(.32f, 0f, .2f, 1f),
    private val ease: TimeInterpolator = PathInterpolator(.25f, .1f, .25f, 1f),
    private val fullscreen: Boolean = false
) {
    private val delivery = PostcardDelivery()
    private val centerX = if (fullscreen) 1374f else 1216f
    private val centerY = if (fullscreen) 344f else 516f
    private val restingAngle = if (fullscreen) 1f else 3f
    private val slotX = if (fullscreen) 1460f else 1229f
    private val slotY = if (fullscreen) 182f else 90f
    private var reached = -1
    private var visiting = false
    private var hasOrigin = false
    private var still = false
    private var tuckAt = -1L
    private var fromX = 0f
    private var fromY = 0f
    private var fromScale = 1f
    private var fromRotation = restingAngle
    private var fromAlpha = 1f

    var stop = 0
        private set
    var x = centerX
        private set
    var y = centerY
        private set
    var scale = 1f
        private set
    var rotation = restingAngle
        private set
    var alpha = if (fullscreen) 0f else 1f
        private set
    var mailboxScale = 1f
        private set
    val visible get() = alpha > 0f
    val interactive get() = stop != 0 && visiting && visible

    fun update(frame: JourneyFrame, now: Long, latestPicture: Int, motionEnabled: Boolean,
               anchorX: Float, anchorY: Float) {
        observe(frame, now, latestPicture, motionEnabled)
        position(now, motionEnabled, anchorX, anchorY)
    }

    /** Sample the schedule before requesting the image. Only the draw pass has the new map anchor. */
    fun observe(frame: JourneyFrame, now: Long, latestPicture: Int, enabled: Boolean,
                countryPreview: Boolean = false) {
        val last = if (frame.visiting) frame.stopIndex else frame.stopIndex - 1
        val skipped = reached >= 0 && last - reached !in 0..1
        val active = enabled && !skipped && latestPicture != 0 && latestPicture != alreadySeen && !frame.finished
        // Observe every visit, including text-only stops, so only a real landing waits five seconds.
        delivery.update(frame, now, active, countryPreview)
        if (!active || last != reached) {
            hasOrigin = false
            still = false
            tuckAt = -1L
            mailboxScale = 1f
        } else if (!frame.visiting && interactive && !still) {
            // A late viewer can depart halfway through the incoming flight.
            tuckAt = now
            fromX = x
            fromY = y
            fromScale = scale
            fromRotation = rotation
            fromAlpha = alpha
        }
        reached = last
        visiting = frame.visiting
        stop = if (delivery.stop == latestPicture) delivery.stop else 0
    }

    fun position(now: Long, motion: Boolean, anchorX: Float, anchorY: Float) {
        if (!motion) {
            still = true
            tuckAt = -1L
        }
        val age = if (tuckAt < 0) -1L else now - tuckAt
        mailboxScale = bounce(age - 520L)
        if (stop != 0 && visiting && !still) {
            val t = arrive.getInterpolation(delivery.arriving(now))
            if (!hasOrigin || t == 0f) {
                // Follow the landing camera until launch, then keep the origin fixed.
                fromX = anchorX
                fromY = anchorY
                hasOrigin = true
            }
            x = key(t, .4f, fromX, centerX + (fromX - centerX) * .42f, centerX)
            y = key(t, .4f, fromY, centerY + (fromY - centerY) * .42f - 42f, centerY)
            scale = key(t, .4f, .1f, .62f, 1f)
            rotation = key(t, .4f, -14f, -4f, restingAngle)
            alpha = key(t, .4f, 0f, .96f, 1f)
        } else if (stop != 0 && age >= 0) {
            val t = leave.getInterpolation(delivery.leaving(now))
            x = fromX + (slotX - fromX) * t
            y = key(t, .45f, fromY, fromY + (slotY - fromY) * .45f - 18f, slotY)
            scale = key(t, .45f, fromScale, fromScale * .55f, fromScale * .1f)
            rotation = key(t, .45f, fromRotation, 6f, 11f)
            alpha = key(t, .45f, fromAlpha, fromAlpha * .88f, 0f)
        } else {
            x = centerX
            y = centerY
            rotation = restingAngle
            scale = 1f
            alpha = when {
                fullscreen -> if (stop != 0 && visiting && delivery.arriving(now) > 0f) 1f else 0f
                age >= 0 -> ((age - 740L) / 280f).coerceIn(0f, 1f)
                else -> 1f
            }
        }
    }

    // CSS ease applies to each of the three intervals of mailbox-bounce (0%, 40%, 70%, 100%).
    private fun bounce(ms: Long): Float = when (ms) {
        in 0L..239L -> 1f + .14f * ease.getInterpolation(ms / 240f)
        in 240L..419L -> 1.14f - .18f * ease.getInterpolation((ms - 240L) / 180f)
        in 420L..599L -> .96f + .04f * ease.getInterpolation((ms - 420L) / 180f)
        else -> 1f
    }

    private fun key(t: Float, offset: Float, start: Float, middle: Float, end: Float): Float =
        if (t < offset) start + (middle - start) * (t / offset)
        else middle + (end - middle) * ((t - offset) / (1f - offset))

}
