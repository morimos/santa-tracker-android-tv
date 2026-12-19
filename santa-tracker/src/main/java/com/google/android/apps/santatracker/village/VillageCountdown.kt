/* Apache-2.0. Village timing adapted from Google Santa Tracker Web,
 * Copyright 2020 Google LLC, static/scenes/modvil/elements/maputils.js. */
package com.google.android.apps.santatracker.village

import java.time.Duration
import java.time.Instant
import java.time.Month
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The village needs only the public holiday schedule and the device clock. */
internal data class VillageCountdown private constructor(
    val departure: Instant,
    val remainingMillis: Long,
    val greetingKey: String?
) {
    fun departureDate(zone: ZoneId, locale: Locale): String {
        val format = if (locale.language == "de") {
            DateTimeFormatter.ofPattern("d. MMMM yyyy 'um' HH:mm 'Uhr' (z)", locale)
        } else DateTimeFormatter.ofLocalizedDateTime(java.time.format.FormatStyle.LONG)
            .withLocale(locale)
        return format.withZone(zone).format(departure)
    }

    companion object {
        private val JOURNEY = Duration.ofHours(25)

        fun at(now: Instant): VillageCountdown {
            val year = now.atZone(ZoneOffset.UTC).year
            val start = java.time.LocalDate.of(year, Month.DECEMBER, 24)
                .atTime(10, 0).toInstant(ZoneOffset.UTC)
            val milliseconds = start.toEpochMilli() - now.toEpochMilli()
            val message = when {
                now < start -> null
                now < start.plus(JOURNEY) -> "voyage"
                else -> "holidays"
            }
            return VillageCountdown(start, milliseconds.coerceAtLeast(0), message)
        }
    }
}
