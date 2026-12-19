/* Google Santa Tracker Mercator, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.content.res.AssetManager
import android.graphics.*
import android.os.Handler
import android.os.Looper
import java.io.DataInputStream
import java.util.concurrent.Executors

internal fun Path.rings(points: List<FloatArray>) {
    rewind()
    fillType = Path.FillType.EVEN_ODD
    for (ring in points) {
        moveTo(ring[0],ring[1])
        for (i in 2 until ring.size step 2) lineTo(ring[i],ring[i+1])
        close()
    }
}

/** Draw the existing Natural Earth 1:50m data in the Web game's palette.
 * The map is fixed throughout a round. Render it once off the UI thread. */
internal class MercatorAtlas(private val assets: AssetManager) : AutoCloseable {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private class Land(val path: Path, val bounds: RectF)
    private val land by lazy { readLand() }
    @Volatile private var generation = 0

    fun request(level: MercatorLevel, ready: (Bitmap) -> Unit) {
        val token = ++generation
        worker.execute {
            if (token != generation) return@execute
            val bitmap = render(level)
            main.post { if (token == generation) ready(bitmap) }
        }
    }

    private fun readLand(): List<Land> {
        val result = ArrayList<Land>()
        DataInputStream(assets.open("traditions/land.bin").buffered()).use { input ->
            require(input.readInt() == 0x4e453530) // NE50, see tools/import-traditions.cjs
            repeat(input.readInt()) {
                input.readUnsignedShort() // two-letter country code
                repeat(input.readInt()) {
                    val path = Path().apply { fillType = Path.FillType.EVEN_ODD }
                    repeat(input.readInt()) {
                        val count = input.readInt()
                        path.moveTo(input.readFloat(),input.readFloat())
                        repeat(count-1) { path.lineTo(input.readFloat(),input.readFloat()) }
                        path.close()
                    }
                    val bounds = RectF()
                    path.computeBounds(bounds,true)
                    result.add(Land(path,bounds))
                }
            }
        }
        return result
    }

    private fun render(level: MercatorLevel): Bitmap {
        val map = level.map
        val w = MercatorMap.WIDTH
        val h = MercatorMap.HEIGHT
        val image = Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xffdfd7c5.toInt() }
        val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            color = 0xfff6efe2.toInt()
            strokeWidth = (1.45/map.scale).toFloat()
        }
        canvas.drawColor(outline.color)
        for (wrap in -1..1) {
            val offset = 360.0*wrap
            canvas.save()
            canvas.translate(map.x(offset).toFloat(),map.y(0.0).toFloat())
            canvas.scale(map.scale.toFloat(),map.scale.toFloat())
            for (p in land) {
                val b = p.bounds
                if (map.x(b.left + offset) > w || map.x(b.right + offset) < 0 ||
                    map.y(b.top.toDouble()) > h || map.y(b.bottom.toDouble()) < 0) continue
                canvas.drawPath(p.path,fill)
                canvas.drawPath(p.path,outline)
            }
            canvas.restore()
        }
        // Display the same simplified coastlines the pieces use for matching.
        // Include the whole pool, so the background never gives the draw away.
        val path = Path()
        outline.strokeWidth = 1.45f
        for (shape in level.shapes) {
            path.rings(shape.target)
            canvas.drawPath(path,fill)
            canvas.drawPath(path,outline)
        }
        return image
    }

    override fun close() {
        generation++
        worker.shutdownNow()
    }
}
