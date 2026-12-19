/* Google Santa Tracker Mercator, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.DataInputStream
import java.io.InputStream
import kotlin.math.*

private fun project(radians: Double) = -Math.toDegrees(asinh(tan(radians)))
private fun projectDegrees(latitude: Double) = project(Math.toRadians(latitude))

/** Same units as the existing Natural Earth atlas. Level 10 shows the world,
 * including the high-latitude island groups of Canada and Greenland. */
internal class MercatorMap(w: Double, n: Double, e: Double, s: Double, val world: Boolean) {
    companion object {
        const val WIDTH = 1071
        const val HEIGHT = 720
    }
    private val cx = (w + e) / 2
    private val cy = (projectDegrees(n) + projectDegrees(s)) / 2
    val scale = if (world) min((WIDTH - 60) / 360.0, (HEIGHT - 118) / 242.0)
        else min((WIDTH - 134) / (e - w), (HEIGHT - 151) / (projectDegrees(s) - projectDegrees(n)))
    fun x(longitude: Double) = (longitude - cx) * scale + WIDTH / 2.0
    fun y(projected: Double) = (projected - cy) * scale + HEIGHT / 2.0
    fun latitude(y: Double) = atan(sinh(-Math.toRadians((y - HEIGHT / 2.0) / scale + cy)))
}

internal class MercatorLevel(val map: MercatorMap, val shapes: List<MercatorShape>) {
    companion object {
        fun read(stream: InputStream): List<MercatorLevel> = DataInputStream(stream.buffered()).use { src ->
            require(src.readInt() == 0x4d433031 && src.readUnsignedByte() == 10) // MC01
            List(10) { i ->
                val map = MercatorMap(src.readDouble(), src.readDouble(), src.readDouble(), src.readDouble(), i == 9)
                val pool = List(src.readUnsignedByte()) {
                    val key = src.readUTF()
                    val rings = List(src.readUnsignedShort()) {
                        DoubleArray(2 * src.readUnsignedShort()) { src.readInt() / 100000.0 }
                    }
                    MercatorShape(map, key, rings)
                }
                MercatorLevel(map, pool)
            }.also { require(src.read() == -1) }
        }
    }
}

/** Original polygon, including every island. Store the target in map pixels.
 * For world mode resolve each vertex into a local forward/east/north basis.
 * Rotating this basis at the cursor preserves distance and bearing, as in
 * mercator/js/utils.js moveToGeodesic, without calls to Maps. */
internal class MercatorShape(val map: MercatorMap, val label: String, coordinates: List<DoubleArray>) {
    val target = coordinates.map { ring ->
        FloatArray(ring.size) { i ->
            if (i % 2 == 0) map.x(ring[i]).toFloat() else map.y(projectDegrees(ring[i])).toFloat()
        }
    }
    val left: Float
    val right: Float
    val top: Float
    val bottom: Float
    val x: Double
    val y: Double
    val minY: Double
    val maxY: Double
    private val axes: List<DoubleArray>

    init {
        var west = 180.0
        var east = -180.0
        var south = 90.0
        var north = -90.0
        for (ring in coordinates) for (i in ring.indices step 2) {
            west = min(west, ring[i])
            east = max(east, ring[i])
            south = min(south, ring[i+1])
            north = max(north, ring[i+1])
        }
        left = map.x(west).toFloat()
        right = map.x(east).toFloat()
        top = map.y(projectDegrees(north)).toFloat()
        bottom = map.y(projectDegrees(south)).toFloat()
        val longitude = (west + east) / 2
        val latitude = Math.toRadians((north + south) / 2)
        x = map.x(longitude)
        y = map.y(project(latitude))
        var rise = 0.0
        var fall = 0.0
        axes = if (!map.world) emptyList() else coordinates.map { ring ->
            val basis = DoubleArray(ring.size / 2 * 3)
            for (i in ring.indices step 2) {
                val d = Math.toRadians(ring[i] - longitude)
                val a = Math.toRadians(ring[i+1])
                val j = i / 2 * 3
                basis[j] = sin(a)*sin(latitude) + cos(a)*cos(latitude)*cos(d)
                basis[j+1] = cos(a)*sin(d)
                basis[j+2] = sin(a)*cos(latitude) - cos(a)*sin(latitude)*cos(d)
                val incline = Math.toDegrees(atan2(basis[j+2], basis[j]))
                rise = max(rise, incline)
                fall = min(fall, incline)
            }
            basis
        }
        // Avoid pulling any vertex across a pole or losing the handle behind the frame.
        minY = if (map.world) min(y, max(24.0, map.y(projectDegrees(85 - rise)))) else 24.0
        maxY = if (map.world) min(630.0, map.y(projectDegrees(-85 - fall))) else 630.0
    }

    fun move(px: Double, py: Double, rings: List<FloatArray>) {
        if (!map.world) {
            for (r in rings.indices) {
                val source = target[r]
                val to = rings[r]
                for (i in source.indices step 2) {
                    to[i] = (source[i] + px - x).toFloat()
                    to[i+1] = (source[i+1] + py - y).toFloat()
                }
            }
            return
        }
        val a = map.latitude(py)
        val sa = sin(a)
        val ca = cos(a)
        for (r in rings.indices) {
            val basis = axes[r]
            val to = rings[r]
            for (i in to.indices step 2) {
                val j = i / 2 * 3
                val dx = atan2(basis[j+1], basis[j]*ca - basis[j+2]*sa)
                val lat = asin((basis[j]*sa + basis[j+2]*ca).coerceIn(-1.0,1.0))
                to[i] = (px + Math.toDegrees(dx)*map.scale).toFloat()
                to[i+1] = map.y(project(lat)).toFloat()
            }
        }
    }

    /** All vertices must fit the original bounding box plus the 20 Web pixel tolerance. */
    fun matches(rings: List<FloatArray>): Boolean {
        for (ring in rings) for (i in ring.indices step 2) {
            if (ring[i] < left-20 || ring[i] > right+20 ||
                ring[i+1] < top-20 || ring[i+1] > bottom+20) return false
        }
        return true
    }
}
