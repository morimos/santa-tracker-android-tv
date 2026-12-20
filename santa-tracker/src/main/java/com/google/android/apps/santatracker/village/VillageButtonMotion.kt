/* Licensed under Apache-2.0. TV adaptation of Google Santa Tracker Web,
 * Copyright 2020 Google LLC. See modvil/sass/play.scss, newtoday.scss
 * and static/src/elements/santa-button.scss. */
package com.google.android.apps.santatracker.village

/** One control's focus and key feedback, independent of the scene and countdown clocks. */
internal class VillageButtonMotion(private val liftMs: Long, private val pressMs: Long) {
    var lift = 0f
        private set
    var pressure = 0f
        private set
    var ripple = 1f
        private set

    private var target = 0f
    private var startLift = 0f
    private var focusAt = 0L
    private var pressedAt = -1L
    private var releaseAt = 0L
    private var held = false

    /** A click can arrive between two frames or from a remote with no Android pressed state. */
    fun press(now: Long) {
        if (held) return
        pressedAt = now
        releaseAt = now + pressMs
    }

    /** The face rises above its resting position, then sinks flush with its shadow on OK. */
    fun offset(depth: Float, rise: Float) = depth * pressure - rise * lift * (1f - pressure)

    /** Return true only while the menu needs another frame. The village already has a clock. */
    fun update(now: Long, focused: Boolean, animate: Boolean, down: Boolean = false): Boolean {
        val next = if (focused) 1f else 0f
        if (!animate) {
            lift = next
            startLift = next
            target = next
            held = false
            pressedAt = -1L
            pressure = 0f
            ripple = 1f
            return false
        }
        if (target != next) {
            startLift = lift
            target = next
            focusAt = now
        }
        lift = startLift + (target - startLift) * ease(now - focusAt)
        if (down && !held) press(now)
        if (!down && held) releaseAt = maxOf(now, releaseAt)
        held = down
        if (pressedAt < 0L) return lift != target

        val elapsed = now - pressedAt
        ripple = (elapsed / 300f).coerceIn(0f, 1f)
        pressure = when {
            // Show a short OK tap even if the opening curtain covers the next frame.
            elapsed < pressMs -> .5f + .5f * elapsed / pressMs
            held -> 1f
            else -> 1f - ease(now - releaseAt)
        }
        if (pressure == 0f && ripple == 1f) pressedAt = -1L
        return lift != target || ripple < 1f || (!held && pressure > 0f) || elapsed < pressMs
    }

    private fun ease(elapsed: Long): Float {
        val t = (elapsed.toFloat() / liftMs).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
