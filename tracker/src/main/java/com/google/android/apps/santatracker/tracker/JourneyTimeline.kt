// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

enum class JournalKind { CITY, FACT, TAKEOFF, CONTINENT, GIFTS, NEARBY, HOME, LAST_STOP, RETURN }

/** [at] is milliseconds after takeoff. [stop] anchors the camera, even for an in-flight message. */
data class JournalEntry(
    val kind: JournalKind,
    val stop: Int,
    val at: Long,
    val factId: String? = null,
    val gifts: Long = 0L
) {
    // A city's preview and its delivered mail share one row. Other arrivals can share a timestamp.
    val key = when (kind) {
        JournalKind.GIFTS -> "gifts:$gifts"
        JournalKind.NEARBY -> "nearby:$at"
        else -> "$kind:$stop"
    }
}

/**
 * The journey log is a schedule, not a record of what this TV has seen. Build it once per
 * itinerary and home choice. The journal adds its pending destination outside the unlocked prefix.
 */
class JourneyTimeline(private val route: SantaRoute, factIds: Set<String>, home: Int?) {
    val entries: List<JournalEntry> = buildList {
        val remaining = factIds.toMutableSet()
        val seen = mutableSetOf<String>()
        val lastCity = route.stops.lastIndex - 1
        add(JournalEntry(JournalKind.TAKEOFF, 0, 0L))
        for (i in 1..lastCity) {
            val stop = route.stops[i]
            add(JournalEntry(JournalKind.CITY, i, stop.arrival))
            val fact = if (stop.region == "GB") "uk" else stop.region.lowercase()
            if (remaining.remove(fact)) add(JournalEntry(JournalKind.FACT, i, stop.arrival, fact))
            val continent = stop.continent()
            if (continent != null && seen.add(continent)) {
                add(JournalEntry(JournalKind.CONTINENT, i, stop.arrival))
            }
            if (i == home) {
                val nearby = stop.arrival - 30 * 60_000L
                if (nearby > 0) add(JournalEntry(JournalKind.NEARBY, route.at(nearby).stopIndex, nearby))
                add(JournalEntry(JournalKind.HOME, i, stop.arrival))
            }
            if (i == lastCity) add(JournalEntry(JournalKind.LAST_STOP, i, stop.arrival))
        }
        val billion = 1_000_000_000L
        for (milestone in billion until route.stops.last().presents step billion) {
            val at = firstGiftTime(milestone)
            add(JournalEntry(JournalKind.GIFTS, route.at(at).stopIndex, at, gifts = milestone))
        }
        add(JournalEntry(JournalKind.RETURN, route.stops.lastIndex, route.stops.last().arrival))

        // Stable sort. At an arrival, the newest-first TV list shows messages above facts above mail.
        sortBy { it.at }
    }

    /** The first millisecond at which the on-screen counter reaches the milestone, including rounding. */
    private fun firstGiftTime(gifts: Long): Long {
        var low = 0L
        var high = route.stops.last().arrival
        while (low < high) {
            val mid = (low + high) / 2
            if (route.at(mid).gifts < gifts) low = mid + 1 else high = mid
        }
        return low
    }

    /** Upper bound includes every event at exactly the current time, even after a seek or rewind. */
    fun count(frame: JourneyFrame): Int {
        val stop = route.stops[frame.stopIndex]
        val now = (if (frame.visiting) stop.departure else stop.arrival) - frame.remainingMs
        var low = 0
        var high = entries.size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (entries[mid].at <= now) low = mid + 1 else high = mid
        }
        return low
    }
}

/** Geographic groups for the bundled stops. A time zone alone would put Ankara in Europe. */
internal fun RouteStop.continent(): String? = when (region) {
    "TR" -> if (id == "745044") "EU" else "AS" // Istanbul's route point is west of the Bosporus.
    "RU" -> if (zone.startsWith("Europe/")) "EU" else "AS"
    "ES" -> if (zone == "Atlantic/Canary") "AF" else "EU"
    "US" -> if (zone == "Pacific/Honolulu") "OC" else "NA"
    "KI", "WS", "TO", "FJ", "NZ", "AU", "NC", "VU", "SB", "PG", "PW", "GU", "MP", "FM",
    "NR", "TV", "MH", "PF", "CK", "NU", "AS" -> "OC"
    "JP", "KR", "KP", "CN", "TW", "PH", "MY", "BN", "ID", "TL", "CX", "SG", "TH", "KH",
    "VN", "LA", "MO", "HK", "MN", "BT", "NP", "IN", "BD", "MM", "LK", "MV", "PK", "AF",
    "TJ", "KG", "KZ", "UZ", "IR", "TM", "AE", "OM", "QA", "BH", "SA", "IQ", "KW", "YE",
    "JO", "PS", "IL", "LB", "SY", "AZ", "GE", "AM", "CY" -> "AS"
    "BG", "RO", "MD", "UA", "BY", "LT", "LV", "EE", "FI", "NO", "SE", "DK", "PL", "DE",
    "NL", "GB", "FO", "IS", "IE", "BE", "LU", "FR", "PT", "AD", "MC", "CH", "LI", "AT",
    "CZ", "SK", "HU", "HR", "SI", "BA", "RS", "ME", "AL", "MK", "XK", "GR", "IT", "SM",
    "VA", "MT" -> "EU"
    "TN", "DZ", "LY", "EG", "SD", "ER", "DJ", "ET", "SO", "KE", "TZ", "SC", "MU", "RE",
    "MG", "KM", "MZ", "SZ", "ZA", "LS", "NA", "BW", "ZW", "ZM", "MW", "BI", "RW", "UG",
    "SS", "CF", "CD", "AO", "CG", "GA", "ST", "GQ", "CM", "TD", "NE", "NG", "BJ", "TG",
    "GH", "BF", "ML", "CI", "LR", "SL", "GN", "GW", "GM", "SN", "MR", "MA", "CV" -> "AF"
    "BR", "UY", "AR", "CL", "BO", "PY", "GF", "SR", "GY", "VE", "PE", "EC", "CO" -> "SA"
    "PA", "CR", "NI", "HN", "SV", "GT", "BZ", "MX", "CU", "KY", "JM", "AW", "CW", "TT",
    "GD", "VC", "BB", "LC", "DM", "AG", "KN", "VI", "PR", "DO", "HT", "BS", "BM", "CA",
    "GL" -> "NA"
    else -> null
}
