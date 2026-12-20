// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.tracker.RouteStop
import java.time.DateTimeException
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Place names and clocks for the displayed stop, independent of the TV's time zone. */
internal class JourneyPlaces(
    private val locale: Locale,
    private val pole: String,
    private val localLabel: String
) {
    private val countries = mutableMapOf<String, String>()
    private val zones = mutableMapOf<String, ZoneId>()
    private val format = DateTimeFormatter.ofPattern("dd MMM  ·  HH:mm:ss", locale)

    fun name(stop: RouteStop) = when {
        stop.region == "ZZ" -> pole
        locale.language == "de" -> stop.cityDe
        else -> stop.city
    }

    fun country(stop: RouteStop) = countries.getOrPut(stop.region) {
        val region = Locale.Builder().setRegion(stop.region).build()
        region.getDisplayCountry(locale).takeUnless { it.isBlank() || it == stop.region }
            ?: region.getDisplayCountry(Locale.ENGLISH).ifBlank { stop.region }
    }

    fun zone(stop: RouteStop): ZoneId = zones.getOrPut(stop.zone) {
        // Some Android TV 11 devices still use the earlier IANA spellings.
        zoneOrNull(stop.zone) ?: when (stop.zone) {
            "Europe/Kyiv" -> zoneOrNull("Europe/Kiev")
            "America/Nuuk" -> zoneOrNull("America/Godthab")
            else -> null
        } ?: ZoneOffset.UTC
    }

    fun clock(stop: RouteStop, instant: Instant): String {
        val zone = zone(stop)
        val label = if (stop.region == "ZZ" || zone == ZoneOffset.UTC) "UTC" else localLabel
        return label + "  " + format.format(instant.atZone(zone))
    }

    private fun zoneOrNull(id: String) = try {
        ZoneId.of(id)
    } catch (_: DateTimeException) {
        null
    }
}
