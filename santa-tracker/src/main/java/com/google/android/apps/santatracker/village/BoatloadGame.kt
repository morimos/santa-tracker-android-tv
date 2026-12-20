/* Google Santa Tracker Boatload, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.random.Random

internal enum class BoatloadPhase { INTRO, RUN, PAUSE, RESULT, EXIT }
internal enum class BoatloadKey { LEFT, RIGHT, UP, DOWN, OK, BACK, MENU }
internal enum class BoatloadCue { SHOT, ICE, WATER, RED, YELLOW }

/** Boatload's desktop river at 1600 × 900. Simulation time also drives winding and reloading. */
internal class BoatloadGame(
    var muted: Boolean,
    private var seed: Int = Random.nextInt(),
    private val play: (BoatloadCue) -> Unit = {}
) {
    companion object {
        const val FPS = 60
        const val HEIGHT = 900
        const val MIN_Y = HEIGHT * .15
        const val MAX_Y = HEIGHT * .82
        const val BOAT_X = 850
        const val START_X = 166.0
        const val END_X = 830.0
        const val LEVEL_TICKS = FPS * 21
        const val LEVELS = 10
        private const val WIND = 18
        private const val RELEASE = 6
        private const val RELOAD = FPS / 2
    }

    // constants.js uses logical collision dimensions, slightly different from the artwork.
    enum class Vessel(val width: Int, val height: Int, val speed: Double) {
        YELLOW(89, 195, .8), RED(81, 164, 1.0), FAST(81, 173, 1.2)
    }
    enum class Floe(val width: Int, val height: Int, val speed: Double) {
        TALL(98, 162, .9), SMALL(49, 57, 1.4), WIDE(111, 120, .8),
        SHORT(64, 73, 1.3), LARGE(95, 124, 1.1), MEDIUM(84, 87, 1.3)
    }

    class Gift(var x: Double, var y: Double, val speed: Double, val color: Int) {
        // present.js uses a 30 px window ahead of the package and 10 px vertical tolerance.
        fun touches(targetX: Double, top: Double, center: Double) =
            targetX >= x && targetX < x + 30 && abs(y - top - center) <= center + 10

        fun write(out: DataOutputStream) {
            out.writeDouble(x)
            out.writeDouble(y)
            out.writeDouble(speed)
            out.writeInt(color)
        }
    }

    class Boat(val kind: Vessel, var top: Double = HEIGHT.toDouble(), var hits: Int = 0) {
        val bottom get() = top + kind.height
        fun catches(gift: Gift) = gift.touches(BOAT_X.toDouble(), top, kind.height / 2.0 - 10)
    }

    class Iceberg(val kind: Floe, val left: Double, var bottom: Double = 0.0) {
        val cargo = mutableListOf<Gift>()
        val top get() = bottom - kind.height
        fun catches(gift: Gift) = gift.touches(left + kind.width / 2.0 - 5, top + 10, kind.height / 2.0 - 20)
    }

    class Impact(val gift: Gift, val points: Int, val tick: Int) {
        val label = points.toString()
    }

    val boats = mutableListOf<Boat>()
    val icebergs = mutableListOf<Iceberg>()
    val gifts = mutableListOf<Gift>()
    val impacts = mutableListOf<Impact>()
    var phase = BoatloadPhase.INTRO
        private set
    var focus = 0
        private set
    var score = 0
        private set
    var tick = 0
        private set
    var y = HEIGHT / 2.0
        private set
    var reload = 0
        private set
    var color = 0
        private set
    private var bank = 0.0
    private var limit = FPS * 60
    private var nextBoat = 0
    private var pendingBoat: Vessel? = null
    private var nextIce = 0
    private var direction = 0
    private var movedAt = 0
    private var held: BoatloadKey? = null
    private var pressedAt = 0
    private var windTicks = 0
    private var releasedPower = -1

    val active get() = phase == BoatloadPhase.RUN
    val level get() = (tick / LEVEL_TICKS + 1).coerceAtMost(LEVELS)
    val seconds get() = (limit - tick + FPS - 1) / FPS
    val won get() = tick == LEVEL_TICKS * LEVELS
    val boatSpeed get() = 50 + (level - 1) * 10
    val iceSpeed get() = 60 + (level - 1) * 5
    val stretching get() = active && reload == 0 && (held != null || releasedPower >= 0)
    private val heldPower get() = ((tick - pressedAt) * 100 / FPS).coerceAtMost(20)
    val pull: Float get() {
        val power = if (releasedPower >= 0) releasedPower else heldPower
        val progress = if (windTicks <= WIND) windTicks.toFloat() / WIND
            else (WIND + RELEASE - windTicks).toFloat() / RELEASE
        return power * .15f * progress
    }

    private fun start() {
        phase = BoatloadPhase.RUN
        focus = 0
        score = 0
        tick = 0
        limit = 60 * FPS
        bank = 0.0
        nextBoat = 0
        pendingBoat = null
        nextIce = 0
        y = HEIGHT / 2.0
        direction = 0
        held = null
        windTicks = 0
        releasedPower = -1
        reload = 0
        color = Random(seed).nextInt(3)
        boats.clear()
        icebergs.clear()
        gifts.clear()
        impacts.clear()
    }

    fun pause() {
        if (!active) return
        phase = BoatloadPhase.PAUSE
        focus = 0
        direction = 0
        held = null
        if (releasedPower < 0) windTicks = 0
    }

    /** Use the remote's event duration when available, even if both edges arrive in one frame. */
    fun key(key: BoatloadKey, down: Boolean = true, durationMs: Long? = null, canceled: Boolean = false) {
        val arrow = when (key) {
            BoatloadKey.UP -> -1
            BoatloadKey.DOWN -> 1
            else -> 0
        }
        if (!down) {
            if (!active) return
            if (arrow != 0 && direction == arrow) {
                if (movedAt == tick && !canceled) move()
                direction = 0
            }
            if (key == held) {
                held = null
                if (canceled || reload > 0) windTicks = 0
                else releasedPower = durationMs?.coerceIn(0L, 200L)?.toInt()?.div(10) ?: heldPower
            }
            return
        }
        val ok = key == BoatloadKey.OK
        val back = key == BoatloadKey.BACK || key == BoatloadKey.MENU
        when (phase) {
            BoatloadPhase.INTRO -> if (ok) start() else if (back) phase = BoatloadPhase.EXIT
            BoatloadPhase.RUN -> when {
                back -> pause()
                arrow != 0 -> {
                    direction = arrow
                    movedAt = tick
                }
                (ok || key == BoatloadKey.RIGHT) && held == null && releasedPower < 0 -> {
                    held = key
                    pressedAt = tick
                }
            }
            BoatloadPhase.PAUSE, BoatloadPhase.RESULT -> {
                val paused = phase == BoatloadPhase.PAUSE
                val count = if (paused) 4 else 2
                when {
                    back -> phase = if (paused) BoatloadPhase.RUN else BoatloadPhase.EXIT
                    !ok -> {
                        val delta = if (key == BoatloadKey.LEFT || arrow < 0) -1 else 1
                        focus = (focus + delta + count) % count
                    }
                    focus == count - 1 -> phase = BoatloadPhase.EXIT
                    !paused || focus == 1 -> start()
                    focus == 2 -> muted = !muted
                    else -> phase = BoatloadPhase.RUN
                }
            }
            BoatloadPhase.EXIT -> return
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
        y = (y + direction * 750.0 / FPS).coerceIn(MIN_Y, MAX_Y)
    }

    private fun step() {
        tick++
        if (tick >= limit || won) {
            phase = BoatloadPhase.RESULT
            held = null
            direction = 0
            focus = 0
            return
        }
        move()
        sling()
        if (--nextBoat <= 0) spawnBoat()
        if (--nextIce <= 0) spawnIce()
        for (i in boats.indices.reversed()) {
            val boat = boats[i]
            boat.top -= boatSpeed * boat.kind.speed / FPS
            if (boat.bottom <= 0) boats.removeAt(i)
        }
        for (i in icebergs.indices.reversed()) {
            val ice = icebergs[i]
            val shift = iceSpeed * ice.kind.speed / FPS
            ice.bottom += shift
            for (j in ice.cargo.indices) ice.cargo[j].y += shift
            if (ice.top >= HEIGHT) icebergs.removeAt(i)
        }
        for (i in impacts.indices.reversed()) {
            val effect = impacts[i]
            if (tick - effect.tick >= (if (effect.points == 0) 36 else 24)) impacts.removeAt(i)
        }
        for (i in gifts.indices.reversed()) if (landed(gifts[i])) gifts.removeAt(i)
    }

    private fun sling() {
        if (reload > 0) {
            reload--
            return
        }
        if (!stretching) return
        if (windTicks < WIND || releasedPower >= 0) windTicks++
        if (windTicks < WIND + RELEASE) return
        // controls.js adds .15 every 10 ms. game.js falls back to 400 on a zero-duration tap.
        val speed = if (releasedPower == 0) 400.0 else releasedPower * .15 * 350.0
        gifts.add(Gift(START_X, y - 10, speed / 3, color))
        // Gift colors are cosmetic. Do not advance the boat and iceberg sequence for a shot.
        color = Random(seed xor tick).nextInt(3)
        releasedPower = -1
        windTicks = 0
        reload = RELOAD
        play(BoatloadCue.SHOT)
    }

    private fun landed(gift: Gift): Boolean {
        if (gift.x >= END_X) {
            impacts.add(Impact(gift, 0, tick))
            play(BoatloadCue.WATER)
            return true
        }
        gift.x = (gift.x + gift.speed / FPS).coerceAtMost(END_X)
        for (i in icebergs.indices) {
            val ice = icebergs[i]
            if (ice.catches(gift)) {
                ice.cargo.add(gift)
                play(BoatloadCue.ICE)
                return true
            }
        }
        for (i in boats.indices) {
            val boat = boats[i]
            if (boat.catches(gift)) {
                boat.hits++
                val points = (50 * level) shl minOf(3, boat.hits)
                score += points
                limit += if (boat.hits == 1) FPS * 2 else FPS
                impacts.add(Impact(gift, points, tick))
                play(if (boat.kind == Vessel.YELLOW) BoatloadCue.YELLOW else BoatloadCue.RED)
                return true
            }
        }
        return false
    }

    private fun random() = Random(seed).also { seed = it.nextInt() }

    private fun spawnBoat() {
        val kind = pendingBoat ?: Vessel.entries.random(random())
        val previous = boats.lastOrNull()
        if (previous != null) {
            // Defer this exact boat until it can travel upstream without overtaking the previous one.
            val left = previous.bottom / (previous.kind.speed * boatSpeed)
            val crossing = HEIGHT / (kind.speed * boatSpeed)
            if (left > crossing) {
                pendingBoat = kind
                nextBoat = ceil((left - crossing) * FPS).toInt()
                return
            }
        }
        val boat = Boat(kind)
        boats.add(boat)
        pendingBoat = null
        val lifetime = boat.bottom / (kind.speed * boatSpeed)
        nextBoat = ceil(minOf(lifetime, 6.5 + random().nextDouble() * 2) * FPS).toInt()
    }

    private fun spawnIce() {
        val rng = random()
        val kind = Floe.entries.random(rng)
        val left = 375 + rng.nextDouble() * 250
        val crossing = (HEIGHT - kind.height) / kind.speed
        for (i in icebergs.indices) {
            val ice = icebergs[i]
            if (crossing < (HEIGHT - ice.top) / ice.kind.speed) {
                nextIce = FPS
                return
            }
        }
        icebergs.add(Iceberg(kind, left))
        nextIce = ceil((2.5 + rng.nextDouble() * 2) * FPS).toInt()
    }

    /** Only committed shots survive a lost window. Recreate an active round in pause. */
    fun save(): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeBoolean(muted)
            out.writeInt(phase.ordinal)
            out.writeInt(focus)
            out.writeInt(seed)
            out.writeInt(score)
            out.writeInt(tick)
            out.writeInt(limit)
            out.writeDouble(bank)
            out.writeDouble(y)
            out.writeInt(nextBoat)
            out.writeInt(pendingBoat?.ordinal ?: -1)
            out.writeInt(nextIce)
            out.writeInt(reload)
            out.writeInt(color)
            out.writeInt(releasedPower)
            out.writeInt(if (releasedPower < 0) 0 else windTicks)
            out.writeInt(boats.size)
            for (boat in boats) {
                out.writeInt(boat.kind.ordinal)
                out.writeDouble(boat.top)
                out.writeInt(boat.hits)
            }
            out.writeInt(icebergs.size)
            for (ice in icebergs) {
                out.writeInt(ice.kind.ordinal)
                out.writeDouble(ice.left)
                out.writeDouble(ice.bottom)
                out.writeInt(ice.cargo.size)
                for (gift in ice.cargo) gift.write(out)
            }
            out.writeInt(gifts.size)
            for (gift in gifts) gift.write(out)
            out.writeInt(impacts.size)
            for (effect in impacts) {
                effect.gift.write(out)
                out.writeInt(effect.points)
                out.writeInt(effect.tick)
            }
        }
        return bytes.toByteArray()
    }

    fun restore(bytes: ByteArray) {
        DataInputStream(bytes.inputStream()).use { input ->
            fun gift() = Gift(input.readDouble(), input.readDouble(), input.readDouble(), input.readInt())
            muted = input.readBoolean()
            phase = BoatloadPhase.entries[input.readInt()]
            focus = input.readInt()
            seed = input.readInt()
            score = input.readInt()
            tick = input.readInt()
            limit = input.readInt()
            bank = input.readDouble()
            y = input.readDouble()
            nextBoat = input.readInt()
            pendingBoat = Vessel.entries.getOrNull(input.readInt())
            nextIce = input.readInt()
            reload = input.readInt()
            color = input.readInt()
            releasedPower = input.readInt()
            windTicks = input.readInt()
            boats.clear()
            repeat(input.readInt()) {
                boats.add(Boat(Vessel.entries[input.readInt()], input.readDouble(), input.readInt()))
            }
            icebergs.clear()
            repeat(input.readInt()) {
                val ice = Iceberg(Floe.entries[input.readInt()], input.readDouble(), input.readDouble())
                repeat(input.readInt()) { ice.cargo.add(gift()) }
                icebergs.add(ice)
            }
            gifts.clear()
            repeat(input.readInt()) { gifts.add(gift()) }
            impacts.clear()
            repeat(input.readInt()) { impacts.add(Impact(gift(), input.readInt(), input.readInt())) }
        }
        held = null
        direction = 0
        pause()
    }
}
