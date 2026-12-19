/* Google Santa Tracker Speed Sketch, Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

// Copyright 2015 Google Inc. All rights reserved.
// Adapted from static/scenes/speedsketch/js/game.js and constants.js.
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.*

internal enum class SketchPhase { INTRO, TASK, DRAW, PAUSE, FEEDBACK, RESULTS, DETAIL, EXIT }
internal enum class SketchKey { LEFT, RIGHT, UP, DOWN, OK, BACK, MENU }
internal enum class SketchEffect { TAP, CLEAR, NEXT, SUCCESS }
internal class SketchRound(val word: String) {
    val ink = mutableListOf<MutableList<SketchPoint>>()
    var guesses = emptyList<SketchMatcher.Guess>()
    var correct = false
}

internal class SketchGame(
    var muted: Boolean,
    private val deck: () -> List<String> = { SketchMatcher.words.shuffled() },
    private val play: (SketchEffect) -> Unit = {}
) {
    companion object {
        const val ROUNDS = 4
        const val SECONDS = 30f
        const val WIDTH = 912f
        const val HEIGHT = 505f
        private const val MAX_POINTS = 2800
    }

    var phase = SketchPhase.INTRO
        private set
    var rounds = emptyList<SketchRound>()
        private set
    var index = 0
        private set
    val current get() = rounds[index]
    val score get() = rounds.count { it.correct }
    var cursor = SketchPoint(WIDTH/2, HEIGHT/2)
        private set
    var drawing = false
        private set
    var remaining = SECONDS
        private set
    var focus = 0
        private set
    val moving get() = held.isNotEmpty()
    val ticking get() = phase == SketchPhase.DRAW || phase == SketchPhase.FEEDBACK
    private val held = mutableSetOf<SketchKey>()
    private var heldTime = 0f
    private var pointCount = 0
    private var dirty = false
    private var elapsed = 0f
    private var feedback = 0f

    private fun start() {
        rounds = deck().take(ROUNDS).map(::SketchRound)
        index = 0
        task()
    }

    private fun task() {
        focus = 0
        pointCount = 0
        dirty = false
        cursor = SketchPoint(WIDTH/2, HEIGHT/2)
        drawing = false
        remaining = SECONDS
        elapsed = 0f
        phase = SketchPhase.TASK
        play(SketchEffect.NEXT)
    }

    private fun move(distance: Float) {
        val x = held.count { it == SketchKey.RIGHT } - held.count { it == SketchKey.LEFT }
        val y = held.count { it == SketchKey.DOWN } - held.count { it == SketchKey.UP }
        val step = if (x != 0 && y != 0) distance * .707f else distance
        val next = SketchPoint((cursor.x+x*step).coerceIn(0f, WIDTH), (cursor.y+y*step).coerceIn(0f, HEIGHT))
        if (next == cursor) return
        cursor = next
        if (!drawing || pointCount >= MAX_POINTS) return
        val line = current.ink.last()
        val previous = line.last()
        if (abs(previous.x-next.x)+abs(previous.y-next.y) < 3f) return
        // Store only the ends of straight runs. This also keeps instance state small.
        val before = line.getOrNull(line.size - 2)
        if (before != null && (
                before.x == previous.x && previous.x == next.x && (previous.y-before.y)*(next.y-previous.y) >= 0f ||
                before.y == previous.y && previous.y == next.y && (previous.x-before.x)*(next.x-previous.x) >= 0f
            )) {
            line[line.lastIndex] = next
        } else {
            line.add(next)
            pointCount++
        }
        dirty = true
    }

    fun pause() {
        held.clear()
        if (phase == SketchPhase.DRAW) {
            phase = SketchPhase.PAUSE
            focus = 0
        }
    }

    fun key(key: SketchKey, down: Boolean = true) {
        if (!down) {
            held.remove(key)
            return
        }
        val back = key == SketchKey.BACK || key == SketchKey.MENU
        val ok = key == SketchKey.OK
        if (phase != SketchPhase.DRAW && (ok || back)) play(SketchEffect.TAP)
        when (phase) {
            SketchPhase.INTRO -> if (ok) start() else if (back) phase = SketchPhase.EXIT
            SketchPhase.TASK -> if (ok) phase = SketchPhase.DRAW else if (back) phase = SketchPhase.EXIT
            SketchPhase.DRAW -> when {
                back -> pause()
                ok -> {
                    drawing = !drawing && pointCount < MAX_POINTS
                    if (drawing) {
                        current.ink.add(mutableListOf(cursor))
                        pointCount++
                        dirty = true
                    }
                }
                else -> {
                    if (held.isEmpty()) heldTime = 0f
                    if (held.add(key)) move(12f)
                }
            }
            SketchPhase.PAUSE -> when {
                back -> phase = SketchPhase.DRAW
                key == SketchKey.UP || key == SketchKey.LEFT -> focus = (focus+4)%5
                key == SketchKey.DOWN || key == SketchKey.RIGHT -> focus = (focus+1)%5
                ok -> when (focus) {
                    0 -> phase = SketchPhase.DRAW
                    1 -> {
                        current.ink.clear()
                        current.guesses = emptyList()
                        pointCount = 0
                        dirty = false
                        drawing = false
                        phase = SketchPhase.DRAW
                        play(SketchEffect.CLEAR)
                    }
                    2 -> start()
                    3 -> muted = !muted
                    4 -> phase = SketchPhase.EXIT
                }
            }
            SketchPhase.FEEDBACK -> if (ok) next() else if (back) phase = SketchPhase.EXIT
            SketchPhase.RESULTS -> when {
                back -> phase = SketchPhase.EXIT
                ok && focus == ROUNDS -> start()
                ok -> phase = SketchPhase.DETAIL
                key == SketchKey.DOWN -> focus = ROUNDS
                key == SketchKey.UP && focus == ROUNDS -> focus = 0
                key == SketchKey.RIGHT -> focus = if (focus == ROUNDS) 0 else (focus+1)%ROUNDS
                key == SketchKey.LEFT -> focus = if (focus == ROUNDS) ROUNDS-1 else (focus+ROUNDS-1)%ROUNDS
            }
            SketchPhase.DETAIL -> when {
                ok || back -> phase = SketchPhase.RESULTS
                key == SketchKey.LEFT -> focus = (focus+ROUNDS-1)%ROUNDS
                key == SketchKey.RIGHT -> focus = (focus+1)%ROUNDS
            }
            SketchPhase.EXIT -> Unit
        }
    }

    fun advance(seconds: Float) {
        if (phase == SketchPhase.FEEDBACK) {
            feedback -= seconds
            if (feedback <= 0f) next()
            return
        }
        if (phase != SketchPhase.DRAW) return
        if (moving) {
            val dt = min(seconds,.1f)
            heldTime += dt
            if (heldTime > .14f) move(dt * (145f + min(.65f,heldTime-.14f)*185f))
        }
        remaining = max(0f, remaining-seconds)
        elapsed += seconds
        if (dirty && (elapsed >= 1f || remaining == 0f)) {
            dirty = false
            elapsed = 0f
            current.guesses = SketchMatcher.classify(current.ink)
            val best = current.guesses.firstOrNull()
            // Score only a close visual match. A nearly tied runner-up also counts.
            current.correct = best != null && current.guesses.take(2).any {
                it.word == current.word && it.distance <= min(2f,best.distance+.18f)
            }
        }
        if (current.correct || remaining == 0f) {
            held.clear()
            drawing = false
            feedback = 2.5f
            phase = SketchPhase.FEEDBACK
            if (current.correct) play(SketchEffect.SUCCESS)
        }
    }

    private fun next() {
        if (index+1 < ROUNDS) {
            index++
            task()
        } else {
            focus = ROUNDS
            phase = SketchPhase.RESULTS
        }
    }

    fun save(): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeUTF(phase.name)
            out.writeBoolean(muted)
            out.writeInt(index)
            out.writeInt(focus)
            out.writeBoolean(drawing)
            out.writeFloat(cursor.x)
            out.writeFloat(cursor.y)
            out.writeFloat(remaining)
            out.writeFloat(feedback)
            out.writeInt(rounds.size)
            for (round in rounds) {
                out.writeUTF(round.word)
                out.writeBoolean(round.correct)
                out.writeInt(round.ink.size)
                for (line in round.ink) {
                    out.writeInt(line.size)
                    for (p in line) {
                        out.writeFloat(p.x)
                        out.writeFloat(p.y)
                    }
                }
            }
        }
        return bytes.toByteArray()
    }

    fun restore(bytes: ByteArray) {
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            phase = SketchPhase.valueOf(input.readUTF())
            muted = input.readBoolean()
            index = input.readInt()
            focus = input.readInt()
            drawing = input.readBoolean()
            cursor = SketchPoint(input.readFloat(),input.readFloat())
            remaining = input.readFloat()
            feedback = input.readFloat()
            rounds = List(input.readInt()) {
                SketchRound(input.readUTF()).also { round ->
                    round.correct = input.readBoolean()
                    repeat(input.readInt()) {
                        round.ink.add(MutableList(input.readInt()) {
                            SketchPoint(input.readFloat(),input.readFloat())
                        })
                    }
                    round.guesses = SketchMatcher.classify(round.ink)
                }
            }
            if (rounds.isNotEmpty()) pointCount = current.ink.sumOf { it.size }
            dirty = true
            pause()
        }
    }
}
