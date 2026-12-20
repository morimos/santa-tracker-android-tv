// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.tracker.SantaRoute
import java.io.File
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

class HomeCountriesTest {
    private val route = SantaRoute.read(File("../tracker/src/main/assets/tracker/route.tsv").inputStream())
    private val german = JourneyPlaces(Locale.GERMAN, "Nordpol", "Ortszeit")

    @Test fun everyCityAppearsExactlyOnceAndBothPolesAreExcluded() {
        val countries = homeCountries(route, german, Locale.GERMAN)
        assertEquals(217, countries.size)
        assertEquals((1..600).toList(), countries.flatMap { it.cities }.sorted())
        for (country in countries) {
            assertEquals(1, country.cities.map { route.stops[it].region }.distinct().size)
            assertTrue(country.cities.all { german.country(route.stops[it]) == country.name })
        }
        // A one-city region still has a city step and can be exited without saving.
        val iceland = countries.single { it.name == "Island" }
        assertEquals("Reykjavík", route.stops[iceland.cities.single()].city)
    }

    @Test fun localizedSortRetainsOriginalRouteIndices() {
        val countries = homeCountries(route, german, Locale.GERMAN)
        val names = countries.map { it.name }
        assertTrue(names.indexOf("Österreich") in 1 until names.indexOf("Schweiz"))
        val cities = countries.single { it.name == "Deutschland" }.cities
        val labels = cities.map { german.name(route.stops[it]) }
        assertTrue(labels.indexOf("Köln") in 1 until labels.indexOf("Leipzig"))
        assertTrue(labels.indexOf("München") in 1 until labels.indexOf("Nürnberg"))
        assertEquals("2867714", route.stops[cities[labels.indexOf("München")]].id)
        val english = JourneyPlaces(Locale.ENGLISH, "North Pole", "Local time")
        val germany = homeCountries(route, english, Locale.ENGLISH).single { it.name == "Germany" }
        assertEquals(cities.sorted(), germany.cities.sorted())
    }
}
