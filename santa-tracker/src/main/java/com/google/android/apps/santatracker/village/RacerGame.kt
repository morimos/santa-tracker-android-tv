/* Google Santa Tracker Racer, Copyright 2015 Google Inc. All rights reserved.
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

internal enum class RacerPhase { INTRO, RACE, PAUSE, RESULT, EXIT }
internal enum class RacerKey { LEFT, RIGHT, UP, DOWN, OK, BACK, MENU }
internal enum class RacerCue { PICKUP, CRASH, LEVEL, BRAKE }
internal class RacerPoints(val x: Double, val y: Double, val amount: Int, var ticks: Int = 30)

/** Adapted from racer/js/game.js, reindeer.js and santa.js. Distances are in Web pixels. */
internal class RacerGame(
    var muted: Boolean,
    private var seed: Long = Random.nextLong(),
    private val play: (RacerCue) -> Unit = {}
) {
    companion object {
        const val LEVELS = 10
        const val TICKS = 60
        const val MAX_SPEED = 15.0
        private const val MAX_TURN = .35
    }

    var phase = RacerPhase.INTRO
        private set
    var focus = 0
        private set
    var track = RacerTrack(seed)
        private set
    var deer = RacerBody(0.0,300.0)
        private set
    var sled = RacerBody(25.0,400.0)
        private set
    var speed = 0.0
        private set
    var targetSpeed = 0.0
        private set
    var cruise = false
        private set
    var score = 0
        private set
    var level = 0
        private set
    var won = false
        private set
    var line = -1000
        private set
    var crossed = false
        private set
    var lineCenter = 288
        private set
    val points = mutableListOf<RacerPoints>()
    val cameraY get() = 400.0-deer.y
    val active get() = phase == RacerPhase.RACE
    val seconds get() = (remaining+TICKS-1)/TICKS
    val progress get() = if (level == 0) 0.0 else
        (1.0-(sled.y-nextLine)/(5000+1000*level)).coerceIn(0.0,1.0)
    val tick get() = frames
    private var frames = 0
    private var remaining = 30*TICKS
    private var bank = 0.0
    private var targetAngle = 0.0
    private var vx = 0.0
    private var vy = 0.0
    private var nextLine = line
    private var left = false
    private var right = false
    private var nudge = 0

    private fun start() {
        // The Web start straight is shorter when restarting an existing run.
        line = if (phase == RacerPhase.INTRO) -1000 else -500
        nextLine = line
        lineCenter = 288
        crossed = false
        track = RacerTrack(seed)
        seed = Random(seed).nextLong()
        deer = RacerBody(0.0,300.0)
        sled = RacerBody(25.0,400.0)
        speed = 0.0
        targetSpeed = 0.0
        targetAngle = 0.0
        vx = 0.0
        vy = 0.0
        cruise = false
        clearSteering()
        score = 0
        level = 0
        remaining = 30*TICKS
        bank = 0.0
        frames = 0
        won = false
        focus = 0
        points.clear()
        phase = RacerPhase.RACE
    }

    private fun clearSteering() {
        left = false
        right = false
        nudge = 0
    }

    fun pause() {
        if (!active) return
        phase = RacerPhase.PAUSE
        focus = 0
        clearSteering()
    }

    fun key(key: RacerKey,down: Boolean = true) {
        if (!down) {
            if (key == RacerKey.LEFT) left = false
            if (key == RacerKey.RIGHT) right = false
            return
        }
        val ok = key == RacerKey.OK
        val back = key == RacerKey.BACK || key == RacerKey.MENU
        when (phase) {
            RacerPhase.INTRO -> if (ok) start() else if (back) phase = RacerPhase.EXIT
            RacerPhase.RACE -> when (key) {
                RacerKey.UP -> cruise = true
                RacerKey.DOWN -> {
                    if (cruise) play(RacerCue.BRAKE)
                    cruise = false
                }
                // A tap can begin and end in the gap between two TV frames.
                RacerKey.LEFT -> { left = true; nudge = -2 }
                RacerKey.RIGHT -> { right = true; nudge = 2 }
                else -> pause()
            }
            RacerPhase.PAUSE, RacerPhase.RESULT -> {
                val paused = phase == RacerPhase.PAUSE
                val count = if (paused) 4 else 2
                when {
                    back -> phase = if (paused) RacerPhase.RACE else RacerPhase.EXIT
                    !ok -> {
                        val delta = if (key == RacerKey.LEFT || key == RacerKey.UP) -1 else 1
                        focus = (focus+count+delta)%count
                    }
                    focus == count-1 -> phase = RacerPhase.EXIT
                    !paused || focus == 1 -> start()
                    focus == 0 -> phase = RacerPhase.RACE
                    else -> muted = !muted
                }
            }
            RacerPhase.EXIT -> Unit
        }
    }

    // Web integration advances by one step per animation frame. Keep the 60 Hz
    // dynamics on a 30/50/60 Hz TV and drive the deadline from the same clock.
    fun advance(delta: Double) {
        if (!active) return
        bank += delta*TICKS
        while (active && bank >= 1.0-1e-8) {
            bank -= 1.0
            step()
        }
    }

    private fun step() {
        frames++
        for (i in points.lastIndex downTo 0) if (--points[i].ticks <= 0) points.removeAt(i)
        val direction = when {
            left && right -> 0
            left || nudge < 0 -> -1
            right || nudge > 0 -> 1
            else -> 0
        }
        nudge -= nudge.sign
        val turn = if (direction == 0) -targetAngle else direction.toDouble()
        targetAngle += turn*.07*(1-.3*targetSpeed/MAX_SPEED)
        // The accelerator latches so the player can steer on a four-way remote.
        targetSpeed += if (cruise) .1 else -.1
        val hit = deer.wallAngle != null
        val gift = track.collide(deer)
        deer.wallAngle?.let {
            if (!hit) speed = MAX_SPEED/3
            targetAngle = it
            targetSpeed *= .97
        }
        if (gift) award(deer) else {
            val wasAtEdge = sled.wallAngle != null
            if (track.collide(sled)) award(sled)
            if (!wasAtEdge && sled.wallAngle != null) play(RacerCue.CRASH)
        }

        checkLine()
        if (!active) return
        track.scroll(cameraY)
        moveDeer()
        moveSled()
        if (level > 0 && --remaining <= 0) end(false)
    }

    private fun moveDeer() {
        targetSpeed = targetSpeed.coerceIn(0.0,MAX_SPEED)
        targetAngle = targetAngle.coerceIn(-MAX_TURN,MAX_TURN)
        val multiplier = if (speed > targetSpeed || speed < MAX_SPEED/3) .2 else .01
        speed += (targetSpeed-speed)*multiplier
        deer.angle += (targetAngle-deer.angle)*.2
        deer.x += sin(deer.angle)*speed
        deer.y -= cos(deer.angle)*speed
        if (deer.x !in 20.0..556.0) {
            deer.x = deer.x.coerceIn(20.0,556.0)
            targetAngle = 0.0
        }
    }

    private fun moveSled() {
        val dx = deer.x-sled.x
        val dy = deer.y-sled.y
        val force = max(0.0,hypot(dx,dy)-100.0)*.02
        val angle = atan2(dy,dx)
        vx += cos(angle)*force
        vy += sin(angle)*force
        sled.x += vx
        sled.y += vy
        vx *= .93
        vy *= .93
        sled.angle = angle+PI*.5
    }

    private fun award(body: RacerBody) {
        val amount = 100+10*(level-1)
        score += amount
        points.add(RacerPoints(body.x,body.y,amount))
        play(RacerCue.PICKUP)
    }

    private fun checkLine() {
        // Only the trailing sleigh can trigger a checkpoint. Preserve the last
        // line until it has scrolled off the bottom of the frame.
        if (!crossed && sled.y <= line) {
            score += 500+50*level
            if (level == LEVELS) {
                end(true)
                return
            }
            level++
            if (level >= 2) remaining += max(10,35-5*level)*TICKS
            crossed = true
            nextLine = line-(5000+1000*level)
            play(RacerCue.LEVEL)
        }
        if (crossed && line+cameraY > RacerTrack.HEIGHT) {
            line = nextLine
            crossed = false
            lineCenter = 0
        }
        if (lineCenter == 0 && line+cameraY >= -314) {
            val row = track.rows.last()
            lineCenter = (row.left+row.right)/2
        }
    }

    private fun end(success: Boolean) {
        won = success
        focus = 0
        clearSteering()
        phase = RacerPhase.RESULT
    }

    fun save(): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeUTF(phase.name)
            out.writeLong(seed)
            for (value in intArrayOf(focus,score,level,line,lineCenter,nextLine,frames,remaining)) out.writeInt(value)
            out.writeBoolean(muted)
            out.writeBoolean(cruise)
            out.writeBoolean(won)
            out.writeBoolean(crossed)
            for (v in doubleArrayOf(bank,speed,targetSpeed,targetAngle,vx,vy)) out.writeDouble(v)
            for (body in listOf(deer,sled)) {
                out.writeDouble(body.x)
                out.writeDouble(body.y)
                out.writeDouble(body.angle)
                out.writeDouble(body.wallAngle ?: Double.NaN)
            }
            out.writeInt(points.size)
            for (p in points) {
                out.writeDouble(p.x)
                out.writeDouble(p.y)
                out.writeInt(p.amount)
                out.writeInt(p.ticks)
            }
            track.write(out)
        }
        return bytes.toByteArray()
    }

    fun restore(bytes: ByteArray) {
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            phase = RacerPhase.valueOf(input.readUTF())
            seed = input.readLong()
            focus = input.readInt()
            score = input.readInt()
            level = input.readInt()
            line = input.readInt()
            lineCenter = input.readInt()
            nextLine = input.readInt()
            frames = input.readInt()
            remaining = input.readInt()
            muted = input.readBoolean()
            cruise = input.readBoolean()
            won = input.readBoolean()
            crossed = input.readBoolean()
            bank = input.readDouble()
            speed = input.readDouble()
            targetSpeed = input.readDouble()
            targetAngle = input.readDouble()
            vx = input.readDouble()
            vy = input.readDouble()
            for (body in listOf(deer,sled)) {
                body.x = input.readDouble()
                body.y = input.readDouble()
                body.angle = input.readDouble()
                body.wallAngle = input.readDouble().takeUnless { it.isNaN() }
            }
            points.clear()
            repeat(input.readInt()) {
                points.add(RacerPoints(input.readDouble(),input.readDouble(),input.readInt(),input.readInt()))
            }
            track.read(input)
            clearSteering()
            pause()
        }
    }
}
