/* Google Santa Tracker Runner, Copyright 2015 Google Inc. All rights reserved.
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

internal enum class RunnerPhase { INTRO, RUN, PAUSE, RESULT, EXIT }
internal enum class RunnerKey { LEFT, RIGHT, UP, DOWN, OK, BACK, MENU }
internal enum class RunnerCue { JUMP, DOUBLE, PRESENT, HIT }
internal enum class RunnerPose(val dx: Int, val dy: Int, val width: Int, val height: Int) {
    RUN(95,0,175,170), SLIDE(63,0,200,95), JUMP(70,30,195,115),
    CRASH(110,10,120,165), LAUNCH(70,30,195,115)
}

/** The Web jump accelerates per frame. Use a fixed 60 Hz simulation even on slow TVs. */
internal class RunnerGame(
    var muted: Boolean,
    private var seed: Int = Random.nextInt(1_000_000),
    private val play: (RunnerCue) -> Unit = {}
) {
    companion object {
        const val FPS = 60
        const val START = 120 * FPS
        private val SPEEDS = intArrayOf(350,455,560,665)
    }

    var phase = RunnerPhase.INTRO
        private set
    var focus = 0
        private set
    var track = RunnerTrack(seed)
        private set
    var pose = RunnerPose.RUN
        private set
    var tick = 0
        private set
    var score = 0
        private set
    var distance = 0.0
        private set
    var x = 450.0
        private set
    var y = 0.0
        private set
    var angle = 0.0
        private set
    var crash = 0
        private set
    var magnet = 0
        private set
    private var vx = 0.0
    private var vy = 0.0
    private var acceleration = 0.0
    private var jumps = 0
    private var cutJump = false
    private var limit = START
    private var bank = 0.0

    val active get() = phase == RunnerPhase.RUN
    val seconds get() = (limit - tick + FPS - 1) / FPS
    val stage get() = min(3, tick / (30 * FPS))
    val speed get() = SPEEDS[stage]
    val finish get() = 60900.0 + (limit - START) * SPEEDS.last().toDouble() / FPS
    val changing get() = stage < 3 && tick % (FPS * 30) >= 28 * FPS
    private val left get() = x + pose.dx
    private val bottom get() = y - pose.dy

    private fun start() {
        track = RunnerTrack(seed)
        seed = Random(seed).nextInt(1_000_000)
        phase = RunnerPhase.RUN
        focus = 0
        score = 0
        tick = 0
        limit = START
        bank = 0.0
        distance = 0.0
        x = 450.0
        vx = 0.0
        acceleration = 0.0
        crash = 0
        magnet = 0
        land(0.0)
    }

    fun pause() {
        if (!active) return
        phase = RunnerPhase.PAUSE
        focus = 0
        if (pose == RunnerPose.SLIDE) pose = RunnerPose.RUN
    }

    fun key(key: RunnerKey, down: Boolean = true) {
        if (!down) {
            if (key == RunnerKey.DOWN && pose == RunnerPose.SLIDE) pose = RunnerPose.RUN
            return
        }
        val ok = key == RunnerKey.OK
        val back = key == RunnerKey.BACK || key == RunnerKey.MENU
        when (phase) {
            RunnerPhase.INTRO -> if (ok) start() else if (back) phase = RunnerPhase.EXIT
            RunnerPhase.RUN -> when {
                back -> pause()
                crash > 0 -> return
                (ok || key == RunnerKey.UP) && jumps < 2 -> {
                    pose = RunnerPose.LAUNCH
                    acceleration = 0.0
                    cutJump = false
                    play(if (jumps == 0) RunnerCue.JUMP else RunnerCue.DOUBLE)
                    jumps++
                }
                key == RunnerKey.DOWN -> when {
                    pose == RunnerPose.RUN -> pose = RunnerPose.SLIDE
                    (pose == RunnerPose.LAUNCH || pose == RunnerPose.JUMP) && !cutJump -> {
                        pose = RunnerPose.JUMP
                        vy += 500
                        cutJump = true
                    }
                }
            }
            RunnerPhase.PAUSE, RunnerPhase.RESULT -> {
                val paused = phase == RunnerPhase.PAUSE
                val count = if (paused) 4 else 2
                when {
                    back -> phase = if (paused) RunnerPhase.RUN else RunnerPhase.EXIT
                    !ok -> {
                        val delta = if (key == RunnerKey.UP || key == RunnerKey.LEFT) -1 else 1
                        focus = (focus + delta + count) % count
                    }
                    focus == count - 1 -> phase = RunnerPhase.EXIT
                    !paused || focus == 1 -> start()
                    focus == 2 -> muted = !muted
                    else -> phase = RunnerPhase.RUN
                }
            }
            RunnerPhase.EXIT -> return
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

    private fun step() {
        distance += speed.toDouble() / FPS
        tick++
        if (tick >= limit) {
            phase = RunnerPhase.RESULT
            focus = 0
            bank = 0.0
            return
        }
        if (magnet > 0) magnet--
        if (crash > 0 && --crash == 0) {
            pose = RunnerPose.RUN
            jumps = 0
            cutJump = false
        }
        val oldY = y
        move()
        var supported = false
        // At the finish the sign acts as a springboard. Only the clock ends the run.
        val sign = finish - distance
        if (overlaps(sign, 300) && oldY < -265 && y >= -265 && crash == 0) {
            land(-265.0)
            pose = RunnerPose.JUMP
            vy = -1750.0
            supported = true
        }
        for (p in track.pieces) {
            val type = p.sprite
            if (p.hit >= 0) continue
            if (type.platform) {
                val top = -type.height.toDouble()
                if (!supported && overlaps(p.x - distance, type.width)) {
                    if (oldY < top && y >= top) land(top)
                    supported = y == top
                }
            } else if (crash == 0) {
                val edge = p.y - type.lift
                if (overlaps(p.x - distance, type.width) && bottom - pose.height <= edge &&
                    bottom >= edge - type.height) hit(p)
                if (magnet > 0 && type.points > 0) {
                    val dx = left + pose.width * .5 - (p.x - distance + type.width * .5)
                    val dy = bottom - pose.height * .5 - (p.y + type.height * .5)
                    if (dx * dx + dy * dy < 500 * 500) {
                        p.x += dx * .1
                        p.y += dy * .1
                    }
                }
            }
        }
        if (!supported && y < 0 && vy == 0.0 && crash == 0) {
            pose = RunnerPose.JUMP
            vy = 200.0
        }
        track.scroll(distance, finish)
    }

    private fun move() {
        angle = min(1.0, vy / 1100) * 15
        if (pose == RunnerPose.LAUNCH) {
            acceleration -= 28
            vy += acceleration
            y += vy / FPS
            if (vy <= -1100) pose = RunnerPose.JUMP
        }
        if ((vy != 0.0 || pose == RunnerPose.JUMP) && pose != RunnerPose.LAUNCH) {
            y += vy / FPS
            vy += 2400.0 / FPS
            if (y >= 0) land(0.0)
        }
        x += vx / FPS
        when {
            crash > 0 -> vx = min(0.0, vx + 250.0 / FPS)
            x < 450 -> vx += 100.0 / FPS
            else -> { x = 450.0; vx = 0.0 }
        }
    }

    private fun land(top: Double) {
        y = top
        vy = 0.0
        angle = 0.0
        if (crash == 0) {
            pose = RunnerPose.RUN
            jumps = 0
            cutJump = false
        }
    }

    private fun overlaps(pos: Double, width: Int) = pos + width >= left && pos <= left + pose.width

    private fun hit(p: RunnerPiece) {
        val type = p.sprite
        when {
            type.boost || type.points > 0 -> {
                p.hit = tick
                score += type.points
                if (type == RunnerSprite.CLOCK) limit += 10 * FPS
                if (type == RunnerSprite.MAGNET && magnet == 0) magnet = 20 * FPS
                play(RunnerCue.PRESENT)
            }
            type == RunnerSprite.TRASH -> p.hit = tick
            else -> {
                pose = RunnerPose.CRASH
                crash = 2 * FPS
                vx = -200.0
                vy = -500.0
                play(RunnerCue.HIT)
            }
        }
    }

    fun save(): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeUTF(phase.name)
            out.writeUTF(pose.name)
            out.writeBoolean(muted)
            out.writeBoolean(cutJump)
            for (n in intArrayOf(seed, focus, tick, limit, score, jumps, crash, magnet)) out.writeInt(n)
            for (d in doubleArrayOf(bank, distance, x, y, angle, vx, vy, acceleration)) out.writeDouble(d)
            track.write(out)
        }
        return bytes.toByteArray()
    }

    fun restore(bytes: ByteArray) {
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            phase = RunnerPhase.valueOf(input.readUTF())
            pose = RunnerPose.valueOf(input.readUTF())
            muted = input.readBoolean()
            cutJump = input.readBoolean()
            seed = input.readInt()
            focus = input.readInt()
            tick = input.readInt()
            limit = input.readInt()
            score = input.readInt()
            jumps = input.readInt()
            crash = input.readInt()
            magnet = input.readInt()
            bank = input.readDouble()
            distance = input.readDouble()
            x = input.readDouble()
            y = input.readDouble()
            angle = input.readDouble()
            vx = input.readDouble()
            vy = input.readDouble()
            acceleration = input.readDouble()
            track.read(input)
        }
        pause()
    }
}
