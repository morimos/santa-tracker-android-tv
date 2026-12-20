/* Google Santa Tracker Matching, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.village.MatchingKey.*
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class MatchingGameTest {
    private val boards = File("src/main/assets/matching/levels.tsv").readLines().map(::MatchingLevel)
    private val sounds = mutableListOf<MatchingCue>()
    private fun start(seed: Int = 1) = MatchingGame(boards,false,seed,sounds::add).apply { key(OK) }

    /** Exercise the same remote navigation players use, including sparse rows late in a round. */
    private fun MatchingGame.visit(door: Int) {
        if (door / 6 != cursor / 6) key(if (door < 6) UP else DOWN)
        repeat(5) {
            if (cursor != door) key(if (door < cursor) LEFT else RIGHT)
        }
        assertEquals(door,cursor)
    }

    private fun MatchingGame.miss() {
        key(OK)
        visit(cards.indices.first { cards[it] >= 0 && cards[it] != cards[first] })
        key(OK)
    }

    private fun MatchingGame.solve() {
        val pairs = cards.indices.filter { cards[it] >= 0 }.groupBy { cards[it] }.values
        for (pair in pairs) {
            assertEquals(2,pair.size)
            for (door in pair) {
                visit(door)
                key(OK)
            }
            assertTrue(pair.all { solved[it] })
        }
    }

    @Test fun startWaitsForOkAndIgnoresInactiveDoors() {
        val game = MatchingGame(boards,true)
        game.advance(50_000)
        assertEquals(30,game.seconds)
        assertEquals(MatchingPhase.INTRO,game.phase)
        game.key(BACK)
        assertEquals(MatchingPhase.EXIT,game.phase)
        val g = start()
        g.key(LEFT)
        g.key(UP)
        assertEquals(2,g.cursor)
        g.key(DOWN)
        g.key(RIGHT)
        assertEquals(9,g.cursor)
        g.key(OK)
        g.advance(400)
        assertEquals(400,g.slide[9])
        g.key(OK)
        assertEquals(-1,g.first)
        g.advance(400)
        assertEquals(0,g.slide[9])
        assertEquals(0,g.score)
    }

    @Test fun wrongPairClosesAt400msAndDoesNotRetireANewSelection() {
        val g = start()
        g.miss()
        val a = g.first
        val b = g.second
        g.advance(399)
        assertEquals(a,g.first)
        assertEquals(b,g.second)
        g.advance(1)
        assertEquals(-1,g.first)
        assertEquals(-1,g.second)
        assertEquals(0,g.score)
        assertEquals(1,sounds.count { it == MatchingCue.MISS })
        g.miss()
        g.advance(150)
        val next = g.cards.indices.first { g.cards[it] >= 0 && it != g.first && it != g.second }
        g.visit(next)
        g.key(OK)
        g.advance(300)
        assertEquals(next,g.first)
        assertEquals(-1,g.second)
        assertEquals(300,g.slide[next])
    }

    @Test fun everyLayoutContainsExactlyTwoCopiesOfEachSelectedPicture() {
        assertEquals(listOf(4,6,8,10,12,12,12,12,12,12),boards.map { it.doors.size })
        assertEquals(listOf(2,3,8,9),boards.first().doors)
        assertEquals(setOf("random"),boards.last().patterns.keys)
        for (board in boards) {
            assertEquals(board.doors.size,board.doors.distinct().size)
            for ((name,pattern) in board.patterns) {
                if (name != "random") assertEquals(board.doors.indices.map { it / 2 },pattern.sorted())
            }
        }
    }

    @Test fun allTenBoardsReachableUsingOnlyTheRemoteWithCarriedTimeAndScore() {
        repeat(32) { seed ->
            val g = start(seed)
            var previous = ""
            var time = 30_000
            var points = 0
            for (level in 1..10) {
                assertEquals(level,g.level)
                assertEquals(time,g.remaining)
                assertEquals(boards[level-1].doors,g.cards.indices.filter { g.cards[it] >= 0 })
                if (g.pattern != "random") assertNotEquals(previous,g.pattern)
                previous = g.pattern
                g.solve()
                points += minOf(6,level+1) * (50 + 5 * (level - 1))
                if (level < 10) {
                    points += ((500 + 50 * (level - 1)) * time + 29_999) / 30_000
                    g.advance(1750)
                    time += maxOf(15,30-level*5) * 1000 - 1750
                }
                assertEquals(points,g.score)
            }
            assertTrue(g.remaining > 120_000)
            assertTrue(g.won)
            assertEquals(MatchingPhase.RESULT,g.phase)
            g.key(OK)
            assertEquals(1,g.level)
            assertEquals(0,g.score)
            assertEquals(30_000,g.remaining)
            assertFalse(g.solved.any { it })
        }
    }

    @Test fun pauseAndRecreationPreserveMismatchAndCountdown() {
        val g = start()
        g.miss()
        g.advance(201)
        val restored = start(99)
        restored.restore(g.save())
        assertEquals(MatchingPhase.PAUSE,restored.phase)
        assertArrayEquals(g.cards,restored.cards)
        assertArrayEquals(g.slide,restored.slide)
        assertEquals(g.cursor,restored.cursor)
        restored.advance(50_000)
        assertEquals(g.remaining,restored.remaining)
        restored.key(DOWN)
        restored.key(DOWN)
        restored.key(OK)
        assertTrue(restored.muted)
        restored.key(BACK)
        restored.advance(198)
        assertEquals(g.second,restored.second)
        restored.advance(1)
        assertEquals(-1,restored.second)
        restored.advance(29_600)
        assertEquals(MatchingPhase.RESULT,restored.phase)
        assertFalse(restored.won)
        restored.key(DOWN)
        restored.key(OK)
        assertEquals(MatchingPhase.EXIT,restored.phase)
    }

    @Test fun transitionIsPausableAndCannotDoubleAwardTheBonus() {
        val g = start()
        g.advance(1025)
        g.solve()
        assertEquals(100+483,g.score)
        g.advance(499)
        g.key(OK)
        g.key(BACK)
        g.advance(2500)
        assertEquals(1,g.level)
        g.key(BACK)
        g.advance(1)
        assertEquals(2,g.level)
        assertEquals(53_475,g.remaining)
        g.advance(1250)
        assertEquals(1,sounds.count { it == MatchingCue.LEVEL })
        assertEquals(1,sounds.count { it == MatchingCue.COVER })
        assertEquals(1,sounds.count { it == MatchingCue.REVEAL })
        assertEquals(583,g.score)
    }

    @Test fun assetsAndSharedTracksAreBundledOffline() {
        for (file in listOf("house.webp","sprite-doors.webp","cloud.min.webp","mountains.webp",
            "trees-left.png","trees-right.png")) {
            assertTrue(file,File("src/main/assets/matching/" + file).length() > 0)
        }
        for (name in listOf("matching_open1","matching_open2","matching_open3","matching_close",
            "matching_match","battle_miss","gum_level","gum_open","gum_close","rail_game","rail_hurry","rail_end")) {
            assertTrue(name,File("src/main/res/raw/" + name + ".ogg").length() > 0)
        }
    }
}
