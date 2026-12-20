/* Licensed under Apache-2.0.
 * TV adaptation of static/src/elements/santa-card.js, Copyright 2020 Google LLC.
 * The remote keeps exclusive control of focus. */
package com.google.android.apps.santatracker.village

import kotlin.random.Random

/** One silent artwork preview per idle interval. Use a monotonic clock in milliseconds. */
internal class VillageCardPreview(private val random: Random = Random.Default) {
    private companion object {
        const val INTERVAL = 8_000L
    }

    var stop: Stop? = null
        private set
    private var nextStart = INTERVAL
    var nextAt = INTERVAL
        private set

    fun reset(now: Long) {
        stop = null
        nextStart = now + INTERVAL
        nextAt = nextStart
    }

    fun update(now: Long, focus: Stop?, enabled: Boolean, visible: (Stop) -> Boolean): Stop? {
        val active = stop
        if (!enabled || (active != null && (active == focus || !visible(active)))) {
            reset(now)
        } else if (now >= nextStart) {
            val candidates = animatedCards.filter { it != focus && visible(it) }
            stop = candidates.randomOrNull(random)
            // Count the eight seconds from the start, not the end of the animation.
            nextStart = now + INTERVAL
            nextAt = if (stop == null) nextStart else now + random.nextLong(1_500L, 2_501L)
        } else if (now >= nextAt) {
            stop = null
            nextAt = nextStart
        }
        return stop
    }
}
