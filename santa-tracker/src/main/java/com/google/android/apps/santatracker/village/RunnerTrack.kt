/* Google Santa Tracker Runner, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.DataInputStream
import java.io.DataOutputStream

/** Measured in Web pixels. Collision rectangles intentionally differ from the artwork. */
internal enum class RunnerSprite(
    val image: String, val width: Int, val height: Int, val lift: Int = 0, val points: Int = 0
) {
    HOUSE1("hit-house-01",400,165), HOUSE2("hit-house-02",400,150),
    HOUSE3("hit-house-03",400,165), HOUSE4("hit-house-04",400,180),
    HOUSE5("hit-house-05",400,160), HOUSE6("hit-house-06",400,150),
    HOUSE7("hit-house-07",400,160), HOUSE8("hit-house-08",400,165),
    HOUSE9("hit-house-09",400,160), HOUSE10("hit-house-10",400,165),
    TREE1("hit-tree-short-1",140,140), TREE2("hit-tree-short-2",140,160),
    TALL1("hit-tree-tall-1",230,350,100), TALL2("hit-tree-tall-2",186,350,100),
    TRASH("trashcan",90,128), ANTENNA("hit-roof-antenna",88,112),
    CHIMNEY1("hit-roof-chimney-1",72,112), CHIMNEY2("hit-roof-chimney-2",56,112),
    WATER("hit-roof-water",65,112),
    LOW1("plat-short-1",392,270), LOW2("plat-short-2",392,270),
    LOW3("plat-short-3",392,270), LOW4("plat-short-4",392,270),
    LOW5("plat-short-5",392,270),
    HIGH1("plat-tall-1",392,538), HIGH2("plat-tall-2",392,538),
    HIGH3("plat-tall-3",392,538), HIGH4("plat-tall-4",392,538),
    PRESENT1("present1",30,34,points=100), PRESENT2("present2",22,25,points=100),
    CARROT("treat-carrot",64,56,points=300), CANDY("treat-candy",56,34,points=300),
    CLOCK("orb-time-front",60,60), MAGNET("orb-magnet-front",60,60);

    val platform get() = this >= LOW1 && this <= HIGH4
    val tree get() = this >= TREE1 && this <= TALL2
    val boost get() = this == CLOCK || this == MAGNET
}

/** World x, signed y relative to the belt. Items use their upper edge, scenery its base. */
internal class RunnerPiece(val sprite: RunnerSprite, var x: Double, var y: Double, var hit: Int = -1)

/** Adapted from runner/js/game.js and _shared/js/random.js. Only the visible run is retained. */
internal class RunnerTrack(seed: Int) {
    val pieces = ArrayList<RunnerPiece>()
    private var last = 1000.0
    private var obstacleEnd = 0.0
    private var boostEnd = 0.0
    private var randomState = 0

    init {
        var hash = (0x811c9dc5.toInt() xor seed) * 0x01000193
        hash = (hash xor (hash ushr 16)) * 0x85ebca6b.toInt()
        hash = (hash xor (hash ushr 13)) * 0xc2b2ae35.toInt()
        randomState = hash xor (hash ushr 16)
    }

    private fun random(): Double {
        randomState += 0x6d2b79f5
        val a = randomState
        var t = (a xor (a ushr 15)) * (1 or a)
        t = (t + (t xor (t ushr 7)) * (61 or t)) xor t
        return (t xor (t ushr 14)).toUInt().toDouble() / 4294967296.0
    }

    private fun pick(n: Int) = (random()*n).toInt()
    private fun variant(first: RunnerSprite, index: Int) = RunnerSprite.entries[first.ordinal + index]

    fun scroll(distance: Double, finish: Double) {
        for (i in pieces.lastIndex downTo 0) {
            val p = pieces[i]
            if (p.x + p.sprite.width < distance) pieces.removeAt(i)
        }
        val pos = last + 1000
        if (pos >= finish - 1500 || last >= distance + 2880) return
        val choice = random()
        last = when {
            choice < .20 -> obstacle(pos, 0)
            choice < .50 -> presents(pos)
            choice < .75 -> platforms(pos)
            choice < .90 -> boost(pos)
            else -> last + pick(1000)
        }
    }

    private fun obstacle(pos: Double, level: Int): Double {
        if (pos - obstacleEnd < 1000) return last
        val type = if (level != 0) variant(RunnerSprite.ANTENNA, pick(4)) else {
            // The original weights the four trees twice and has ten houses.
            val i = pick(19)
            variant(RunnerSprite.HOUSE1, if (i < 14) i else i - 4)
        }
        pieces.add(RunnerPiece(type, pos, -270.0 * level))
        if (random() < .5) {
            val height = when {
                level > 0 -> 270 * level + 210
                type.lift > 0 -> 50
                else -> 345
            }
            row(pos, type.width, height)
        }
        obstacleEnd = pos + type.width
        return obstacleEnd
    }

    private fun platforms(pos: Double): Double {
        val low = 1 + pick(3)
        val high = pick(3)
        val woodland = random() < .25
        var x = pos
        repeat(low + high) { i ->
            if (i == low) x -= 150
            val type = if (i < low) variant(RunnerSprite.LOW1, if (woodland) 4 else pick(4))
                else variant(RunnerSprite.HIGH1, if (woodland) 3 else pick(3))
            val roof = if (i < low) 1 else 2
            pieces.add(RunnerPiece(type, x, 0.0))
            val top = random()
            if (top < .25) row(x, type.width, 270 * roof + 75)
            else if (top < .5 && !woodland) obstacle(x + type.width * .66, roof)
            if (random() < .25 && i != low) row(x, type.width, 75)
            x += type.width + 7
        }
        return if (high == 0) x - 150 else x
    }

    private fun gift(x: Double, height: Int): RunnerPiece {
        val type = variant(if (random() < .03) RunnerSprite.CARROT else RunnerSprite.PRESENT1, pick(2))
        return RunnerPiece(type, x, -height - type.height * .5)
    }

    private fun row(x: Double, width: Int, height: Int) {
        val begin = pieces.size
        var used = 0
        while (used < width) {
            val p = gift(x + used, height)
            if (used + p.sprite.width > width) break
            pieces.add(p)
            used += p.sprite.width + 75
        }
        val margin = (width - used + 75) * .5
        for (i in begin until pieces.size) pieces[i].x += margin
    }

    private fun presents(pos: Double): Double {
        val height = pick(500) + 75
        val cols = pick(3) + 3
        val rows = pick(4) + 1
        repeat(cols) { col ->
            repeat(rows) { r ->
                pieces.add(gift(pos + col * 150 + (r % 2) * 75, height + r * 75))
            }
        }
        return pos + 150 * cols
    }

    private fun boost(pos: Double): Double {
        if (pos - boostEnd < 2000) return last
        val y = -pick(500) - 105.0
        pieces.add(RunnerPiece(if (random() < .5) RunnerSprite.CLOCK else RunnerSprite.MAGNET, pos, y))
        boostEnd = pos + 60
        return boostEnd
    }

    fun write(out: DataOutputStream) {
        out.writeInt(randomState)
        out.writeDouble(last)
        out.writeDouble(obstacleEnd)
        out.writeDouble(boostEnd)
        out.writeInt(pieces.size)
        pieces.forEach {
            out.writeInt(it.sprite.ordinal)
            out.writeDouble(it.x)
            out.writeDouble(it.y)
            out.writeInt(it.hit)
        }
    }

    fun read(input: DataInputStream) {
        randomState = input.readInt()
        last = input.readDouble()
        obstacleEnd = input.readDouble()
        boostEnd = input.readDouble()
        pieces.clear()
        repeat(input.readInt()) {
            pieces.add(RunnerPiece(RunnerSprite.entries[input.readInt()], input.readDouble(),
                input.readDouble(), input.readInt()))
        }
    }
}
