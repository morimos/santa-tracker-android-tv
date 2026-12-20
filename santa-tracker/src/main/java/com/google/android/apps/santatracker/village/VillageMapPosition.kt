// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.os.Bundle
import com.google.android.apps.santatracker.tracker.GeoPoint

/** Only geographic coordinates cross the activity boundary. The two viewports crop differently. */
internal data class VillageMapPosition(val center: GeoPoint, val zoom: Int) {
    fun bundle(departure: Long) = Bundle().apply {
        putLong("season", departure)
        putLong("clock", JourneyTime.session)
        putDouble("lat", center.lat)
        putDouble("lng", center.lng)
        putInt("level", zoom)
    }

    companion object {
        const val KEY = "villageMapPosition"

        fun read(state: Bundle?, departure: Long): VillageMapPosition? {
            val saved = state?.getBundle(KEY) ?: return null
            if (departure == 0L || saved.getLong("season") != departure ||
                saved.getLong("clock") != JourneyTime.session) return null
            val lat = saved.getDouble("lat", Double.NaN)
            val lng = saved.getDouble("lng", Double.NaN)
            val zoom = saved.getInt("level", -1)
            if (lat !in -90.0..90.0 || lng !in -180.0..180.0 || zoom !in 0..4) return null
            return VillageMapPosition(GeoPoint(lat, lng), zoom)
        }
    }
}
