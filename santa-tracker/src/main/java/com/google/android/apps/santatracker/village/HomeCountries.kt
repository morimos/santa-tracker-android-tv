// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.tracker.SantaRoute
import java.text.Collator
import java.util.Locale

/** Keep route indices through both sorts. Translated labels are never identifiers. */
internal data class HomeCountry(val name: String, val cities: List<Int>)

internal fun homeCountries(route: SantaRoute, places: JourneyPlaces, locale: Locale): List<HomeCountry> {
    val stops = route.stops
    val collator = Collator.getInstance(locale)
    val byCity = compareBy<Int, String>(collator) { places.name(stops[it]) }
    return (1 until stops.lastIndex).groupBy { stops[it].region }.values.map { cities ->
        HomeCountry(places.country(stops[cities.first()]), cities.sortedWith(byCity))
    }.sortedWith(compareBy(collator) { it.name })
}
