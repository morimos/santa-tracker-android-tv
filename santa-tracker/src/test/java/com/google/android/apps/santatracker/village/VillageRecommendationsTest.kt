// SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import java.time.LocalDate
import kotlin.math.pow
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class VillageRecommendationsTest {
    private val december = LocalDate.of(2026, 12, 1)
    private val games = villageSections.flatMap { it.cards }.filterNot { it in films }

    @Test fun everyDecemberDateHasItsOwnPlayablePick() {
        val model = VillageRecommendations(Random(1))
        val calendar = (1..31).map { day ->
            model.update(december.withDayOfMonth(day), played = false)
            assertEquals(model.featured, model.play)
            assertTrue(model.play in games)
            model.play
        }
        assertEquals(31, calendar.distinct().size)
        assertEquals(Stop.BOOK, calendar[19])
        assertTrue(calendar.containsAll(playroomCards))
        model.update(december.plusMonths(1), played = false)
        assertNull(model.featured)
        assertTrue(model.play in games)
    }

    @Test fun onlyLaunchingTheDailyActivityReleasesPlayForOtherGames() {
        val day = december.withDayOfMonth(20)
        val model = VillageRecommendations(Random(2))
        model.update(day, played = false)
        assertFalse(model.launched(Stop.SELFIE))
        assertEquals(Stop.BOOK, model.play)
        assertTrue(model.launched(Stop.BOOK))
        val next = model.play
        assertNotEquals(Stop.BOOK, next)
        repeat(5) {
            model.update(day, played = it % 2 == 0)
            assertEquals(Stop.BOOK, model.featured)
            assertEquals(next, model.play)
        }
        model.update(day.plusYears(1), played = false)
        assertEquals(Stop.BOOK, model.play)
    }

    @Test fun restoredPlayAndHistorySurviveRecreationWithoutRestoringInvalidTargets() {
        val model = VillageRecommendations(Random(3))
        model.update(december, played = false)
        assertTrue(model.launched(model.play))
        val restored = VillageRecommendations(Random(4), model.recent, model.play)
        restored.update(december, played = true)
        assertEquals(model.play, restored.play)
        assertEquals(model.recent, restored.recent)

        for (invalid in listOf(Stop.MENU, Stop.LIGHT, model.recent.last())) {
            val fresh = VillageRecommendations(Random(5), model.recent, invalid)
            fresh.update(december, played = true)
            assertTrue(fresh.play in games)
            assertNotEquals(fresh.featured, fresh.play)
        }
    }

    @Test fun nonGameActionsNeverChangeTheChoiceOrHistory() {
        val model = VillageRecommendations(Random(6))
        val day = december.minusDays(1)
        model.update(day, played = false)
        assertNull(model.featured)
        val next = model.play
        for (action in Stop.entries - games.toSet()) {
            assertFalse(model.launched(action))
            model.update(day, played = false)
            assertEquals(next, model.play)
            assertTrue(model.recent.isEmpty())
        }
    }

    @Test fun recentDistinctGamesAreExcludedEvenAfterALongSession() {
        val model = VillageRecommendations(Random(7), listOf(Stop.CODE, Stop.LOG, Stop.SKI, Stop.CODE))
        assertEquals(listOf(Stop.SKI, Stop.CODE), model.recent)
        model.update(december, played = true)
        repeat(300) {
            val stop = model.play
            assertTrue(stop in games)
            assertFalse(stop in model.recent)
            assertNotEquals(model.featured, stop)
            assertFalse(model.launched(stop))
            assertEquals(stop, model.recent.last())
            assertTrue(model.recent.size <= 5)
        }
    }

    @Test fun webWeightingCanReachEveryActivityIncludingThePlayroom() {
        val order = VillageMenuGrid().tiles.map { it.stop }.filterNot { it in films }
        assertEquals(33, order.size)
        assertEquals(games.toSet(), order.toSet())
        for (index in order.indices) {
            // Sample the middle of every interval after the Web's fourth-power bias.
            val sample = ((index + 0.5) / order.size).pow(0.25)
            val random = object : Random() {
                override fun nextBits(bitCount: Int): Int = error("Expected a double")
                override fun nextDouble(): Double = sample
            }
            val model = VillageRecommendations(random)
            model.update(december.minusDays(1), played = false)
            assertEquals(order[index], model.play)
        }
    }

    @Test fun hiddenPickIsNotNavigable() {
        val model = VillageModel()
        org.junit.Assert.assertEquals(Stop.PLAY, model.move(Way.RIGHT, showPick = false))
        org.junit.Assert.assertEquals(Stop.PICK, model.move(Way.RIGHT, showPick = true))
    }
}
