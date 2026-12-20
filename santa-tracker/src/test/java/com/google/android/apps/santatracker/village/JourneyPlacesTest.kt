// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.tracker.GeoPoint
import com.google.android.apps.santatracker.tracker.RouteStop
import java.time.Instant
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

class JourneyPlacesTest {
    private val en = JourneyPlaces(Locale.ENGLISH, "North Pole", "Local time")
    private val de = JourneyPlaces(Locale.GERMANY, "Nordpol", "Ortszeit")
    private val tokyo = RouteStop("1850147", "Tokyo", "Tokio", "JP", "Asia/Tokyo",
        GeoPoint(35.68, 139.69), 0, 0, 0)
    private val instant = Instant.parse("2026-12-24T10:15:00Z")

    @Test fun germanNamesFollowTheSelectedLanguage() {
        assertEquals("Tokio", de.name(tokyo))
        assertEquals("Tokyo", en.name(tokyo))
        assertEquals("Japan", de.country(tokyo))
        assertEquals("Deutschland", de.country(tokyo.copy(region = "DE")))
        assertEquals("Ortszeit", de.clock(tokyo, instant).substringBefore(' '))
    }

    @Test fun localCalendarDayChangesAcrossTheDateLine() {
        val first = tokyo.copy(zone = "Pacific/Kiritimati")
        val last = tokyo.copy(zone = "Pacific/Pago_Pago")
        assertEquals("Local time  25 Dec  ·  00:15:00", en.clock(first, instant))
        assertEquals("Local time  24 Dec  ·  23:42:55",
            en.clock(last, Instant.parse("2026-12-25T10:42:55Z")))
        assertEquals("Local time  24 Dec  ·  20:30:00",
            en.clock(tokyo.copy(zone = "Europe/Berlin"), Instant.parse("2026-12-24T19:30:00Z")))
    }

    @Test fun polesAndUnknownZonesAreExplicitlyUtc() {
        val pole = tokyo.copy(region = "ZZ", zone = "UTC")
        assertEquals("Nordpol", de.name(pole))
        assertEquals("UTC  24 Dec  ·  10:15:00", en.clock(pole, instant))
        assertEquals(en.clock(pole, instant), en.clock(tokyo.copy(zone = "Test/Unknown"), instant))
    }
}
