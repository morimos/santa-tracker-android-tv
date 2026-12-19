/* Google Santa Tracker Racer, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.*
import kotlin.random.Random

/** The two bodies have separate collision radii, even when they share a grid cell. */
internal class RacerBody(val radius: Double, var y: Double) {
    var x = 288.0
    var angle = 0.0
    var wallAngle: Double? = null
}

internal class RacerDecoration(
    val column: Int, val gift: Boolean, val variant: Int, val x: Double, val y: Double
)

internal class RacerRow(
    val y: Int, val left: Int, val right: Int,
    val lowerLeft: Int = left, val lowerRight: Int = right
) {
    val decorations = mutableListOf<RacerDecoration>()
}

/**
 * The rolling 9 × 14 grid in racer/js/scenery.js. Rows are ordered from the
 * bottom to the top of the course. The same slopes drive rendering and impact.
 */
internal class RacerTrack(private var seed: Long) {
    companion object {
        const val CELL = 64
        const val WIDTH = 576
        const val HEIGHT = 640
        private const val ROWS = HEIGHT/CELL + 4
    }

    val rows = MutableList(ROWS) { RacerRow(-it*CELL,0,WIDTH) }
    private var target = WIDTH*.5
    private var center = target
    private var halfWidth = WIDTH*.4
    private var changeThreshold = 1.0
    private var minShift = 0.0

    fun scroll(cameraY: Double) {
        while (cameraY + rows.first().y > HEIGHT + 2*CELL) {
            rows.removeAt(0)
            rows.add(nextRow())
        }
    }

    private fun nextRow(): RacerRow {
        // Save just the seed for the next row, so restoring a long run takes
        // constant time and unseen turns do not change after activity recreation.
        val random = Random(seed)
        seed = random.nextLong()
        changeThreshold = max(.85,changeThreshold-.001)
        minShift = min(WIDTH*.8,minShift+.1)
        halfWidth = max(3.0*CELL,halfWidth-.05)
        if (random.nextDouble() > changeThreshold) {
            // Sample the permitted intervals directly instead of retrying.
            val left = max(0.0,target-minShift)
            val right = max(0.0,WIDTH-target-minShift)
            val pick = random.nextDouble()*(left+right)
            target = if (pick < left) pick else WIDTH-right+(pick-left)
        }
        center += (target-center)*.1
        val last = rows.last()
        val left = max(0,ceil((center-halfWidth)/CELL).toInt()*CELL)
        val right = min(WIDTH,floor((center+halfWidth)/CELL).toInt()*CELL)
        val row = RacerRow(last.y-CELL,left,right,last.left,last.right)
        for (x in 0 until WIDTH step CELL) {
            val inside = x >= left && x+CELL <= right
            if (random.nextDouble() <= (if (inside) .98 else .4)) continue
            val offsetX = x+24+random.nextDouble()*16
            val offsetY = row.y+24+random.nextDouble()*16
            val variant = if (inside) random.nextInt(4) else if (random.nextDouble() > .8) random.nextInt(3) else 0
            row.decorations.add(RacerDecoration(x/CELL,inside,variant,offsetX,offsetY))
        }
        return row
    }

    /** Test for a present before correcting either side of the sloping course. */
    fun collide(body: RacerBody): Boolean {
        body.wallAngle = null
        val row = rows.firstOrNull { body.y >= it.y && body.y <= it.y+CELL } ?: return false
        val gift = row.decorations.indexOfFirst { it.gift &&
            body.x >= it.column*CELL && body.x <= (it.column+1)*CELL }
        if (gift >= 0) row.decorations.removeAt(gift)
        val offset = (body.y-row.y)/CELL
        val left = row.left + (row.lowerLeft-row.left)*offset
        val right = row.right + (row.lowerRight-row.right)*offset
        if (body.x-body.radius <= left) {
            body.x = left + body.radius + .1
            body.wallAngle = atan2((row.left-row.lowerLeft).toDouble(),CELL.toDouble())
        } else if (body.x+body.radius >= right) {
            body.x = right - body.radius - .1
            body.wallAngle = atan2((row.right-row.lowerRight).toDouble(),CELL.toDouble())
        }
        return gift >= 0
    }

    fun write(out: DataOutputStream) {
        out.writeLong(seed)
        for (value in doubleArrayOf(target,center,halfWidth,changeThreshold,minShift)) out.writeDouble(value)
        for (row in rows) {
            out.writeInt(row.y)
            out.writeInt(row.left)
            out.writeInt(row.right)
            out.writeInt(row.lowerLeft)
            out.writeInt(row.lowerRight)
            out.writeInt(row.decorations.size)
            for (item in row.decorations) {
                out.writeInt(item.column)
                out.writeBoolean(item.gift)
                out.writeInt(item.variant)
                out.writeDouble(item.x)
                out.writeDouble(item.y)
            }
        }
    }

    fun read(input: DataInputStream) {
        seed = input.readLong()
        target = input.readDouble()
        center = input.readDouble()
        halfWidth = input.readDouble()
        changeThreshold = input.readDouble()
        minShift = input.readDouble()
        repeat(ROWS) { i ->
            val row = RacerRow(input.readInt(),input.readInt(),input.readInt(),input.readInt(),input.readInt())
            repeat(input.readInt()) {
                row.decorations.add(RacerDecoration(input.readInt(),input.readBoolean(),
                    input.readInt(),input.readDouble(),input.readDouble()))
            }
            rows[i] = row
        }
    }
}
