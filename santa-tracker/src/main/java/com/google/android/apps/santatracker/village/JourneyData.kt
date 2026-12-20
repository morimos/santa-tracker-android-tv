// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.content.Context
import com.google.android.apps.santatracker.tracker.SantaRoute

/** The bundled itinerary contains no external links, media feeds or device location data. */
internal object JourneyData {
    @Volatile private var itinerary: SantaRoute? = null
    fun route(context: Context): SantaRoute = itinerary ?: synchronized(this) {
        itinerary ?: context.assets.open("tracker/route.tsv").use { SantaRoute.read(it) }
            .also { itinerary = it }
    }
}
