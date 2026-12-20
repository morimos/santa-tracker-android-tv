/* Google Santa Tracker Mercator, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.*
import kotlin.random.Random

internal enum class MercatorKey(val dx: Int = 0, val dy: Int = 0) {
    LEFT(-1), RIGHT(1), UP(0,-1), DOWN(0,1), OK, BACK, MENU
}
internal enum class MercatorPhase { INTRO, PLAY, PAUSE, RESULT, EXIT }
internal enum class MercatorCue { PICKUP, PLACE, MATCH, CLOSE, LEVEL, OPEN }

internal class MercatorPiece(val shape: MercatorShape, val index: Int) {
    val rings = shape.target.map { FloatArray(it.size) }
    var x = 0.0
        private set
    var y = 0.0
        private set
    var matched = false
        private set
    var flash = 0.0
    var revision = 0
        private set

    fun position(px: Double, py: Double, lock: Boolean = false) {
        matched = lock
        x = if (lock) shape.x else px.coerceIn(28.0, MercatorMap.WIDTH - 28.0)
        y = if (lock) shape.y else py.coerceIn(shape.minY, shape.maxY)
        if (lock) {
            for (i in rings.indices) shape.target[i].copyInto(rings[i])
        } else shape.move(x, y, rings)
        revision++
    }
}

/** Remote equivalent of selecting and dragging one of the coloured silhouettes. */
internal class MercatorGame(
    private val levels: List<MercatorLevel>,
    var muted: Boolean,
    private var seed: Long = Random.nextLong(),
    private val play: (MercatorCue) -> Unit = {}
) {
    var phase = MercatorPhase.INTRO
        private set
    var level = 1
        private set
    var score = 0
        private set
    var focus = 0
        private set
    var selected = 0
        private set
    var carried = false
        private set
    var transition = 0.0
        private set
    var elapsed = 0.0
        private set
    var pieces = emptyList<MercatorPiece>()
        private set
    private var remaining = 40.0
    private var held: MercatorKey? = null
    private var heldFor = 0.0
    private var oldX = 0.0
    private var oldY = 0.0

    val current get() = levels[level-1]
    val active get() = phase == MercatorPhase.PLAY
    // A final frame can arrive after leaving the intro, before any countries were dealt.
    val drawableSelection: MercatorPiece?
        get() = when (phase) {
            MercatorPhase.PLAY, MercatorPhase.RESULT -> pieces.getOrNull(selected)
            MercatorPhase.INTRO, MercatorPhase.PAUSE, MercatorPhase.EXIT -> null
        }
    val seconds get() = ceil(remaining).toInt()
    val won get() = phase == MercatorPhase.RESULT && remaining > 0
    val changing get() = transition > 0.0 || (pieces.isNotEmpty() && pieces.all { it.matched })

    private fun start() {
        seed = Random(seed).nextLong()
        phase = MercatorPhase.PLAY
        transition = 0.0
        score = 0
        remaining = 40.0
        level = 1
        focus = 0
        deal()
    }

    private fun deal() {
        selected = 0
        elapsed = 0.0
        carried = false
        held = null
        val random = Random(seed + level)
        val count = when (level) { 1 -> 3; 10 -> 10; else -> 6 }
        val placed = ArrayList<MercatorPiece>()
        for (shape in current.shapes.shuffled(random).take(count)) {
            val p = MercatorPiece(shape, placed.size)
            // Keep every handle reachable, leaving room for the original foreground art.
            val left = max(56.0, shape.x - shape.left + 18)
            val right = min(1015.0, MercatorMap.WIDTH - (shape.right - shape.x) - 18)
            val top = max(max(shape.minY, 62.0), shape.y - shape.top + 18)
            val bottom = min(min(shape.maxY, 595.0), 650 - (shape.bottom - shape.y))
            for (attempt in 0..63) {
                val x = random.nextDouble(left, right)
                val y = random.nextDouble(top, bottom)
                if (attempt < 63 && (hypot(x-shape.x, y-shape.y) < 70 ||
                        placed.any { hypot(it.x-x, it.y-y) < 100 })) continue
                p.position(x, y)
                if (!shape.matches(p.rings)) break
            }
            placed.add(p)
        }
        pieces = placed
    }

    fun pause() {
        if (!active) return
        phase = MercatorPhase.PAUSE
        held = null
        focus = 0
    }

    fun key(key: MercatorKey, down: Boolean = true) {
        if (!down) {
            if (held == key) held = null
            return
        }
        val back = key == MercatorKey.BACK || key == MercatorKey.MENU
        when (phase) {
            MercatorPhase.INTRO -> if (key == MercatorKey.OK) start() else if (back) phase = MercatorPhase.EXIT
            MercatorPhase.PLAY -> when {
                key == MercatorKey.BACK && carried -> {
                    held = null
                    pieces[selected].position(oldX, oldY)
                    carried = false
                    play(MercatorCue.PLACE)
                }
                back -> pause()
                changing -> return
                key == MercatorKey.OK -> toggle()
                carried -> {
                    held = key
                    heldFor = 0.0
                    move(key, 9.0)
                }
                else -> select(key)
            }
            MercatorPhase.PAUSE, MercatorPhase.RESULT -> {
                val paused = phase == MercatorPhase.PAUSE
                val count = if (paused) 4 else 2
                when {
                    back -> phase = if (paused) MercatorPhase.PLAY else MercatorPhase.EXIT
                    key != MercatorKey.OK -> focus = (focus + count + key.dx + key.dy) % count
                    focus == count-1 -> phase = MercatorPhase.EXIT
                    !paused || focus == 1 -> start()
                    focus == 0 -> phase = MercatorPhase.PLAY
                    else -> muted = !muted
                }
            }
            MercatorPhase.EXIT -> Unit
        }
    }

    // Sorting by the pressed axis guarantees a route to overlapping islands too.
    private fun select(key: MercatorKey) {
        val order = pieces.filterNot { it.matched }.sortedBy { if (key.dx != 0) it.x else it.y }
        val index = order.indexOfFirst { it.index == selected }
        selected = order[(index + order.size + key.dx + key.dy) % order.size].index
    }

    private fun move(key: MercatorKey, distance: Double) {
        val piece = pieces[selected]
        piece.position(piece.x + key.dx*distance, piece.y + key.dy*distance)
    }

    private fun toggle() {
        val piece = pieces[selected]
        held = null
        carried = !carried
        if (carried) {
            oldX = piece.x
            oldY = piece.y
            play(MercatorCue.PICKUP)
        } else if (!piece.shape.matches(piece.rings)) {
            play(MercatorCue.PLACE)
        } else {
            piece.position(piece.shape.x, piece.shape.y, lock = true)
            piece.flash = 1.5
            play(MercatorCue.MATCH)
            score += when {
                elapsed < 3 -> 250
                elapsed < 6 -> 200
                elapsed < 9 -> 150
                else -> 100
            }
            val next = pieces.filterNot { it.matched }.minByOrNull { hypot(it.x-piece.x, it.y-piece.y) }
            if (next != null) selected = next.index
        }
    }

    /** Integrate the speed curve so taps, holds and low frame rates travel equally far. */
    private fun travel(t: Double): Double {
        val moving = max(0.0, t - .13)
        val ramp = min(moving, .55)
        return 155*moving + 375*ramp*ramp + 412.5*(moving-ramp)
    }

    fun advance(delta: Double) {
        if (!active || delta <= 0) return
        for (p in pieces) p.flash = max(0.0, p.flash-delta)
        if (changing) {
            val before = transition
            transition += delta
            if (before < 1 && transition >= 1) {
                if (level == 10) {
                    finish()
                    return
                }
                play(MercatorCue.CLOSE)
            }
            if (before < 1.5 && transition >= 1.5) {
                level++
                // game.js awards time using the level just completed. The
                // geodesic round is last, so its +100 branch is never used.
                remaining += 50
                deal()
                play(MercatorCue.LEVEL)
            }
            if (before < 2.25 && transition >= 2.25) play(MercatorCue.OPEN)
            if (transition >= 2.75) transition = 0.0
            return
        }
        remaining = max(0.0, remaining-delta)
        elapsed += delta
        if (remaining <= 1e-8) {
            remaining = 0.0
            finish()
            return
        }
        held?.let {
            val distance = travel(heldFor + delta) - travel(heldFor)
            heldFor += delta
            if (distance > 0) move(it, distance)
        }
    }

    private fun finish() {
        phase = MercatorPhase.RESULT
        held = null
        carried = false
        transition = 0.0
        focus = 0
    }

    /** Restore the same draw of countries without parceling polygons or bitmaps. */
    fun save(): ByteArray = ByteArrayOutputStream().also { bytes ->
        DataOutputStream(bytes).use { out ->
            out.writeInt(phase.ordinal)
            out.writeLong(seed)
            out.writeInt(level)
            out.writeInt(score)
            out.writeInt(focus)
            out.writeDouble(remaining)
            out.writeDouble(elapsed)
            out.writeDouble(transition)
            out.writeInt(selected)
            out.writeBoolean(muted)
            out.writeBoolean(carried)
            out.writeDouble(oldX)
            out.writeDouble(oldY)
            for (p in pieces) {
                out.writeDouble(p.x)
                out.writeDouble(p.y)
                out.writeBoolean(p.matched)
                out.writeDouble(p.flash)
            }
        }
    }.toByteArray()

    fun restore(bytes: ByteArray) {
        DataInputStream(ByteArrayInputStream(bytes)).use { src ->
            phase = MercatorPhase.values()[src.readInt()]
            seed = src.readLong()
            level = src.readInt()
            if (phase != MercatorPhase.INTRO && phase != MercatorPhase.EXIT) deal()
            score = src.readInt()
            focus = src.readInt()
            remaining = src.readDouble()
            elapsed = src.readDouble()
            transition = src.readDouble()
            selected = src.readInt()
            muted = src.readBoolean()
            carried = src.readBoolean()
            oldX = src.readDouble()
            oldY = src.readDouble()
            for (p in pieces) {
                p.position(src.readDouble(),src.readDouble(),src.readBoolean())
                p.flash = src.readDouble()
            }
        }
        pause()
    }
}
