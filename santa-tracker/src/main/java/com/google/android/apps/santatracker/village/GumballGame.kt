/* Google Santa Tracker Gumball, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2019, 2020 Google LLC. Native Android TV adaptation under Apache-2.0.
 * See assets/legal for original sources, licenses and modifications. */
package com.google.android.apps.santatracker.village

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.ArrayDeque
import kotlin.math.*
import kotlin.random.Random
import org.jbox2d.common.Vec2

internal enum class GumMode { PLAY, PAUSED, OVER }
internal enum class GumKey { LEFT, RIGHT, UP, DOWN, OK, BACK, MENU, PLAY, PAUSE }
internal enum class GumCue { DROP, TURN, BOUNCE, GOAL, FALL, CLOSE, LEVEL, OPEN }

/** All timers, including the dispenser and level animation, share the physics clock. */
internal class GumballGame(
    val levels: List<GumLevel>, var muted: Boolean = true,
    private val random: Random = Random.Default
) {
    var mode = GumMode.PLAY
        private set
    var exit = false
        private set
    var choice = 0
        private set
    var level = 1
        private set
    val current get() = levels[level-1]
    var world = GumballWorld(current)
        private set
    var score = 0
        private set
    var remaining = 60 * GUM_HZ
        private set
    val seconds get() = (remaining + GUM_HZ - 1) / GUM_HZ
    val collected get() = world.balls.count { it.collected }
    val complete get() = level == levels.size && collected == world.balls.size
    var pipe = 0f
        private set
    private val queue = ArrayDeque<GumBall>()
    private var delay = GUM_HZ
    private var lever = 0
    val hand get() = ((36 - lever) / 36f).coerceIn(0f,1f)
    var transition = 0
        private set
    val transitionLevel get() = if (transition in 1..29) level+1 else level
    var sound: ((GumCue) -> Unit)? = null
    private var turning = false
    private var left = false
    private var right = false
    private var tap = 0
    private var tapTicks = 0
    var showHelp = true
        private set
    val direction get() = when {
        left && right -> 0
        left -> -1
        right -> 1
        tapTicks > 0 -> tap
        else -> 0
    }

    private fun play(cue: GumCue) {
        if (!muted) sound?.invoke(cue)
    }

    private fun release() {
        left = false
        right = false
        tapTicks = 0
        turning = false
    }

    fun pause() {
        if (mode != GumMode.PLAY) return
        release()
        mode = GumMode.PAUSED
        choice = 0
    }

    fun key(key: GumKey, down: Boolean = true) {
        if (!down) {
            if (key == GumKey.LEFT) left = false
            if (key == GumKey.RIGHT) right = false
            return
        }
        if (mode == GumMode.PLAY) {
            when (key) {
                GumKey.LEFT, GumKey.RIGHT -> {
                    if (key == GumKey.LEFT) left = true else right = true
                    // A remote can deliver both edges of a tap inside one display frame.
                    tap = if (key == GumKey.LEFT) -1 else 1
                    tapTicks = 6
                    showHelp = false
                }
                GumKey.BACK, GumKey.OK, GumKey.MENU, GumKey.PAUSE -> pause()
                else -> Unit
            }
            return
        }
        val over = mode == GumMode.OVER
        when (key) {
            GumKey.UP, GumKey.LEFT -> choice = max(0,choice-1)
            GumKey.DOWN, GumKey.RIGHT -> choice = min(if (over) 1 else 3, choice+1)
            GumKey.BACK -> if (over) exit = true else mode = GumMode.PLAY
            GumKey.PLAY, GumKey.MENU -> if (!over) mode = GumMode.PLAY
            GumKey.OK -> when {
                over && choice == 1 || choice == 3 -> exit = true
                over || choice == 1 -> restart()
                choice == 2 -> muted = !muted
                else -> mode = GumMode.PLAY
            }
            GumKey.PAUSE -> Unit
        }
    }

    private fun restart() {
        release()
        choice = 0
        score = 0
        pipe = 0f
        transition = 0
        remaining = 40 * GUM_HZ
        loadLevel(1)
        mode = GumMode.PLAY
        showHelp = true
    }

    private fun loadLevel(number: Int) {
        level = number
        world = GumballWorld(current)
        queue.clear()
        delay = GUM_HZ
        lever = 0
        remaining += 20 * GUM_HZ
        if (number > 1) play(GumCue.LEVEL)
    }

    private fun dispense() {
        if (delay > 0 && --delay == 0) queue.addAll(world.balls)
        // The Web lever starts after 100 ms and animates for another 600 ms.
        if (lever > 0 && --lever > 0) return
        val ball = queue.peekFirst() ?: return
        val distance = ball.spawn - pipe
        val speed = 300f / GUM_HZ
        if (abs(distance) > speed) {
            pipe += speed * sign(distance)
            return
        }
        pipe = ball.spawn.toFloat()
        queue.removeFirst()
        ball.drop(random.nextFloat())
        lever = 42
        play(GumCue.DROP)
    }

    private fun finish() {
        release()
        mode = GumMode.OVER
        choice = 0
    }

    private fun handle(ball: GumBall) {
        if (!ball.body.isActive) return
        val hit = ball.hit
        ball.hit = null
        if (hit == Surface.GOAL) {
            ball.body.isActive = false
            ball.collected = true
            score += 50 * max(1,level-ball.respawns)
            play(GumCue.GOAL)
            if (world.balls.all { it.collected }) {
                if (level == levels.size) finish()
                else {
                    transition = 1
                    play(GumCue.CLOSE)
                }
            }
        } else if (hit == Surface.OUT || ball.floorTicks == 0 || ball.y > 480f || abs(ball.x) > 700f) {
            ball.body.isActive = false
            ball.respawns++
            queue.addLast(ball)
            play(GumCue.FALL)
        } else if (ball.floorTicks > 0) ball.floorTicks--
    }

    fun tick() {
        if (mode != GumMode.PLAY) return
        if (transition > 0) {
            when (++transition) {
                30 -> loadLevel(level+1)
                75 -> play(GumCue.OPEN)
                105 -> transition = 0
            }
        }
        dispense()
        world.step(direction)
        if (tapTicks > 0) tapTicks--
        val rotating = abs(world.velocity) > 22.92f
        if (rotating && !turning) play(GumCue.TURN)
        turning = rotating
        if (world.impact > 0f) play(GumCue.BOUNCE)
        for (ball in world.balls) handle(ball)
        if (--remaining <= 0) finish()
    }

    // Save just the physical state, never a graph of JBox2D objects or a held key.
    fun save(): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeInt(level)
            out.writeInt(score)
            out.writeInt(remaining)
            out.writeInt(transition)
            out.writeBoolean(mode == GumMode.OVER)
            out.writeBoolean(muted)
            out.writeBoolean(showHelp)
            out.writeFloat(pipe)
            out.writeInt(lever)
            out.writeInt(delay)
            out.writeFloat(world.angle)
            out.writeFloat(world.velocity)
            for (ball in world.balls) {
                val body = ball.body
                out.writeBoolean(ball.collected)
                out.writeInt(ball.respawns)
                out.writeInt(ball.floorTicks)
                out.writeBoolean(body.isActive)
                out.writeFloat(body.position.x)
                out.writeFloat(body.position.y)
                out.writeFloat(body.linearVelocity.x)
                out.writeFloat(body.linearVelocity.y)
                out.writeFloat(body.angle)
                out.writeFloat(body.angularVelocity)
            }
            out.writeInt(queue.size)
            for (ball in queue) out.writeInt(world.balls.indexOf(ball))
        }
        return bytes.toByteArray()
    }

    fun restore(bytes: ByteArray) {
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            release()
            level = input.readInt()
            score = input.readInt()
            remaining = input.readInt()
            transition = input.readInt()
            mode = if (input.readBoolean()) GumMode.OVER else GumMode.PAUSED
            muted = input.readBoolean()
            showHelp = input.readBoolean()
            pipe = input.readFloat()
            lever = input.readInt()
            delay = input.readInt()
            world = GumballWorld(current)
            world.restoreTilt(input.readFloat(),input.readFloat())
            for (ball in world.balls) {
                ball.collected = input.readBoolean()
                ball.respawns = input.readInt()
                ball.floorTicks = input.readInt()
                val active = input.readBoolean()
                val pos = Vec2(input.readFloat(),input.readFloat())
                val speed = Vec2(input.readFloat(),input.readFloat())
                ball.body.setTransform(pos,input.readFloat())
                ball.body.linearVelocity = speed
                ball.body.angularVelocity = input.readFloat()
                ball.body.isActive = active
            }
            queue.clear()
            repeat(input.readInt()) { queue.add(world.balls[input.readInt()]) }
        }
    }
}
