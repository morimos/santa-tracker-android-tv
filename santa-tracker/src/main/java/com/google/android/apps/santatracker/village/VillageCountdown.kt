/* Apache-2.0. Village timing adapted from Google Santa Tracker Web,
 * Copyright 2020 Google LLC, static/scenes/modvil/elements/maputils.js. */
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.tracker.JourneySchedule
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
    val greetingKey: String?,
    val polePreview: Boolean
) {
    fun departureDate(zone: ZoneId, locale: Locale): String {
        val format = if (locale.language == "de") {
            DateTimeFormatter.ofPattern("d. MMMM yyyy 'um' HH:mm 'Uhr' (z)", locale)
        } else DateTimeFormatter.ofLocalizedDateTime(java.time.format.FormatStyle.LONG)
            .withLocale(locale)
        return format.withZone(zone).format(departure)
    }

    val waiting get() = remainingMillis > 0L
    val flying get() = greetingKey == "voyage"
    val reviewAvailable get() = greetingKey == "holidays"

    companion object {
        fun at(now: Instant, zone: ZoneId = ZoneId.systemDefault()): VillageCountdown {
            val year = now.atZone(ZoneOffset.UTC).year
            val start = JourneySchedule.start(year)
            // The preview opens at local midnight on December 1. The flight and the
            // season change stay on UTC, even when the TV is still on December 31.
            val local = now.atZone(zone)
            val polePreview = now < start && local.year == year && local.month == Month.DECEMBER
            val milliseconds = start.toEpochMilli() - now.toEpochMilli()
            val message = when {
                now < start -> null
                now < start.plusMillis(JourneySchedule.DURATION_MS) -> "voyage"
                else -> "holidays"
            }
            return VillageCountdown(start, milliseconds.coerceAtLeast(0), message, polePreview)
        }
    }
}
