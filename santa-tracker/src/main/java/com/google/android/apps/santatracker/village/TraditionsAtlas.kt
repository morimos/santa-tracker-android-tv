/* SPDX-License-Identifier: Apache-2.0
 * Offline rendering of Natural Earth 1:50m public domain country outlines.
 * Palette adapted from Google Santa Tracker Web, static/src/deps/mapstyles.json. */
package com.google.android.apps.santatracker.village

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import java.io.DataInputStream
import java.util.concurrent.Executors

internal fun AssetManager.traditionImage(name: String): Bitmap =
    open("traditions/" + name + ".png").use { requireNotNull(BitmapFactory.decodeStream(it)) }

/** Projected paths live on one worker. Only the overview and the visible page stay in memory. */
internal class TraditionsAtlas(private val assets: AssetManager) : AutoCloseable {
    class Page(val map: Bitmap, val art: Bitmap?)
    private class Land(val id: String, val path: Path, val bounds: RectF)

    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val land by lazy { readLand() }
    private var overview: Page? = null
    @Volatile private var generation = 0

    fun request(camera: MapCamera, country: String?, ready: (Page) -> Unit) {
        val ticket = ++generation
        if (country == null) overview?.let { ready(it); return }
        worker.execute {
            if (generation != ticket) return@execute
            val map = drawMap(camera, country)
            if (generation != ticket) return@execute
            val page = Page(map, country?.let { assets.traditionImage(it) })
            main.post {
                if (ticket == generation) {
                    if (country == null) overview = page
                    ready(page)
                }
            }
        }
    }

    // See tools/import-traditions.cjs. The first ring is the boundary, any others are holes.
    private fun readLand() = DataInputStream(assets.open("traditions/land.bin").buffered()).use { input ->
        require(input.readInt() == 0x4e453530) // NE50
        val result = ArrayList<Land>()
        repeat(input.readInt()) {
            val id = input.readUnsignedByte().toChar().toString() + input.readUnsignedByte().toChar()
            repeat(input.readInt()) {
                val path = Path().apply { fillType = Path.FillType.EVEN_ODD }
                repeat(input.readInt()) {
                    val points = input.readInt()
                    path.moveTo(input.readFloat(), input.readFloat())
                    repeat(points - 1) { path.lineTo(input.readFloat(), input.readFloat()) }
                    path.close()
                }
                val bounds = RectF()
                path.computeBounds(bounds, true)
                result.add(Land(id, path, bounds))
            }
        }
        result
    }

    private fun drawMap(camera: MapCamera, country: String?): Bitmap {
        val bitmap = Bitmap.createBitmap(VW, VH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(SEA)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            color = 0xffc7c7be.toInt()
            strokeWidth = (if (country == null) .85f else 1.4f) / camera.scale
        }
        // Repeat across the antimeridian so New Zealand and the Pacific aren't cut off.
        val dy = VH / (2 * camera.scale)
        val dx = VW / (2 * camera.scale)
        for (wrap in -1..1) {
            val center = camera.centerX + wrap * 360f
            if (center - dx > 180 || center + dx < -180) continue
            canvas.save()
            canvas.translate(VW / 2f, VH / 2f)
            canvas.scale(camera.scale, camera.scale)
            canvas.translate(-center, -camera.centerY)
            for (shape in land) {
                if (!shape.bounds.intersects(center - dx, camera.centerY - dy,
                        center + dx, camera.centerY + dy)) continue
                fill.color = if (shape.id == country) 0xffffe7a9.toInt() else 0xfff0ebe1.toInt()
                canvas.drawPath(shape.path, fill)
                canvas.drawPath(shape.path, border)
            }
            canvas.restore()
        }
        return bitmap
    }

    override fun close() {
        generation++
        worker.shutdownNow()
        overview = null
    }

    companion object { const val SEA = 0xff91e0dc.toInt() }
}
