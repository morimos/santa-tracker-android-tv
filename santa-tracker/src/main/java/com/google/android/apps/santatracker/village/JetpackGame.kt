/* Google Santa Tracker Wichtel-Jetpack, Copyright 2015 Google Inc. All rights reserved.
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

internal enum class JetpackPhase { INTRO, FLIGHT, FINISH, PAUSE, RESULT, EXIT }
internal enum class JetpackKey { LEFT, RIGHT, UP, DOWN, OK, BACK, MENU }
internal enum class JetpackCue { PRESENT, PICKUP, CLOCK, HIT, OUT, IN }

/** Variant indices follow the order of the four image groups in jetpack/sass/_items.scss. */
internal enum class JetpackKind(vararg val weights: Double) {
    PRESENT(2.5,2.5,1.5,2.5), BALL(1.0,1.0,1.0,1.0), CANDY(1.0,1.0,1.0,1.0),
    CLOCK(2.0,1.0), DANGER(1.0,2.0,1.5,1.5), CLOUD(1.0,1.0,1.0);

    fun speed(variant: Int) = when (this) {
        PRESENT -> if (variant == 2) 150.0 else 75.0
        BALL, CANDY -> 150.0
        CLOCK -> if (variant == 1) 150.0 else 75.0
        DANGER -> when (variant) { 0 -> 225.0; 1 -> 150.0; else -> 75.0 } * 1.5
        CLOUD -> 120.0 - 30.0*variant
    }
}

internal class JetpackItem(
    val kind: JetpackKind, val variant: Int, var x: Double, var y: Double, val speed: Double
) {
    var age = 0.0
    var caughtAt = -1.0
    var message = ""
    val hit get() = caughtAt >= 0.0
    val horizontal = if (kind != JetpackKind.DANGER) 0 else when (variant) {
        2 -> -1
        3 -> 1
        else -> 0
    }
}

/**
 * Web Jetpack uses a centred 980px spawn area inside the viewport. Keep it
 * independent of display density, with TV margins on either side. Fixed steps
 * avoid missing a 75px hit at high speed, even at the end of stage ten.
 */
internal class JetpackGame(
    var muted: Boolean,
    private var seed: Long = Random.nextLong(),
    private val play: (JetpackCue) -> Unit = {}
) {
    companion object {
        const val WIDTH = 1200
        const val HEIGHT = 675
        const val SPAWN_WIDTH = 980
        const val SIDE = (WIDTH-SPAWN_WIDTH)/2
        const val LEVELS = 10
        const val LEVEL_SECONDS = 21
        const val GOAL_SECONDS = 3.5
        private const val HZ = 120
        private const val STEP = 1.0/HZ
        private const val END_TICK = LEVEL_SECONDS*LEVELS*HZ
        private val prizes = listOf(JetpackKind.PRESENT,JetpackKind.BALL,JetpackKind.CANDY)
    }

    var phase = JetpackPhase.INTRO
        private set
    var focus = 0
        private set
    var score = 0
        private set
    private var tick = 0
    private var timeTicks = 60*HZ
    private var bank = 0.0
    val elapsed get() = tick*STEP
    val seconds get() = (timeTicks+HZ-1)/HZ
    val level get() = min(LEVELS,tick/(LEVEL_SECONDS*HZ)+1)
    val goal get() = max(0.0,elapsed-LEVELS*LEVEL_SECONDS)
    val won get() = tick >= END_TICK && timeTicks > 0
    val active get() = phase == JetpackPhase.FLIGHT || phase == JetpackPhase.FINISH
    val items = mutableListOf<JetpackItem>()
    var x = WIDTH/2.0
        private set
    var y = HEIGHT*.75
        private set
    var vx = 0.0
        private set
    var vy = 0.0
        private set
    var hit = 0
        private set
    var thrust = 0.0
        private set
    private var outside = false
    private var nextItem = 0.0
    private var nextClock = 0.0
    private var nextDanger = 0.0
    private var nextCloud = 0.0
    private val directions = BooleanArray(4)
    private val pulses = IntArray(4)

    private fun start() {
        tick = 0
        timeTicks = 60*HZ
        focus = 0
        score = 0
        hit = 0
        bank = 0.0
        x = WIDTH/2.0
        y = HEIGHT*.75
        vx = 0.0
        vy = 0.0
        thrust = 0.0
        outside = false
        nextItem = 0.0
        nextClock = 0.0
        nextDanger = 0.0
        nextCloud = 0.0
        directions.fill(false)
        pulses.fill(0)
        items.clear()
        phase = JetpackPhase.FLIGHT
    }

    fun pause() {
        if (!active) return
        phase = JetpackPhase.PAUSE
        directions.fill(false)
        pulses.fill(0)
        focus = 0
    }

    private fun resume() {
        phase = if (won) JetpackPhase.FINISH else JetpackPhase.FLIGHT
    }

    fun key(key: JetpackKey, down: Boolean = true) {
        val arrow = key.ordinal < directions.size
        if (!down) {
            if (arrow) directions[key.ordinal] = false
            return
        }
        val ok = key == JetpackKey.OK
        val back = key == JetpackKey.BACK || key == JetpackKey.MENU
        when (phase) {
            JetpackPhase.INTRO -> if (ok) start() else if (back) phase = JetpackPhase.EXIT
            JetpackPhase.FLIGHT, JetpackPhase.FINISH -> if (arrow) {
                val i = key.ordinal
                directions[i] = true
                // A short D-pad tap may start and finish between two TV frames.
                pulses[i] = HZ/10
                pulses[i xor 1] = 0
            } else pause()
            JetpackPhase.PAUSE, JetpackPhase.RESULT -> {
                val paused = phase == JetpackPhase.PAUSE
                val count = if (paused) 4 else 2
                when {
                    back -> if (paused) resume() else phase = JetpackPhase.EXIT
                    arrow -> {
                        val delta = if (key == JetpackKey.LEFT || key == JetpackKey.UP) -1 else 1
                        focus = (focus+delta+count)%count
                    }
                    ok && focus == count-1 -> phase = JetpackPhase.EXIT
                    ok && !paused -> start()
                    ok && focus == 0 -> resume()
                    ok && focus == 1 -> start()
                    ok -> muted = !muted
                }
            }
            JetpackPhase.EXIT -> Unit
        }
    }

    fun advance(delta: Double) {
        if (!active) return
        bank += delta * HZ
        while (active && bank >= 1.0-1e-8) {
            bank -= 1.0
            step()
        }
    }

    private fun step() {
        move()
        for (item in items) {
            if (item.kind == JetpackKind.CLOUD || item.hit) continue
            val dx = x-item.x
            val dy = y-item.y
            if (dx*dx + dy*dy < 75*75) collect(item)
        }

        if (phase == JetpackPhase.FLIGHT) {
            timeTicks--
            if (timeTicks <= 0) {
                timeTicks = 0
                finish()
                return
            }
            spawn()
        }
        tick++
        if (tick == END_TICK) phase = JetpackPhase.FINISH
        if (tick >= END_TICK + GOAL_SECONDS*HZ) finish()

        for (i in items.lastIndex downTo 0) {
            val item = items[i]
            item.age += STEP
            item.y += item.speed*STEP
            item.x += item.speed*STEP*item.horizontal
            if (item.y > HEIGHT+150 || item.x < -200 || item.x > WIDTH+200 ||
                item.hit && item.age-item.caughtAt > 2.0) items.removeAt(i)
        }
    }

    private fun finish() {
        phase = JetpackPhase.RESULT
        focus = 0
    }

    private fun pressed(i: Int) = if (directions[i] || pulses[i] > 0) 1.0 else 0.0

    private fun move() {
        var dx = pressed(1)-pressed(0)
        var dy = pressed(3)-pressed(2)
        for (i in pulses.indices) if (pulses[i] > 0) pulses[i]--
        val norm = max(1.0,hypot(dx,dy))
        dx /= norm
        dy /= norm
        val edge = x < 58 || x > WIDTH-58 || y < 70 || y > HEIGHT-80
        if (edge != outside) {
            outside = edge
            play(if (edge) JetpackCue.OUT else JetpackCue.IN)
        }
        if (x < 58) dx = 1.0 else if (x > WIDTH-58) dx = -1.0
        if (y < 70) dy = 1.0 else if (y > HEIGHT-80) dy = -1.0
        if (hit > 0) {
            hit--
            dx = 0.0
            dy = 0.0
        }
        thrust = -dy
        val acceleration = 3.0*STEP
        vx += (dx-vx).coerceIn(-acceleration,acceleration)
        vy += (dy-vy).coerceIn(-acceleration,acceleration)
        // Keep the elf in view even with a D-pad direction held into the edge.
        x = (x + (vx*900 + sin(elapsed*3)*15)*STEP).coerceIn(42.0,WIDTH-42.0)
        y = (y + (vy*900 + sin(elapsed*4)*15)*STEP).coerceIn(52.0,HEIGHT-66.0)
    }

    // One deterministic sequence for item choices and penalties. Only the next
    // seed belongs in saved state, never a reference to the UI or generator.
    private fun random(): Double {
        val rng = Random(seed)
        seed = rng.nextLong()
        return rng.nextDouble()
    }

    private fun choose(kind: JetpackKind, value: Double): Int {
        var rest = value
        for ((i,weight) in kind.weights.withIndex()) {
            rest -= weight
            if (rest < 0) return i
        }
        return kind.weights.lastIndex
    }

    private fun spawn() {
        val stage = level-1
        if (elapsed >= nextItem) {
            var value = random()*prizes.sumOf { it.weights.sum() }
            for (kind in prizes) {
                if (value < kind.weights.sum()) {
                    add(kind,choose(kind,value))
                    break
                }
                value -= kind.weights.sum()
            }
            nextItem = elapsed + (1 + 2*random())*.95.pow(stage)
        }
        if (stage >= 2 && elapsed >= nextDanger) {
            add(JetpackKind.DANGER)
            nextDanger = elapsed + 10/stage.toDouble().pow(1.2) + 3*random()
        }
        if (elapsed >= nextClock) {
            add(JetpackKind.CLOCK)
            nextClock = elapsed + (9 + 2*random())*.95.pow(stage)
        }
        if (elapsed >= nextCloud) {
            add(JetpackKind.CLOUD)
            nextCloud = elapsed + .45 + 2.5*random()
        }
    }

    private fun add(kind: JetpackKind, variant: Int = choose(kind,random()*kind.weights.sum())) {
        val cloud = kind == JetpackKind.CLOUD
        val speed = kind.speed(variant) * if (cloud) 1.0 else 1.15.pow(level-1)
        val start = if (cloud) random()*WIDTH else SIDE + random()*SPAWN_WIDTH
        val item = JetpackItem(kind,variant,start,-150.0,speed)
        if (item.horizontal != 0) {
            item.x = if (item.horizontal == 1) SIDE-150.0 else SIDE+SPAWN_WIDTH+150.0
            item.y = random()*120
        }
        items.add(item)
    }

    private fun collect(item: JetpackItem) {
        item.caughtAt = item.age
        when (item.kind) {
            JetpackKind.CLOCK -> {
                val extra = if (item.variant == 0) 5 else 10
                timeTicks += extra*HZ
                item.message = if (extra == 5) "+ 00:05" else "+ 00:10"
                play(JetpackCue.CLOCK)
            }
            JetpackKind.DANGER -> {
                val loss = (score*random()*.2).toInt()
                score -= loss
                item.message = (-loss).toString()
                timeTicks -= (seconds*random()*.2).toInt()*HZ
                if (hit == 0) hit = HZ
                play(JetpackCue.HIT)
            }
            JetpackKind.CLOUD -> Unit
            else -> {
                val amount = (if (item.kind.speed(item.variant) == 75.0) 50 else 75)*level
                score += amount
                item.message = amount.toString()
                play(if (item.kind == JetpackKind.PRESENT) JetpackCue.PRESENT else JetpackCue.PICKUP)
            }
        }
    }

    fun save(): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeUTF(phase.name)
            out.writeBoolean(muted)
            out.writeInt(focus)
            out.writeInt(score)
            out.writeInt(tick)
            out.writeInt(timeTicks)
            out.writeLong(seed)
            out.writeInt(hit)
            out.writeBoolean(outside)
            for (v in doubleArrayOf(bank,x,y,vx,vy,thrust,nextItem,nextCloud,nextClock,nextDanger)) out.writeDouble(v)
            out.writeInt(items.size)
            for (item in items) {
                out.writeUTF(item.kind.name)
                out.writeInt(item.variant)
                out.writeDouble(item.x)
                out.writeDouble(item.y)
                out.writeDouble(item.speed)
                out.writeDouble(item.age)
                out.writeDouble(item.caughtAt)
                out.writeUTF(item.message)
            }
        }
        return bytes.toByteArray()
    }

    fun restore(bytes: ByteArray) {
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            phase = JetpackPhase.valueOf(input.readUTF())
            muted = input.readBoolean()
            focus = input.readInt()
            score = input.readInt()
            tick = input.readInt()
            timeTicks = input.readInt()
            seed = input.readLong()
            hit = input.readInt()
            outside = input.readBoolean()
            bank = input.readDouble()
            x = input.readDouble()
            y = input.readDouble()
            vx = input.readDouble()
            vy = input.readDouble()
            thrust = input.readDouble()
            nextItem = input.readDouble()
            nextCloud = input.readDouble()
            nextClock = input.readDouble()
            nextDanger = input.readDouble()
            items.clear()
            repeat(input.readInt()) {
                val kind = JetpackKind.valueOf(input.readUTF())
                val item = JetpackItem(kind,input.readInt(),input.readDouble(),input.readDouble(),input.readDouble())
                item.age = input.readDouble()
                item.caughtAt = input.readDouble()
                item.message = input.readUTF()
                items.add(item)
            }
            pause()
        }
    }
}
