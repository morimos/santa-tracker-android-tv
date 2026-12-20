/* Licensed under Apache-2.0.
 * Native TV adaptation of Google Santa Tracker Web, Copyright 2020 Google LLC.
 * Sources: static/entrypoint.js and static/src/core/config.js. */
package com.google.android.apps.santatracker.village

import java.time.LocalDate
import java.time.Month
import kotlin.random.Random

/** Call update with the TV's local date before displaying the entrance. */
internal class VillageRecommendations(
    private val random: Random = Random.Default,
    recent: List<Stop> = emptyList(),
    initialPlay: Stop? = null
) {
    private companion object {
        const val HISTORY_SIZE = 5
        val activities = VillageMenuGrid().tiles.map { it.stop }.filterNot { it in films || it in collectionCards }

        // Our offline calendar replaces the Web's remotely configured December picks.
        val december = listOf(
            Stop.RAILROAD, Stop.ELF, Stop.BOATLOAD, Stop.CODE, Stop.JAM,
            Stop.MATCHING, Stop.GIVING, Stop.JETPACK, Stop.TRADITIONS, Stop.EXPRESS,
            Stop.CANVAS, Stop.GUMBALL, Stop.SKI, Stop.SELFIE, Stop.LATLONG,
            Stop.BATTLE, Stop.SNOWBOX, Stop.BUILD, Stop.SNOWBALL, Stop.BOOK,
            Stop.BOOGIE, Stop.POSTCARD, Stop.PRESENT, Stop.DROP, Stop.DASH,
            Stop.SKETCH, Stop.MERCATOR, Stop.GLIDER, Stop.TRANSLATIONS, Stop.SEARCH,
            Stop.RACER
        )
    }

    private var date: LocalDate? = null
    private var playedToday = false
    private val history = mutableListOf<Stop>()
    val recent: List<Stop> get() = history.toList()

    init {
        recent.filter { it in activities }.forEach(::remember)
    }

    var featured: Stop? = null
        private set
    var play: Stop = initialPlay?.takeIf { it in activities && it !in history } ?: choose()
        private set

    fun update(day: LocalDate, played: Boolean) {
        if (date == day) {
            // A resume or clock tick must not reshuffle Play or undo a launch.
            if (featured == null || playedToday || !played) return
        }
        val firstUpdate = date == null
        date = day
        featured = if (day.month == Month.DECEMBER) december[day.dayOfMonth - 1] else null
        playedToday = played
        val pick = featured
        play = when {
            pick != null && !played -> pick
            firstUpdate && play != pick -> play
            else -> choose()
        }
    }

    /** Report a real launch from any entry point. True marks the day's pick as played. */
    fun launched(stop: Stop): Boolean {
        if (stop !in activities) return false
        remember(stop)
        val isPick = stop == featured
        if (isPick) playedToday = true
        play = featured?.takeUnless { playedToday } ?: choose()
        return isPick
    }

    private fun remember(stop: Stop) {
        history.remove(stop)
        history.add(stop)
        if (history.size > HISTORY_SIZE) history.removeAt(0)
    }

    private fun choose(): Stop {
        // Weight early menu entries as in updatePlayNextCards, excluding repeats before drawing.
        val eligible = activities.filterNot { it == featured || it in history }
        val x = random.nextDouble()
        return eligible[(x * x * x * x * eligible.size).toInt()]
    }
}
