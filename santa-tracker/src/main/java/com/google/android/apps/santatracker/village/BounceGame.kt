/* Google Santa Tracker Present Bounce, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC. Native Android TV adaptation under Apache-2.0.
 * See assets/legal for original sources, licenses and modifications. */
package com.google.android.apps.santatracker.village

import java.io.*
import kotlin.math.*

internal enum class BounceKey { LEFT, RIGHT, UP, DOWN, OK, BACK, MENU }
internal enum class BounceMode { SELECT, MOVE, ROTATE, ACTIONS, PAUSE, NEXT, FINISHED }
internal enum class BounceCue { GRAB, PLACE, ERROR, REVERSE, DROP, SPRING, WALL, BOUNCE, FALL, GOAL, LEVEL }

/** Controls use a stable, reachable order even when two parts share the same coordinates on one axis. */
internal class BounceGame(private val levels: List<BounceLevel>, var muted: Boolean) {
    var sound: ((BounceCue) -> Unit)? = null
    var number = 1
        private set
    val level get() = levels[number-1]
    var world = BounceWorld(level)
        private set
    private val placed = mutableListOf<Part>()
    val parts: List<Part> get() = placed
    var mode = BounceMode.SELECT
        private set
    private var resumeMode = mode
    var focus = 0
        private set
    var choice = 0
        private set
    var exit = false
        private set
    var score = 0
        private set
    var ticks = 0
        private set
    var transition = 0
        private set
    var draft: Part? = null
        private set
    var valid = false
        private set
    var error = 0
        private set
    var springTime = 0
        private set
    var bouncing: Part? = null
        private set
    var color = 0
        private set
    var dropTime = 0
        private set
    var missed = false
        private set

    val springs get() = level.springs - placed.count { it.tool == Tool.SPRING }
    val belts get() = level.belts - placed.count { it.tool == Tool.BELT }
    val springSlot get() = if (springs > 0) 0 else -1
    val beltSlot get() = if (belts > 0) springSlot + 1 else -1
    val firstPart get() = max(springSlot,beltSlot) + 1
    val dropSlot get() = firstPart + placed.size
    val selection get() = placed.getOrNull(focus - firstPart)
    val tool get() = when (focus) {
        springSlot -> Tool.SPRING
        beltSlot -> Tool.BELT
        else -> null
    }
    val running get() = mode != BounceMode.PAUSE && mode != BounceMode.FINISHED && mode != BounceMode.ACTIONS
    val choices get() = when (mode) {
        BounceMode.PAUSE -> listOf("Weiterspielen","Level neu starten","Spiel neu starten",
            if (muted) "Ton einschalten" else "Ton ausschalten","Zurück zur Werkstatt")
        BounceMode.ACTIONS -> if (selection?.tool == Tool.BELT)
            listOf("Verschieben","Drehen","Richtung wechseln") else listOf("Verschieben","Drehen")
        BounceMode.FINISHED -> listOf("Noch einmal","Zurück zur Werkstatt")
        else -> emptyList()
    }

    private fun play(cue: BounceCue) { if (!muted) sound?.invoke(cue) }

    fun pause() {
        if (mode == BounceMode.PAUSE || mode == BounceMode.FINISHED) return
        if (mode == BounceMode.NEXT) advance()
        resumeMode = mode
        mode = BounceMode.PAUSE
        choice = 0
    }

    private fun start(n: Int) {
        number = n
        world = BounceWorld(level)
        placed.clear()
        focus = 0
        choice = 0
        mode = BounceMode.SELECT
        resumeMode = mode
        ticks = 0
        transition = 0
        draft = null
        error = 0
        missed = false
        bouncing = null
        springTime = 0
        dropTime = 0
    }

    private fun edit(newPart: Part, rotate: Boolean = false) {
        world.clearGift()
        selection?.let(world::remove)
        missed = false
        mode = if (rotate) BounceMode.ROTATE else BounceMode.MOVE
        adjust(newPart)
        play(BounceCue.GRAB)
    }
    private fun adjust(part: Part) {
        val candidate = part.bounded()
        draft = candidate
        valid = world.fits(candidate)
        error = 0
    }
    private fun confirm() {
        val part = draft ?: return
        if (!valid) {
            error = 25
            play(BounceCue.ERROR)
            return
        }
        val index = if (selection == null) placed.size else focus - firstPart
        if (index == placed.size) placed.add(part) else placed[index] = part
        world.put(part)
        focus = firstPart + index
        draft = null
        mode = BounceMode.SELECT
        play(BounceCue.PLACE)
    }

    private fun select() {
        val next = tool
        when {
            focus == dropSlot -> {
                world.drop()
                color = (0..3).random()
                dropTime = 12
                missed = false
                play(BounceCue.DROP)
            }
            next != null -> {
                val x = level.x.roundToInt()
                val part = Part(next,x,450)
                // Start near the pipe, preferring clear space without solving the puzzle.
                val start = listOf(0,-100,100,-200,200,-300,300).map { part.copy(y=450+it) }
                    .firstOrNull { world.fits(it) }
                edit(start ?: part)
            }
            else -> {
                choice = 0
                mode = BounceMode.ACTIONS
            }
        }
    }

    private fun menuKey(key: BounceKey) {
        when (key) {
            BounceKey.UP, BounceKey.LEFT -> choice = max(0,choice-1)
            BounceKey.DOWN, BounceKey.RIGHT -> choice = min(choices.lastIndex,choice+1)
            BounceKey.BACK, BounceKey.MENU -> when (mode) {
                BounceMode.PAUSE -> { mode = resumeMode; choice = 0 }
                BounceMode.FINISHED -> exit = true
                else -> mode = BounceMode.SELECT
            }
            BounceKey.OK -> when (mode) {
                BounceMode.PAUSE -> when (choice) {
                    0 -> { mode = resumeMode; choice = 0 }
                    1 -> start(number)
                    2 -> { score = 0; start(1) }
                    3 -> muted = !muted
                    4 -> exit = true
                }
                BounceMode.FINISHED -> if (choice == 0) { score = 0; start(1) } else exit = true
                BounceMode.ACTIONS -> {
                    val part = requireNotNull(selection)
                    if (choice < 2) edit(part,choice == 1) else {
                        world.clearGift()
                        world.remove(part)
                        val flipped = part.copy(direction = -part.direction)
                        placed[focus-firstPart] = flipped
                        world.put(flipped)
                        missed = false
                        mode = BounceMode.SELECT
                        play(BounceCue.REVERSE)
                    }
                }
                else -> Unit
            }
        }
    }

    fun key(key: BounceKey, repeat: Int = 0) {
        if (exit) return
        if (repeat > 0 && (draft == null || mode == BounceMode.PAUSE ||
                key == BounceKey.OK || key == BounceKey.MENU || key == BounceKey.BACK)) return
        if (mode == BounceMode.PAUSE || mode == BounceMode.ACTIONS || mode == BounceMode.FINISHED) {
            menuKey(key)
            return
        }
        if (mode == BounceMode.NEXT) {
            if (key == BounceKey.OK) advance()
            else if (key == BounceKey.BACK || key == BounceKey.MENU) { advance(); pause() }
            return
        }
        if (key == BounceKey.MENU) { pause(); return }
        val piece = draft
        if (piece == null) {
            when (key) {
                BounceKey.LEFT -> focus = (focus+dropSlot) % (dropSlot+1)
                BounceKey.RIGHT -> focus = (focus+1) % (dropSlot+1)
                BounceKey.UP -> focus = if (focus == dropSlot) 0 else dropSlot
                BounceKey.DOWN -> focus = (focus+1) % (dropSlot+1)
                BounceKey.OK -> select()
                BounceKey.BACK -> pause()
                BounceKey.MENU -> Unit
            }
        } else if (key == BounceKey.BACK) {
            selection?.let(world::put)
            mode = BounceMode.SELECT
            draft = null
            error = 0
        } else if (key == BounceKey.OK) {
            confirm()
        } else {
            val sign = if (key == BounceKey.LEFT || key == BounceKey.UP) -1 else 1
            if (mode == BounceMode.ROTATE) {
                val turn = sign * if (repeat == 0) 1 else if (repeat < 8) 3 else 6
                adjust(piece.copy(degrees = (piece.degrees+turn+540)%360-180))
            } else {
                val distance = sign * if (repeat == 0) 5 else if (repeat < 8) 15 else 30
                adjust(if (key == BounceKey.LEFT || key == BounceKey.RIGHT)
                    piece.copy(x = piece.x+distance) else piece.copy(y = piece.y+distance))
            }
        }
    }

    private fun advance() {
        start(number+1)
        play(BounceCue.LEVEL)
    }
    fun tick() {
        if (!running) return
        if (mode == BounceMode.NEXT) {
            if (--transition == 0) advance()
            return
        }
        ticks++
        if (error > 0) error--
        if (springTime > 0) springTime--
        if (dropTime > 0) dropTime--
        when (world.step()) {
            Hit.WALL -> play(BounceCue.WALL)
            Hit.SPRING -> {
                bouncing = world.spring
                springTime = 12
                play(BounceCue.SPRING)
            }
            Hit.BELT -> play(BounceCue.BOUNCE)
            Hit.MISS -> { missed = true; play(BounceCue.FALL) }
            Hit.GOAL -> {
                // In the Web code numObjectsAvailable counts the original inventory.
                score += (90000.0/ticks + 50*(level.springs+level.belts)).roundToInt()
                play(BounceCue.GOAL)
                mode = if (number == levels.size) BounceMode.FINISHED else BounceMode.NEXT
                transition = 105
                choice = 0
            }
            null -> Unit
        }
    }

    /** Android instance state. Recreate a throw by replaying the same fixed steps. */
    fun save(): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            fun part(p: Part) {
                out.writeUTF(p.tool.name)
                out.writeInt(p.x)
                out.writeInt(p.y)
                out.writeInt(p.degrees)
                out.writeInt(p.direction)
            }
            out.writeInt(number)
            out.writeInt(score)
            out.writeInt(ticks)
            out.writeBoolean(muted)
            out.writeInt(placed.size)
            placed.forEach(::part)
            out.writeInt(focus)
            out.writeBoolean(draft != null)
            draft?.let(::part)
            out.writeUTF(mode.name)
            out.writeUTF(resumeMode.name)
            out.writeInt(choice)
            out.writeInt(transition)
            out.writeInt(color)
            out.writeInt(if (world.falling) world.age else -1)
        }
        return bytes.toByteArray()
    }
    fun restore(bytes: ByteArray) {
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            fun part() = Part(Tool.valueOf(input.readUTF()),input.readInt(),input.readInt(),
                input.readInt(),input.readInt())
            start(input.readInt())
            score = input.readInt()
            ticks = input.readInt()
            muted = input.readBoolean()
            repeat(input.readInt()) {
                val item = part()
                placed.add(item)
                world.put(item)
            }
            focus = input.readInt()
            if (input.readBoolean()) {
                selection?.let(world::remove)
                adjust(part())
            }
            mode = BounceMode.valueOf(input.readUTF())
            resumeMode = BounceMode.valueOf(input.readUTF())
            choice = input.readInt()
            transition = input.readInt()
            color = input.readInt()
            val age = input.readInt()
            if (age >= 0) {
                world.drop()
                repeat(age.coerceAtMost(600)) { world.step() }
            }
        }
    }
}
