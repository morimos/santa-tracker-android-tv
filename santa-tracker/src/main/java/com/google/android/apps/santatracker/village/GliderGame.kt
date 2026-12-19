/* Google Santa Tracker Glider, Copyright 2015 Google Inc. All rights reserved.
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

internal enum class GliderPhase { INTRO, FLIGHT, PAUSE, RESULT, EXIT }
internal enum class GliderKey { LEFT, RIGHT, UP, DOWN, OK, BACK, MENU }
internal enum class GliderCue { DROP, SCORE, CLOCK, CRASH }

internal data class GliderChimney(val points: Int, val x: Double, val y: Double) {
    val width = 6.0 - points / 100
}

/** CSS dimensions size the art, JS dimensions define the collision rectangles. */
internal class GliderBuilding(
    val image: String, val width: Double, val height: Double,
    val hitWidth: Double, val hitHeight: Double, val dx: Double, val dy: Double,
    val chimneys: List<GliderChimney>
) {
    companion object {
        fun read(lines: List<String>) = lines.map { line ->
            val parts = line.split('\t')
            val n = parts.drop(1).map { it.toDouble() }
            GliderBuilding(parts.first(), n[0], n[1], n[2], n[3], n[4], n[5],
                (6 until n.size step 3).map { GliderChimney(n[it].toInt(), n[it+1], n[it+2]) })
        }.also { require(it.size == 26) }
    }
}

internal class GliderHouse(val index: Int, val shape: GliderBuilding, var x: Double) {
    val top = GliderGame.HEIGHT - shape.height
    val hits = DoubleArray(shape.chimneys.size) { -1.0 }
}

internal enum class GliderKind(
    val width: Double, val height: Double, val dx: Double = 0.0, val dy: Double = 0.0,
    val fast: Boolean = false
) {
    BALLOON(5.0,8.0,2.0), BEAM(7.0,63.0,2.0,fast = true), BOX(7.0,75.5,2.0),
    BIRD(9.0,5.0,dy = 3.0), FRISBEE(9.0,4.0,fast = true),
    CANDY(6.0,6.0), CLOCK(6.0,6.0,fast = true), CLOUD(18.0,10.8);

    val prize get() = this == CLOCK || this == CANDY
}

internal class GliderObject(
    val kind: GliderKind, var x: Double, val baseY: Double, val speed: Double, val scale: Double = 1.0
) {
    var age = 0.0
    var caughtAt = -1.0
    val y: Double get() {
        if (kind.prize || kind == GliderKind.CLOUD) return baseY
        val range = if (kind == GliderKind.FRISBEE) 30.0 else 20.0
        return baseY + range - abs(range - age * speed % (range * 2))
    }
}

internal class GliderGift(val image: Int, val x: Double, var y: Double, var velocity: Double = 0.0)

/**
 * The Google desktop scene at 1200 x 675 uses a 10 px em. Both the imported
 * geometry and movement are expressed in em. Fixed steps keep narrow chimney
 * hits and queued drops independent of TV frame rate and key repeat.
 */
internal class GliderGame(
    private val catalog: List<GliderBuilding>,
    var muted: Boolean,
    private var seed: Long = Random.nextLong(),
    private val play: (GliderCue) -> Unit = {}
) {
    companion object {
        const val WIDTH = 120.0
        const val HEIGHT = 67.5
        private const val HZ = 120
        private const val STEP = 1.0 / HZ
        private const val RELEASE = HZ / 5
        private const val COOLDOWN = HZ / 2
        private val obstacles = arrayOf(GliderKind.BALLOON, GliderKind.BEAM, GliderKind.BOX,
            GliderKind.BIRD, GliderKind.FRISBEE)
    }

    var phase = GliderPhase.INTRO
        private set
    var focus = 0
        private set
    var score = 0
        private set
    var x = 0.0
        private set
    var y = HEIGHT * .5
        private set
    var vx = 0.0
        private set
    var vy = 0.0
        private set
    var crashX = 0.0
        private set
    var crashY = 0.0
        private set
    private var hitTick = -3 * HZ
    private var dropTick = -COOLDOWN
    private var tick = 0
    private var remaining = 60 * HZ
    private var bank = 0.0
    val elapsed get() = tick * STEP
    val seconds get() = (remaining + HZ - 1) / HZ
    // The Web scoreboard advertises ten stages but only the clock ends play.
    val level get() = 1 + tick / (14 * HZ)
    val hitAge get() = (tick - hitTick) * STEP
    val dropAge get() = (tick - dropTick) * STEP
    val active get() = phase == GliderPhase.FLIGHT
    val houses = mutableListOf<GliderHouse>()
    val objects = mutableListOf<GliderObject>()
    val gifts = mutableListOf<GliderGift>()
    private var nextItem = 0.0
    private var nextObstacle = 0.0
    private var nextCloud = 0.0
    private var nextBuilding = 0.0
    private val held = BooleanArray(4)
    private val pulses = IntArray(4)
    private var dropping = false

    private fun releaseKeys() {
        held.fill(false)
        pulses.fill(0)
        dropping = false
    }

    private fun start() {
        releaseKeys()
        score = 0
        tick = 0
        remaining = 60 * HZ
        bank = 0.0
        focus = 0
        x = 0.0
        y = HEIGHT * .5
        vx = 0.0
        vy = 0.0
        hitTick = -3 * HZ
        dropTick = -COOLDOWN
        nextItem = 0.0
        nextObstacle = 0.0
        nextCloud = 0.0
        nextBuilding = 0.0
        objects.clear()
        houses.clear()
        gifts.clear()
        phase = GliderPhase.FLIGHT
    }

    fun pause() {
        if (!active) return
        releaseKeys()
        focus = 0
        phase = GliderPhase.PAUSE
    }

    fun key(key: GliderKey, down: Boolean = true) {
        val arrow = key.ordinal in held.indices
        val ok = key == GliderKey.OK
        if (!down) {
            if (arrow) held[key.ordinal] = false
            if (ok) dropping = false
            return
        }
        val back = key == GliderKey.BACK || key == GliderKey.MENU
        when (phase) {
            GliderPhase.INTRO -> if (ok) start() else if (back) phase = GliderPhase.EXIT
            GliderPhase.FLIGHT -> when {
                arrow -> {
                    held[key.ordinal] = true
                    // A short tap can be delivered entirely between two frames.
                    pulses[key.ordinal] = HZ / 10
                    pulses[key.ordinal xor 1] = 0
                }
                ok -> {
                    dropping = true
                    tryDrop()
                }
                else -> pause()
            }
            GliderPhase.PAUSE, GliderPhase.RESULT -> {
                val paused = phase == GliderPhase.PAUSE
                val count = if (paused) 4 else 2
                when {
                    back -> phase = if (paused) GliderPhase.FLIGHT else GliderPhase.EXIT
                    arrow -> {
                        val delta = if (key == GliderKey.LEFT || key == GliderKey.UP) -1 else 1
                        focus = (focus + delta + count) % count
                    }
                    ok && focus == count-1 -> phase = GliderPhase.EXIT
                    ok && (!paused || focus == 1) -> start()
                    ok && focus == 0 -> phase = GliderPhase.FLIGHT
                    ok -> muted = !muted
                }
            }
            GliderPhase.EXIT -> Unit
        }
    }

    private fun tryDrop() {
        if (tick - dropTick < COOLDOWN) return
        dropTick = tick
        play(GliderCue.DROP)
    }

    fun advance(delta: Double) {
        if (!active) return
        bank += delta * HZ
        while (active && bank >= 1.0 - 1e-8) {
            bank -= 1.0
            step()
        }
    }

    private fun step() {
        move()
        if (tick - hitTick >= 3 * HZ) collide()
        if (--remaining <= 0) {
            releaseKeys()
            phase = GliderPhase.RESULT
            focus = 0
            return
        }
        spawn()
        tick++
        for (i in objects.lastIndex downTo 0) {
            val obj = objects[i]
            obj.age += STEP
            obj.x -= obj.speed * STEP
            if (obj.x < -obj.kind.width || obj.caughtAt >= 0.0 &&
                obj.age - obj.caughtAt >= (if (obj.kind.prize) 2.0 else .5)) objects.removeAt(i)
        }
        for (i in houses.lastIndex downTo 0) {
            val house = houses[i]
            house.x -= (13 + 5 * (level - 1)) * STEP
            if (house.x < -house.shape.width) houses.removeAt(i)
        }
        for (i in gifts.lastIndex downTo 0) {
            val gift = gifts[i]
            gift.velocity += 200.0 * STEP
            gift.y += gift.velocity * STEP
            if (gift.y > HEIGHT || deliver(gift)) gifts.removeAt(i)
        }
        // Measure the launch position after the wind-up, including any drift.
        if (tick - dropTick == RELEASE) gifts.add(GliderGift((random()*8).toInt(), x+9.0, y+8.5))
        if (dropping) tryDrop()
    }

    private fun pressed(i: Int) = if (held[i] || pulses[i] > 0) .6 else 0.0

    private fun move() {
        val dx = pressed(1) - pressed(0)
        val dy = pressed(3) - pressed(2)
        for (i in pulses.indices) if (pulses[i] > 0) pulses[i]--
        val accel = 3.0 * STEP
        vx += (dx - vx).coerceIn(-accel, accel)
        vy += (dy - vy).coerceIn(-accel, accel)
        // Keep the entire 20 x 10 sprite visible when a key is held at an edge.
        x = (x + (90 * vx + sin(elapsed * 3)) * STEP).coerceIn(0.0, WIDTH - 20)
        y = (y + (90 * vy + sin(elapsed * 4)) * STEP).coerceIn(0.0, HEIGHT - 10)
    }

    private fun collide() {
        fun overlaps(left: Double, top: Double, width: Double, height: Double) =
            x+5 < left+width && x+15 > left && y+5 < top+height && y+9 > top
        for (obj in objects) {
            val type = obj.kind
            if (type == GliderKind.CLOUD || obj.caughtAt >= 0.0 ||
                !overlaps(obj.x+type.dx, obj.y+type.dy, type.width, type.height)) continue
            if (type.prize || type == GliderKind.BALLOON) obj.caughtAt = obj.age
            when (type) {
                GliderKind.CANDY -> { score += 200 * level; play(GliderCue.SCORE) }
                GliderKind.CLOCK -> { remaining += 5 * HZ; play(GliderCue.CLOCK) }
                else -> return crash()
            }
        }
        for (house in houses) {
            val h = house.shape
            if (overlaps(house.x + h.dx, HEIGHT - h.hitHeight + h.dy, h.hitWidth, h.hitHeight)) return crash()
        }
    }

    private fun crash() {
        hitTick = tick
        crashX = x
        crashY = y
        play(GliderCue.CRASH)
    }

    private fun deliver(gift: GliderGift): Boolean {
        for (house in houses) {
            for ((i, chimney) in house.shape.chimneys.withIndex()) {
                if (house.hits[i] >= 0.0) continue
                val left = house.x + chimney.x
                val top = HEIGHT - house.shape.hitHeight + chimney.y
                if (gift.x < left+chimney.width && gift.x+2.5 > left &&
                    gift.y < top+1 && gift.y+2.5 > top) {
                    house.hits[i] = elapsed
                    score += chimney.points * level
                    play(GliderCue.SCORE)
                    return true
                }
            }
        }
        return false
    }

    private fun random(): Double {
        val rng = Random(seed)
        seed = rng.nextLong()
        return rng.nextDouble()
    }

    private fun spawn() {
        val stage = level - 1
        if (elapsed >= nextItem) {
            val kind = if (random() < .6) GliderKind.CANDY else GliderKind.CLOCK
            val speed = (if (kind.fast) 15.0 else 7.5) * 1.15.pow(stage)
            objects.add(GliderObject(kind, WIDTH, random() * HEIGHT * .4, speed))
            nextItem = elapsed + (6 + 2 * random()) * .95.pow(stage)
        }
        if (elapsed >= nextObstacle) {
            val kind = obstacles[(random() * obstacles.size).toInt()]
            val margin = if (kind == GliderKind.BEAM || kind == GliderKind.BOX) kind.height else 0.0
            // The desktop obstacle code deliberately uses the same base speeds as items.
            val speed = (if (kind.fast) 15.0 else 7.5) * 1.25.pow(stage)
            objects.add(GliderObject(kind, WIDTH, random() * HEIGHT * .4 - margin, speed))
            nextObstacle = elapsed + (6 + 2 * random()) * .95.pow(stage)
        }
        if (elapsed >= nextBuilding) {
            val index = (random() * catalog.size).toInt()
            houses.add(GliderHouse(index, catalog[index], WIDTH))
            nextBuilding = elapsed + .5 + 2.7 * .7.pow(stage)
        }
        if (elapsed >= nextCloud) {
            val size = (random() * 3).toInt()
            objects.add(GliderObject(GliderKind.CLOUD, WIDTH, random() * HEIGHT * .6,
                12.0 - 3 * size, 1.0 - .25 * size))
            nextCloud = elapsed + 3.25 + 2.5 * random()
        }
    }

    fun save(): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeUTF(phase.name)
            out.writeBoolean(muted)
            for (i in intArrayOf(focus,score,tick,remaining,hitTick,dropTick)) out.writeInt(i)
            out.writeLong(seed)
            for (d in doubleArrayOf(bank,x,y,vx,vy,crashX,crashY,nextItem,nextObstacle,nextCloud,nextBuilding)) out.writeDouble(d)
            out.writeInt(houses.size)
            for (h in houses) {
                out.writeInt(h.index)
                out.writeDouble(h.x)
                for (time in h.hits) out.writeDouble(time)
            }
            out.writeInt(objects.size)
            for (o in objects) {
                out.writeUTF(o.kind.name)
                for (d in doubleArrayOf(o.x,o.baseY,o.speed,o.scale,o.age,o.caughtAt)) out.writeDouble(d)
            }
            out.writeInt(gifts.size)
            for (g in gifts) {
                out.writeInt(g.image)
                out.writeDouble(g.x)
                out.writeDouble(g.y)
                out.writeDouble(g.velocity)
            }
        }
        return bytes.toByteArray()
    }

    fun restore(data: ByteArray) {
        releaseKeys()
        DataInputStream(ByteArrayInputStream(data)).use { input ->
            phase = GliderPhase.valueOf(input.readUTF())
            muted = input.readBoolean()
            focus = input.readInt()
            score = input.readInt()
            tick = input.readInt()
            remaining = input.readInt()
            hitTick = input.readInt()
            dropTick = input.readInt()
            seed = input.readLong()
            bank = input.readDouble()
            x = input.readDouble()
            y = input.readDouble()
            vx = input.readDouble()
            vy = input.readDouble()
            crashX = input.readDouble()
            crashY = input.readDouble()
            nextItem = input.readDouble()
            nextObstacle = input.readDouble()
            nextCloud = input.readDouble()
            nextBuilding = input.readDouble()
            houses.clear()
            repeat(input.readInt()) {
                val i = input.readInt()
                val h = GliderHouse(i, catalog[i], input.readDouble())
                for (j in h.hits.indices) h.hits[j] = input.readDouble()
                houses.add(h)
            }
            objects.clear()
            repeat(input.readInt()) {
                val o = GliderObject(GliderKind.valueOf(input.readUTF()), input.readDouble(),
                    input.readDouble(), input.readDouble(), input.readDouble())
                o.age = input.readDouble()
                o.caughtAt = input.readDouble()
                objects.add(o)
            }
            gifts.clear()
            repeat(input.readInt()) {
                gifts.add(GliderGift(input.readInt(),input.readDouble(),input.readDouble(),input.readDouble()))
            }
        }
        pause()
    }
}
