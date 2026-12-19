/* Apache-2.0. Adapted from Google Santa Tracker Web, static/scenes/traditions.
 * Copyright 2015 Google Inc. All rights reserved. Copyright 2020 Google LLC.
 * Google supplies the locations, viewports, pin indices and reading order. */
package com.google.android.apps.santatracker.village

import java.io.InputStream
import kotlin.math.abs
import kotlin.math.asinh
import kotlin.math.hypot
import kotlin.math.tan

// Use the same projected coordinate space as the imported Natural Earth outlines.
private fun mercatorY(latitude: String) =
    -Math.toDegrees(asinh(tan(Math.toRadians(latitude.toDouble())))).toFloat()

internal data class Tradition(
    val id: String, val pin: Int, val x: Float, val y: Float,
    val west: Float, val north: Float, val east: Float, val south: Float, val zoomLimit: Int
) {
    val titleKey get() = id + "_country_name"
    val storyKey get() = id + "_tradition"

    companion object {
        fun read(stream: InputStream) = stream.bufferedReader().useLines { lines ->
            lines.map { row ->
                val f = row.split(' ')
                Tradition(f[0], f[1].toInt(), f[3].toFloat(), mercatorY(f[2]),
                    f[5].toFloat(), mercatorY(f[6]), f[7].toFloat(), mercatorY(f[4]), f[8].toInt())
            }.toList()
        }
    }
}

internal data class MapCamera(val centerX: Float, val centerY: Float, val scale: Float) {
    fun x(longitude: Float) = (longitude - centerX) * scale + VW / 2f
    fun y(projected: Float) = (projected - centerY) * scale + VH / 2f

    companion object {
        fun world(places: List<Tradition>): MapCamera {
            val left = places.minOf { it.x }
            val right = places.maxOf { it.x }
            val top = places.minOf { it.y }
            val bottom = places.maxOf { it.y }
            val zoom = minOf(1320f / (right - left), 570f / (bottom - top)).coerceAtLeast(VW / 360f)
            return MapCamera((left + right) / 2, (top + bottom) / 2, zoom)
        }

        fun detail(place: Tradition): MapCamera {
            // Google extends the western edge by 30%. Keep the marker clear of the
            // TV text panel and illustration, even for Ottawa south of its viewport.
            val west = place.west - .3f * (place.east - place.west)
            val south = maxOf(place.south, place.y)
            val limit = if (place.zoomLimit == 0) Float.MAX_VALUE else 256f * (1 shl place.zoomLimit) / 360
            val zoom = minOf(870f / (place.east - west), 656f / (south - place.north), limit)
            val markerX = (995f + (place.x - (place.east + west) / 2) * zoom).coerceIn(755f, 1105f)
            val markerY = (418f + (place.y - (south + place.north) / 2) * zoom).coerceIn(160f, 649f)
            return MapCamera(place.x - (markerX - VW / 2f) / zoom, place.y - (markerY - VH / 2f) / zoom, zoom)
        }
    }
}

internal enum class TraditionKey { LEFT, RIGHT, UP, DOWN, OK, BACK }

internal class TraditionsModel(
    val places: List<Tradition>, restored: String? = null, reading: Boolean = false, offset: Int = 0
) {
    var index = places.indexOfFirst { it.id == restored }.coerceAtLeast(0)
        private set
    val current get() = places[index]
    var detail = reading
        private set
    var scroll = offset.coerceAtLeast(0)
        private set
    val world = MapCamera.world(places)
    val camera get() = if (detail) MapCamera.detail(current) else world

    /** Choose the nearest clear label position, including gaps beside neighbouring pins. */
    fun labelCenter(halfWidth: Float): Pair<Float, Float> {
        val x = world.x(current.x)
        val y = world.y(current.y)
        var best = Float.POSITIVE_INFINITY
        var center = VW / 2f to 700f
        for (dy in listOf(-70, 75, 0, -88, 88, -112, 112, -146, 146)) {
            val cy = y + dy
            if (cy !in 165f..745f) continue
            val nearby = places.filter { abs(world.y(it.y) - cy) < 48 }
            fun consider(candidate: Float) {
                val cx = candidate.coerceIn(80f + halfWidth, 1520f - halfWidth)
                val dx = abs(cx - x)
                if (dy == 0 && dx < halfWidth + 41) return
                if (nearby.any { abs(world.x(it.x) - cx) < halfWidth + 21 }) return
                val distance = hypot((dx - halfWidth).coerceAtLeast(0f), (abs(dy) - 26f).coerceAtLeast(0f))
                val score = distance + .08f * dx
                if (score < best) {
                    best = score
                    center = cx to cy
                }
            }
            consider(x)
            for (p in nearby) {
                val gap = halfWidth + if (p == current) 46 else 23
                consider(world.x(p.x) - gap)
                consider(world.x(p.x) + gap)
            }
        }
        return center
    }

    // Select a visible neighbour in the pressed direction. Use distance along
    // the axis with an extra penalty for sideways travel in dense clusters.
    private fun neighbour(dx: Int, dy: Int): Int {
        var best = index
        var cost = Float.POSITIVE_INFINITY
        for ((i, candidate) in places.withIndex()) {
            val x = candidate.x - current.x
            val y = candidate.y - current.y
            val forward = x * dx + y * dy
            val lateral = abs(x * dy - y * dx)
            if (forward <= 0f || lateral > forward * 1.15f) continue
            val score = forward + 2.25f * lateral * lateral / forward
            if (score < cost) {
                best = i
                cost = score
            }
        }
        return best
    }

    fun clampScroll(maxScroll: Int) { scroll = scroll.coerceIn(0, maxScroll) }

    /** False only when Back should return to the kitchen. */
    fun handle(key: TraditionKey, maxScroll: Int, step: Int): Boolean {
        when (key) {
            TraditionKey.BACK, TraditionKey.OK -> {
                if (!detail && key == TraditionKey.BACK) return false
                detail = !detail
                scroll = 0
            }
            TraditionKey.LEFT, TraditionKey.RIGHT -> {
                val dir = if (key == TraditionKey.LEFT) -1 else 1
                index = if (detail) Math.floorMod(index + dir, places.size) else neighbour(dir, 0)
                scroll = 0
            }
            TraditionKey.UP, TraditionKey.DOWN -> {
                val dir = if (key == TraditionKey.UP) -1 else 1
                if (detail) scroll = (scroll + dir * step).coerceIn(0, maxScroll)
                else index = neighbour(0, dir)
            }
        }
        return true
    }
}
