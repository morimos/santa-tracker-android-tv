/*
 * Copyright 2020 Google LLC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Adapted from Google Santa Tracker Web, static/src/api/spherical.js
 * (originally based on Maps API JS). Kotlin coordinates and distances in km.
 */
package com.google.android.apps.santatracker.tracker

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

data class GeoPoint(val lat: Double, val lng: Double)

// Mean radius used by the community itinerary's great-circle distances.
private const val EARTH_RADIUS_KM = 6371.009

private fun GeoPoint.angleTo(to: GeoPoint): Double {
    val dLat = sin(Math.toRadians(to.lat - lat) / 2)
    val dLng = sin(Math.toRadians(to.lng - lng) / 2)
    val h = dLat * dLat + cos(Math.toRadians(lat)) * cos(Math.toRadians(to.lat)) * dLng * dLng
    return 2 * asin(sqrt(h.coerceIn(0.0, 1.0)))
}

internal fun GeoPoint.distanceTo(to: GeoPoint): Double = angleTo(to) * EARTH_RADIUS_KM

internal fun GeoPoint.headingTo(to: GeoPoint): Double {
    val fromLat = Math.toRadians(lat)
    val toLat = Math.toRadians(to.lat)
    val dLng = Math.toRadians(to.lng - lng)
    val y = sin(dLng) * cos(toLat)
    val x = cos(fromLat) * sin(toLat) - sin(fromLat) * cos(toLat) * cos(dLng)
    return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
}

/** Follow the short arc across the antimeridian, for both the marker and its trail. */
internal fun GeoPoint.interpolate(to: GeoPoint, fraction: Double): GeoPoint {
    if (fraction <= 0.0) return this
    if (fraction >= 1.0) return to
    if (lng == to.lng) return GeoPoint(lat + (to.lat - lat) * fraction, lng)
    val angle = angleTo(to)
    val sinAngle = sin(angle)
    if (sinAngle < 1E-6) return this
    val a = sin((1 - fraction) * angle) / sinAngle
    val b = sin(fraction * angle) / sinAngle
    val fromLat = Math.toRadians(lat)
    val fromLng = Math.toRadians(lng)
    val toLat = Math.toRadians(to.lat)
    val toLng = Math.toRadians(to.lng)
    val x = a * cos(fromLat) * cos(fromLng) + b * cos(toLat) * cos(toLng)
    val y = a * cos(fromLat) * sin(fromLng) + b * cos(toLat) * sin(toLng)
    val z = a * sin(fromLat) + b * sin(toLat)
    return GeoPoint(Math.toDegrees(atan2(z, hypot(x, y))), Math.toDegrees(atan2(y, x)))
}
