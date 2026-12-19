/* Google Santa Tracker Jam Band, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Original illustrated layers and CSS motion. Tracks in the atlas hold
 * waiting, pattern 0 and pattern 1 in that order. The tray uses the rest pose. */
internal class JamArt(assets: AssetManager) {
    private val images = mutableMapOf<String,Bitmap>()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val dest = RectF()
    private val matrixValues = FloatArray(9).apply { this[8] = 1f }
    private val local = Matrix()
    private class Part(val bitmap: Bitmap, val parent: Int, val tracks: Array<FloatArray>) {
        val matrix = Matrix()
    }
    private class Player(val width: Float, val left: Float) {
        val parts = mutableListOf<Part>()
    }
    private val players = mutableListOf<Player>()

    init {
        val bytes = assets.open("jam/art.bin").use { it.readBytes() }
        val binary = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assets.open("jam/catalog.tsv").bufferedReader().useLines { lines ->
            lines.forEach { line ->
                val row = line.split('\t')
                when (row[0]) {
                    "i" -> {
                        val key = row[1]
                        val options = BitmapFactory.Options().apply {
                            if (key.startsWith("ceiling-light")) inSampleSize = 2
                        }
                        images[key] = checkNotNull(BitmapFactory.decodeByteArray(bytes,row[2].toInt(),row[3].toInt(),options))
                    }
                    "p" -> players.add(Player(row[2].toFloat(),row[3].toFloat()))
                    "a" -> {
                        binary.position(row[3].toInt())
                        val tracks = Array(3) { i -> FloatArray(6*row[4+i].toInt()) { binary.float } }
                        players.last().parts += Part(images.getValue(row[1]),row[2].toInt(),tracks)
                    }
                }
            }
        }
    }

    fun image(c: Canvas, name: String, x: Float, y: Float, w: Float, h: Float, alpha: Int = 255) {
        dest.set(x,y,x+w,y+h)
        paint.alpha = alpha.coerceIn(0,255)
        c.drawBitmap(images.getValue(name),null,dest,paint)
    }

    fun player(c: Canvas, id: Int, centerX: Float, baseY: Float, mode: Int, tick: Long,
               scale: Float = 1f, alpha: Int = 255) {
        val player = players[id]
        paint.alpha = alpha
        c.save()
        c.translate(centerX,baseY)
        c.scale(scale,scale)
        c.translate(if (mode < 0) -player.width/2 else player.left-108f,-270f)
        dest.set(0f,0f,player.width,270f)
        for (i in player.parts.indices) {
            val part = player.parts[i]
            val track = part.tracks.getOrNull(mode)
            if (track == null || track.isEmpty()) local.reset() else {
                val offset = (tick % (track.size/6)).toInt()*6
                track.copyInto(matrixValues,0,offset,offset+6)
                local.setValues(matrixValues)
            }
            if (part.parent < 0) part.matrix.set(local)
            else part.matrix.setConcat(player.parts[part.parent].matrix,local)
            c.save()
            c.concat(part.matrix)
            c.drawBitmap(part.bitmap,null,dest,paint)
            c.restore()
        }
        c.restore()
    }
}
