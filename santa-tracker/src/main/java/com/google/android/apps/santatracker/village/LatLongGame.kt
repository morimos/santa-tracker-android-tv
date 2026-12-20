/* Google Santa Tracker Present Delivery, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.ceil
import kotlin.random.Random

internal enum class LatLongKey(val dx: Int = 0, val dy: Int = 0) {
    LEFT(-1), RIGHT(1), UP(0, -1), DOWN(0, 1), OK, BACK, MENU
}
internal enum class LatLongPhase { INTRO, PLAY, PAUSE, RESULT, EXIT }
internal enum class LatLongCue { OVER, FAILURE, SUCCESS, JETPACK, CLOSE, OPEN }

/** A cell is column * 5 + row. Only one copy of each address can be on the conveyor. */
internal class LatLongGame(
    var muted: Boolean,
    private var seed: Int = Random.nextInt(),
    private val play: (LatLongCue) -> Unit = {}
) {
    companion object {
        const val WIDTH = 1600
        const val FPS = 60
        const val LEVELS = 5
        const val TRANSITION = 105 // 500 ms close, 750 ms hold, 500 ms open
        private val counts = intArrayOf(2, 4, 8, 16, 50)
        private val speeds = intArrayOf(0, 32, 50, 64, 96)
        private const val CYCLE = 1200
        private const val SPACING = 152
        private const val GIFT_WIDTH = 130
        private const val WAITING = -1
        private const val MISSED = -2
    }

    class Gift(val slot: Int, val cell: Int, val tilt: Float, var pickedAt: Int = WAITING) {
        val column get() = cell / 5
        val row get() = cell % 5
    }

    val gifts = ArrayList<Gift>(25)
    var phase = LatLongPhase.INTRO
        private set
    var focus = 0
        private set
    var cell = 12
        private set
    var level = 1
        private set
    var score = 0
        private set
    var tick = 0
        private set
    var transition = 0
        private set
    var wrongCell = -1
        private set
    var wrongTicks = 0
        private set
    var missTicks = 0
        private set
    private var time = 60 * FPS
    private var bank = 0.0
    private var levelStart = 0
    private var cycle = 0
    private var spawned = 0

    val active get() = phase == LatLongPhase.PLAY
    val won get() = phase == LatLongPhase.RESULT && time > 0
    val seconds get() = (time + FPS - 1) / FPS
    val speed get() = speeds[level - 1]
    val count get() = counts[level - 1]
    val distance get() = (tick - levelStart) * speed / FPS.toFloat()
    // present.js accelerates the entire pickup + delivery animation with belt speed.
    val flightTicks get() = ceil((2500 - 9 * speed) * FPS / 1000.0).toInt()

    private fun origin(slot: Int) =
        (if (speed == 0) (WIDTH - count * SPACING) / 2 else WIDTH) + slot * SPACING

    fun left(gift: Gift) = origin(gift.slot) - distance
    fun visible(gift: Gift) = gift.pickedAt == WAITING && left(gift) > -GIFT_WIDTH && left(gift) < WIDTH
    fun flying(gift: Gift) = gift.pickedAt >= 0 && tick - gift.pickedAt < flightTicks

    private fun start() {
        phase = LatLongPhase.PLAY
        focus = 0
        tick = 0
        score = 0
        cell = 12
        time = 60 * FPS
        bank = 0.0
        transition = 0
        beginLevel(1)
    }

    private fun beginLevel(number: Int) {
        level = number
        levelStart = tick
        time += 20 * FPS // The Web game calls bumpLevel_ even on the first level.
        cycle = 0
        spawned = 0
        wrongTicks = 0
        wrongCell = -1
        missTicks = 0
        gifts.clear()
        fillBelt()
    }

    /** Recycle old slots only at the Web texture boundary, keeping in-flight gifts reserved. */
    private fun fillBelt() {
        gifts.removeAll { origin(it.slot) + GIFT_WIDTH < cycle * CYCLE && !flying(it) }
        val pool = (0 until 25).filterTo(ArrayList()) { id -> gifts.none { it.cell == id } }
        val random = Random(seed)
        while (spawned < count && origin(spawned) < WIDTH + (cycle + 1) * CYCLE && pool.isNotEmpty()) {
            val address = pool.removeAt(random.nextInt(pool.size))
            gifts.add(Gift(spawned++, address, random.nextFloat() * 20 - 10))
        }
        seed = random.nextInt()
    }

    fun pause() {
        if (!active) return
        phase = LatLongPhase.PAUSE
        focus = 0
    }

    fun key(key: LatLongKey) {
        val back = key == LatLongKey.BACK || key == LatLongKey.MENU
        val ok = key == LatLongKey.OK
        when (phase) {
            LatLongPhase.INTRO -> if (ok) start() else if (back) phase = LatLongPhase.EXIT
            LatLongPhase.PLAY -> when {
                back -> pause()
                transition > 0 -> return
                ok -> deliver()
                else -> {
                    val column = (cell / 5 + key.dx).coerceIn(0, 4)
                    val row = (cell % 5 + key.dy).coerceIn(0, 4)
                    if (cell != column * 5 + row) play(LatLongCue.OVER)
                    cell = column * 5 + row
                }
            }
            LatLongPhase.PAUSE, LatLongPhase.RESULT -> {
                val paused = phase == LatLongPhase.PAUSE
                val size = if (paused) 4 else 2
                when {
                    back -> phase = if (paused) LatLongPhase.PLAY else LatLongPhase.EXIT
                    !ok -> focus = (focus + size + key.dx + key.dy) % size
                    focus == size - 1 -> phase = LatLongPhase.EXIT
                    !paused || focus == 1 -> start()
                    focus == 2 -> muted = !muted
                    else -> phase = LatLongPhase.PLAY
                }
            }
            LatLongPhase.EXIT -> Unit
        }
    }

    private fun deliver() {
        val gift = gifts.firstOrNull { it.cell == cell && visible(it) }
        if (gift == null) {
            wrongCell = cell
            wrongTicks = FPS
            play(LatLongCue.FAILURE)
            return
        }
        wrongTicks = 0
        gift.pickedAt = tick
        score += 10
        time += 3 * FPS
        play(LatLongCue.SUCCESS)
        play(LatLongCue.JETPACK)
    }

    fun advance(delta: Double) {
        if (!active || delta <= 0.0) return
        bank += delta * FPS
        while (active && bank >= 1.0 - 1e-9) {
            bank -= 1.0
            step()
        }
    }

    private fun finish() {
        phase = LatLongPhase.RESULT
        focus = 0
        transition = 0
    }

    private fun step() {
        tick++
        if (--time <= 0) return finish()
        if (wrongTicks > 0) wrongTicks--
        if (missTicks > 0) missTicks--
        if (transition > 0) {
            transition--
            if (transition == TRANSITION - 30) beginLevel(level + 1)
            if (transition == 30) play(LatLongCue.OPEN)
        }
        if (distance > (cycle + 1) * CYCLE) {
            cycle++
            fillBelt()
        }
        var pending = spawned < count
        for (i in gifts.indices) {
            val gift = gifts[i]
            if (gift.pickedAt == WAITING && left(gift) < -GIFT_WIDTH) {
                gift.pickedAt = MISSED
                missTicks = FPS
                time = (time - 6 * FPS).coerceAtLeast(0)
                if (time == 0) return finish()
            }
            if (gift.pickedAt == WAITING || flying(gift)) pending = true
        }
        // A matched gift scores at pickup but counts towards completion only once it lands.
        if (!pending && transition == 0) {
            if (level == LEVELS) return finish()
            transition = TRANSITION
            play(LatLongCue.CLOSE)
        }
    }

    fun save(): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeBoolean(muted)
            out.writeDouble(bank)
            for (value in intArrayOf(seed, phase.ordinal, focus, cell, level, score, tick, transition,
                    wrongCell, wrongTicks, missTicks, time, levelStart, cycle, spawned, gifts.size)) {
                out.writeInt(value)
            }
            for (gift in gifts) {
                out.writeInt(gift.slot)
                out.writeInt(gift.cell)
                out.writeFloat(gift.tilt)
                out.writeInt(gift.pickedAt)
            }
        }
        return bytes.toByteArray()
    }

    fun restore(bytes: ByteArray) {
        DataInputStream(bytes.inputStream()).use { input ->
            muted = input.readBoolean()
            bank = input.readDouble()
            seed = input.readInt()
            phase = LatLongPhase.entries[input.readInt()]
            focus = input.readInt()
            cell = input.readInt()
            level = input.readInt()
            score = input.readInt()
            tick = input.readInt()
            transition = input.readInt()
            wrongCell = input.readInt()
            wrongTicks = input.readInt()
            missTicks = input.readInt()
            time = input.readInt()
            levelStart = input.readInt()
            cycle = input.readInt()
            spawned = input.readInt()
            gifts.clear()
            repeat(input.readInt()) {
                gifts.add(Gift(input.readInt(), input.readInt(), input.readFloat(), input.readInt()))
            }
        }
        pause()
    }
}
