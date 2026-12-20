/* Google Santa Tracker Matching, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.abs
import kotlin.random.Random

internal enum class MatchingPhase { INTRO, RUN, PAUSE, RESULT, EXIT }
internal enum class MatchingKey { LEFT, RIGHT, UP, DOWN, OK, BACK }
internal enum class MatchingCue { OPEN, CLOSE, MATCH, MISS, LEVEL, COVER, REVEAL }

/** Each pattern points to an index in a fresh selection of distinct picture pairs. */
internal class MatchingLevel(line: String) {
    val doors = line.substringBefore('\t').split(',').map(String::toInt)
    val patterns = line.split('\t').drop(1).associate {
        it.substringBefore('=') to it.substringAfter('=', "").map(Char::digitToInt)
    }
}

internal class MatchingGame(
    private val boards: List<MatchingLevel>,
    var muted: Boolean,
    private var seed: Int = Random.nextInt(),
    private val play: (MatchingCue) -> Unit = {}
) {
    companion object {
        const val LEVELS = 10
        const val SLIDE = 400
        const val COVER = 500
        const val REVEAL = 1250
        const val TRANSITION = 1750
    }

    val cards = IntArray(12) { -1 }
    val solved = BooleanArray(12)
    // Each shutter moves independently, including quick changes during a mismatch.
    val slide = IntArray(12)
    var phase = MatchingPhase.INTRO
        private set
    var focus = 0
        private set
    var cursor = 2
        private set
    var first = -1
        private set
    var second = -1
        private set
    var level = 1
        private set
    var pattern = ""
        private set
    var score = 0
        private set
    var remaining = 30_000
        private set
    var elapsed = 0
        private set
    var transition = -1
        private set
    private var mismatch = 0
    val active get() = phase == MatchingPhase.RUN
    val seconds get() = (remaining + 999) / 1000
    val won get() = phase == MatchingPhase.RESULT && remaining > 0

    init {
        require(boards.size == LEVELS)
        deal()
    }

    private fun deal() {
        val board = boards[level - 1]
        val random = Random(seed)
        seed = random.nextInt()
        pattern = board.patterns.keys.filter { it == "random" || it != pattern }.random(random)
        val pictures = cards.indices.shuffled(random)
        val pairs = if (pattern == "random") board.doors.indices.map { it / 2 }.shuffled(random)
                    else board.patterns.getValue(pattern)
        cards.fill(-1)
        solved.fill(false)
        slide.fill(0)
        board.doors.forEachIndexed { index, door -> cards[door] = pictures[pairs[index]] }
        cursor = board.doors.first()
        first = -1
        second = -1
        mismatch = 0
    }

    private fun start() {
        if (phase != MatchingPhase.INTRO) {
            level = 1
            deal()
        }
        remaining = 30_000
        score = 0
        elapsed = 0
        transition = -1
        focus = 0
        phase = MatchingPhase.RUN
    }

    fun pause() {
        if (active) {
            phase = MatchingPhase.PAUSE
            focus = 0
        }
    }

    fun key(key: MatchingKey) {
        val ok = key == MatchingKey.OK
        val back = key == MatchingKey.BACK
        when (phase) {
            MatchingPhase.INTRO -> if (ok) start() else if (back) phase = MatchingPhase.EXIT
            MatchingPhase.RUN -> when {
                back -> pause()
                transition >= 0 -> return
                ok -> select()
                else -> move(key)
            }
            MatchingPhase.PAUSE, MatchingPhase.RESULT -> {
                val paused = phase == MatchingPhase.PAUSE
                val count = if (paused) 4 else 2
                when {
                    back -> phase = if (paused) MatchingPhase.RUN else MatchingPhase.EXIT
                    !ok -> {
                        val delta = if (key == MatchingKey.UP || key == MatchingKey.LEFT) -1 else 1
                        focus = (focus + delta + count) % count
                    }
                    focus == count - 1 -> phase = MatchingPhase.EXIT
                    !paused || focus == 1 -> start()
                    focus == 2 -> muted = !muted
                    else -> phase = MatchingPhase.RUN
                }
            }
            MatchingPhase.EXIT -> return
        }
    }

    private fun available(i: Int) = cards[i] >= 0 && !solved[i]

    /** Cross gaps in a row. Up/down takes the nearest playable column in the other row. */
    private fun move(key: MatchingKey) {
        val row = cursor / 6
        val next = cards.indices.filter { i ->
            available(i) && when (key) {
                MatchingKey.LEFT -> i / 6 == row && i < cursor
                MatchingKey.RIGHT -> i / 6 == row && i > cursor
                MatchingKey.UP -> i / 6 < row
                MatchingKey.DOWN -> i / 6 > row
                else -> false
            }
        }.minByOrNull { abs(it % 6 - cursor % 6) }
        if (next != null) cursor = next
    }

    private fun clearPair() {
        first = -1
        second = -1
        mismatch = 0
        play(MatchingCue.CLOSE)
    }

    private fun select() {
        if (cursor == first || cursor == second) {
            clearPair()
            return
        }
        if (second >= 0) clearPair()
        play(MatchingCue.OPEN)
        if (first < 0) {
            first = cursor
            return
        }
        if (cards[first] != cards[cursor]) {
            second = cursor
            mismatch = SLIDE
            play(MatchingCue.MISS)
            return
        }
        solved[first] = true
        solved[cursor] = true
        first = -1
        score += 50 + 5 * (level - 1)
        play(MatchingCue.MATCH)
        val next = cards.indices.filter(::available).minByOrNull {
            abs(it % 6 - cursor % 6) + abs(it / 6 - cursor / 6)
        }
        when {
            next != null -> cursor = next
            level == LEVELS -> {
                slide[cursor] = SLIDE
                phase = MatchingPhase.RESULT
                focus = 0
            }
            else -> {
                // game.js uses a linear increment and ceilings the unrounded time bonus.
                score += ((500 + 50 * (level - 1)) * remaining + 29_999) / 30_000
                transition = 0
                play(MatchingCue.LEVEL)
                play(MatchingCue.COVER)
            }
        }
    }

    /** The countdown carries across boards. Split a frame at every timed state change. */
    fun advance(millis: Int) {
        var left = millis
        while (active && left > 0) {
            val boundary = when {
                transition < 0 -> if (mismatch > 0) mismatch else remaining
                transition < COVER -> COVER - transition
                transition < REVEAL -> REVEAL - transition
                else -> TRANSITION - transition
            }
            val dt = minOf(left, boundary, remaining)
            left -= dt
            elapsed += dt
            remaining -= dt
            for (i in cards.indices) {
                slide[i] = if (solved[i] || i == first || i == second) minOf(SLIDE, slide[i] + dt)
                           else maxOf(0, slide[i] - dt)
            }
            if (mismatch > 0) {
                mismatch -= dt
                if (mismatch == 0) clearPair()
            }
            if (remaining == 0) {
                phase = MatchingPhase.RESULT
                focus = 0
                transition = -1
            } else if (transition >= 0) {
                transition += dt
                when (transition) {
                    COVER -> {
                        level++
                        remaining += maxOf(15, 30 - 5 * (level - 1)) * 1000
                        deal()
                    }
                    REVEAL -> play(MatchingCue.REVEAL)
                    TRANSITION -> transition = -1
                }
            }
        }
    }

    fun save(): ByteArray {
        val data = ByteArrayOutputStream()
        DataOutputStream(data).use { out ->
            out.writeBoolean(muted)
            out.writeInt(phase.ordinal)
            out.writeUTF(pattern)
            listOf(seed, focus, cursor, first, second, level, score, remaining, elapsed, transition, mismatch)
                .forEach(out::writeInt)
            for (i in cards.indices) {
                out.writeInt(cards[i])
                out.writeBoolean(solved[i])
                out.writeInt(slide[i])
            }
        }
        return data.toByteArray()
    }

    fun restore(data: ByteArray) {
        DataInputStream(data.inputStream()).use { input ->
            muted = input.readBoolean()
            phase = MatchingPhase.entries[input.readInt()]
            pattern = input.readUTF()
            seed = input.readInt()
            focus = input.readInt()
            cursor = input.readInt()
            first = input.readInt()
            second = input.readInt()
            level = input.readInt()
            score = input.readInt()
            remaining = input.readInt()
            elapsed = input.readInt()
            transition = input.readInt()
            mismatch = input.readInt()
            for (i in cards.indices) {
                cards[i] = input.readInt()
                solved[i] = input.readBoolean()
                slide[i] = input.readInt()
            }
        }
        pause()
    }
}
