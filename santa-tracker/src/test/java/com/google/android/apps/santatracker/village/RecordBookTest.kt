// SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import org.junit.Assert.*
import org.junit.Test

class RecordBookTest {
    @Test fun onlyScoredGamesHaveBoards() {
        val boards = Stop.entries.flatMap(RecordBoard::forGame)
        assertEquals(21, RecordBoard.games.distinct().size)
        assertEquals(29, boards.size)
        assertEquals(boards.size, boards.map { it.key }.distinct().size)
        assertTrue(RecordBoard.forGame(Stop.SELFIE).isEmpty())
        assertTrue(RecordBoard.forGame(Stop.PENGUIN).isEmpty())
    }

    @Test fun duplicateFramesAndRestoredResultsAreNotNewRuns() {
        val saved = mutableListOf<Int>()
        val observer = RoundObserver(Stop.MATCHING, true, {}, { scores -> saved += scores.map { it.value } })
        observer.finishRound(50)
        observer.playing()
        observer.playing()
        assertTrue(saved.isEmpty())
        repeat(30) { observer.finishRound(120) }
        observer.playing()
        observer.finishRound(0)
        observer.playing()
        observer.finishRound(120)
        assertEquals(listOf(120,120), saved)
    }

    @Test fun duelsAndMapsStaySeparate() {
        val saved = mutableListOf<RoundScore>()
        val duel = RoundObserver(Stop.BUILD, false, {}, { saved += it })
        duel.finishRound(0, 1, opponent = 7)
        assertEquals(RoundScore(RecordBoard(Stop.BUILD, 1), 7, 2), saved.single())
        duel.playing()
        duel.finishRound(12)
        assertNotEquals(saved.first().board.key, saved.last().board.key)
        val maps = RecordBoard.forGame(Stop.SEARCH)
        assertEquals(4, maps.size)
        assertTrue(maps.all { it.better(200, 300) })
    }

    @Test fun pointsAndTimeCanImproveIndependently() {
        val saved = mutableListOf<RoundScore>()
        RoundObserver(Stop.DASH, false, {}, { saved += it }).finishRound(500, timeMs = 80251)
        assertEquals(2, saved.size)
        assertTrue(saved.first().board.better(500, 300))
        assertFalse(saved.last().board.better(80251, 68000))
        assertEquals("1:20.251", saved.last().board.format(80251))
        assertFalse(saved.first().board.better(500, 500))
        assertFalse(saved.last().board.better(80251, 80251))
    }

    @Test fun onlyRecognisedLevelsAndPositiveResultsCount() {
        val saved = mutableListOf<RoundScore>()
        val dodge = RoundObserver(Stop.DODGE, false, {}, { saved += it })
        dodge.finishRound(100, 4)
        dodge.finishRound(70, 2)
        assertEquals("70%", saved.single().board.format(70))
        assertEquals("3/4", RecordBoard(Stop.SKETCH).format(3))
    }

    @Test fun detailsOrMapSelectionHideTheBadgeButDoNotRearmTheResult() {
        var count = 0
        val round = RoundObserver(Stop.SEARCH, false, {}, { count++ })
        round.sample { playing(2) }
        round.sample { finishRound(1000, 2) }
        assertTrue(round.atResult)
        round.sample { }
        assertFalse(round.atResult)
        round.sample { finishRound(1000, 2) }
        assertEquals(1, count)
        round.sample { playing(2) }
        round.sample { finishRound(1000, 2) }
        assertEquals(2, count)
    }
}
