// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import kotlin.random.Random

internal enum class CinemaProgram(val card: Stop, val seconds: Int) {
    PREMIERE(Stop.LIGHT, 8), HEARTH(Stop.LOG, 18), ELVES(Stop.PENGUIN, 8);

    fun order(ids: List<Long>, random: Random = Random.Default): List<Long> =
        if (this == ELVES) ids.shuffled(random) else ids
}

/** The clock advances only while the current picture is ready and the activity has focus. */
internal class CinemaReel(
    val program: CinemaProgram,
    ids: List<Long>,
    val animate: Boolean,
    startId: Long? = null,
    seconds: Int = program.seconds,
    var paused: Boolean = false
) {
    companion object {
        private val intervals = listOf(5, 8, 12, 18, 30)
        const val INTRO = 5000L
        const val OUTRO = 4000L
    }

    init { require(ids.isNotEmpty()) }

    var ids = ids
        private set
    val count get() = ids.size
    var index = ids.indexOf(startId).coerceAtLeast(0)
        private set
    private val credits = program == CinemaProgram.PREMIERE && animate
    var introLeftMs = if (credits && startId == null) INTRO else 0L
        private set
    var outroMs = 0L
        private set
    // Manual browsing still has a direction while paused or with animations disabled.
    private var stepDirection = 1
    var direction = 0
        private set
    var timeMs = 0L
        private set
    var elapsedMs = 0L
        private set
    var interval = seconds.takeIf { it in intervals } ?: program.seconds
        private set
    val durationMs get() = interval * 1000L

    fun id(offset: Int = 0) = ids[Math.floorMod(index + offset, count)]

    /** False means the lobby must replace the projection. Never restart a good slide for a bad neighbour. */
    fun skipUnavailable(failed: Long): Boolean {
        val missing = ids.indexOf(failed)
        if (missing < 0) return true
        if (count == 1) return false
        if (direction != 0 && failed == id(-direction)) direction = 0
        ids = ids - failed
        when {
            missing < index -> index--
            missing == index -> {
                // The following slide has moved into this slot. Left should keep moving back.
                index = if (stepDirection < 0) Math.floorMod(index - 1, count) else index % count
                elapsedMs = 0
                outroMs = 0
                direction = 0
            }
        }
        return true
    }

    fun nextInterval() {
        interval = intervals[(intervals.indexOf(interval) + 1) % intervals.size]
        // Keep a finished transition finished and give the current picture time to be seen.
        if (elapsedMs >= durationMs) elapsedMs = durationMs - 1000
    }

    fun step(delta: Int) {
        require(delta == 1 || delta == -1)
        introLeftMs = 0
        outroMs = 0
        stepDirection = delta
        direction = if (animate && !paused && count > 1) delta else 0
        index = Math.floorMod(index + delta, count)
        elapsedMs = 0
    }

    fun advance(deltaMs: Long) {
        if (paused || deltaMs <= 0) return
        timeMs += deltaMs
        when {
            introLeftMs > 0 -> introLeftMs = (introLeftMs - deltaMs).coerceAtLeast(0)
            outroMs > 0 -> {
                outroMs += deltaMs
                if (outroMs >= OUTRO) {
                    step(1)
                    direction = 0
                    introLeftMs = INTRO
                }
            }
            else -> {
                elapsedMs += deltaMs
                if (elapsedMs >= durationMs) {
                    if (credits && index == count - 1) outroMs = 1 else step(1)
                }
            }
        }
    }

    // Only the two neighbouring cards and the outgoing outer card can be on the pinboard.
    fun window(): List<Long> {
        val offsets = if (program == CinemaProgram.ELVES) listOf(0, -1, 1, -2, 2) else listOf(0, -1, 1)
        return offsets.map(::id).distinct()
    }
}
