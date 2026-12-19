/* Google Santa Tracker Present Drop, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.pow
import kotlin.random.Random

internal enum class PresentDropPhase { INTRO, RUN, PAUSE, RESULT, EXIT }
internal enum class PresentDropKey { LEFT, RIGHT, UP, DOWN, OK, BACK, MENU }
internal enum class PresentDropCue { DROP, SCORE, MISS, LEVEL }

/** Web stage coordinates and fixed 60 Hz semi-implicit gravity for consistent lip crossings. */
internal class PresentDropGame(
    var muted: Boolean,
    private var seed: Int = Random.nextInt(),
    private val play: (PresentDropCue) -> Unit = {}
) {
    companion object {
        const val FPS = 60
        const val LEVEL_TICKS = 21 * FPS
        const val LEVELS = 10
        const val RELOAD = FPS / 2
        private const val START = 60 * FPS
    }

    class Gift(val left: Double, var y: Double = 102.0, var velocity: Double = 0.0)

    class Train(val large: Boolean, var x: Double = 1000.0) {
        var hits = 0
        var flag = ""
        var flagTicks = 0
        val lip = if (large) 497 else 524

        // present.js measures from the left edge of the gift, including partial overlaps.
        fun catches(gift: Gift, previousY: Double) = previousY < lip && gift.y > lip &&
            abs(gift.left - x - 70) < (if (large) 55 else 45)

        fun hit(level: Int): Int {
            hits++
            val points = ((if (large) 10 else 20) * level) shl hits
            flag = points.toString()
            flagTicks = 36
            return points
        }
    }

    val gifts = mutableListOf<Gift>()
    val trains = mutableListOf<Train>()
    var phase = PresentDropPhase.INTRO
        private set
    var focus = 0
        private set
    var tick = 0
        private set
    var score = 0
        private set
    var x = 450.0
        private set
    var pullingRight = false
        private set
    var reload = 0
        private set
    private var direction = 0
    private var pressedAt = 0
    private var limit = START
    private var bank = 0.0
    private var nextTrain = 0

    val active get() = phase == PresentDropPhase.RUN
    val moving get() = active && (direction < 0 && x > 225 || direction > 0 && x < 680)
    val seconds get() = (limit - tick + FPS - 1) / FPS
    val level get() = (tick / LEVEL_TICKS + 1).coerceAtMost(LEVELS)
    val speed get() = 150 + 30 * (level - 1)
    val won get() = tick == LEVEL_TICKS * LEVELS

    private fun start() {
        phase = PresentDropPhase.RUN
        focus = 0
        tick = 0
        score = 0
        x = 450.0
        pullingRight = false
        reload = 0
        direction = 0
        limit = START
        bank = 0.0
        nextTrain = 0
        gifts.clear()
        trains.clear()
    }

    fun pause() {
        if (!active) return
        phase = PresentDropPhase.PAUSE
        direction = 0
        focus = 0
    }

    fun key(key: PresentDropKey, down: Boolean = true) {
        val arrow = when (key) {
            PresentDropKey.LEFT -> -1
            PresentDropKey.RIGHT -> 1
            else -> 0
        }
        if (!down) {
            if (active && arrow != 0 && direction == arrow) {
                // Some remotes deliver both edges of a short tap inside one display frame.
                if (pressedAt == tick) move()
                direction = 0
            }
            return
        }
        val ok = key == PresentDropKey.OK
        val back = key == PresentDropKey.BACK || key == PresentDropKey.MENU
        when (phase) {
            PresentDropPhase.INTRO -> if (ok) start() else if (back) phase = PresentDropPhase.EXIT
            PresentDropPhase.RUN -> when {
                back -> pause()
                arrow != 0 -> {
                    direction = arrow
                    pressedAt = tick
                    if (moving) pullingRight = arrow > 0
                }
                (ok || key == PresentDropKey.DOWN) && reload == 0 -> {
                    gifts.add(Gift(x - 10))
                    reload = RELOAD
                    play(PresentDropCue.DROP)
                }
            }
            PresentDropPhase.PAUSE, PresentDropPhase.RESULT -> {
                val paused = phase == PresentDropPhase.PAUSE
                val count = if (paused) 4 else 2
                when {
                    back -> phase = if (paused) PresentDropPhase.RUN else PresentDropPhase.EXIT
                    !ok -> {
                        val delta = if (key == PresentDropKey.UP || arrow < 0) -1 else 1
                        focus = (focus + delta + count) % count
                    }
                    focus == count - 1 -> phase = PresentDropPhase.EXIT
                    !paused || focus == 1 -> start()
                    focus == 2 -> muted = !muted
                    else -> phase = PresentDropPhase.RUN
                }
            }
            PresentDropPhase.EXIT -> return
        }
    }

    fun advance(delta: Double) {
        if (!active || delta <= 0.0) return
        bank += delta * FPS
        while (active && bank >= 1.0 - 1e-9) {
            bank -= 1.0
            step()
        }
    }

    private fun move() {
        x = (x + direction * 400.0 / FPS).coerceIn(225.0,680.0)
    }

    private fun step() {
        tick++
        move()
        if (reload > 0) reload--
        if (won || tick >= limit) {
            phase = PresentDropPhase.RESULT
            direction = 0
            focus = 0
            return
        }
        if (tick % LEVEL_TICKS == 0) play(PresentDropCue.LEVEL)
        if (--nextTrain <= 0) {
            // Advance the saved seed once per train. No RNG state depends on drawing or audio.
            val random = Random(seed)
            seed = random.nextInt()
            trains.add(Train(random.nextBoolean()))
            nextTrain = ceil(FPS * (.5 + (2 + 2 * random.nextDouble()) * .8.pow(level - 1))).toInt()
        }
        for (i in trains.indices.reversed()) {
            val train = trains[i]
            train.x -= speed.toDouble() / FPS
            if (train.flagTicks > -12) train.flagTicks--
            if (train.x <= -300) trains.removeAt(i)
        }
        for (i in gifts.indices.reversed()) {
            val gift = gifts[i]
            if (gift.y >= 660) {
                gifts.removeAt(i)
                play(PresentDropCue.MISS)
                continue
            }
            val previousY = gift.y
            gift.velocity += 2000.0 / FPS
            gift.y = (gift.y + gift.velocity / FPS).coerceAtMost(660.0)
            for (j in trains.indices) {
                val train = trains[j]
                if (train.catches(gift, previousY)) {
                    gifts.removeAt(i)
                    score += train.hit(level)
                    limit += FPS // game.js hitChimney() awards one second.
                    play(PresentDropCue.SCORE)
                    break
                }
            }
        }
    }

    /** Restore in pause, never synthesize a held direction after a lifecycle interruption. */
    fun save(): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeInt(seed)
            out.writeBoolean(muted)
            out.writeInt(phase.ordinal)
            out.writeInt(focus)
            out.writeInt(tick)
            out.writeInt(score)
            out.writeDouble(x)
            out.writeBoolean(pullingRight)
            out.writeInt(reload)
            out.writeInt(limit)
            out.writeDouble(bank)
            out.writeInt(nextTrain)
            out.writeInt(gifts.size)
            for (gift in gifts) {
                out.writeDouble(gift.left)
                out.writeDouble(gift.y)
                out.writeDouble(gift.velocity)
            }
            out.writeInt(trains.size)
            for (train in trains) {
                out.writeBoolean(train.large)
                out.writeDouble(train.x)
                out.writeInt(train.hits)
                out.writeUTF(train.flag)
                out.writeInt(train.flagTicks)
            }
        }
        return bytes.toByteArray()
    }

    fun restore(bytes: ByteArray) {
        DataInputStream(bytes.inputStream()).use { input ->
            seed = input.readInt()
            muted = input.readBoolean()
            phase = PresentDropPhase.entries[input.readInt()]
            focus = input.readInt()
            tick = input.readInt()
            score = input.readInt()
            x = input.readDouble()
            pullingRight = input.readBoolean()
            reload = input.readInt()
            limit = input.readInt()
            bank = input.readDouble()
            nextTrain = input.readInt()
            gifts.clear()
            repeat(input.readInt()) {
                gifts.add(Gift(input.readDouble(), input.readDouble(), input.readDouble()))
            }
            trains.clear()
            repeat(input.readInt()) {
                trains.add(Train(input.readBoolean(), input.readDouble()).apply {
                    hits = input.readInt()
                    flag = input.readUTF()
                    flagTicks = input.readInt()
                })
            }
        }
        direction = 0
        pause()
    }
}
