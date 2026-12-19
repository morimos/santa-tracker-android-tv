/* Google Santa Tracker Wrap Battle, Copyright 2016 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC. Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class BattleGameTest {
    private val dir = File("src/main/assets/battle")
    private val songs = BattleSong.read(dir.resolve("levels.txt").inputStream())
    private val events = mutableListOf<BattleCue>()
    private val game = BattleGame(songs,false,events::add)
    private fun BattleGame.tap(k: BattleKey) { key(k); key(k,false) }
    private fun BattleGame.beat(n: Double) = advanceTo(n*song.beatMs)

    @Test fun allWebChartsAndOriginalPosesAreBundled() {
        assertEquals(listOf(80,87,110,140),songs.map { it.bpm })
        assertEquals(listOf(68,108,76,89),songs.map { it.notes.size })
        assertEquals(listOf(0,0,5,10),songs.map { it.notes.count(BattleNote::pair) })
        assertEquals(31,songs.sumOf { it.notes.count { n -> n.duration > 0 } })
        val poses = dir.resolve("poses.txt").readLines()
        assertEquals(18,poses.size)
        poses.forEach {
            val name = it.substringBefore(' ')
            assertTrue(dir.resolve("$name.webp").length() > 0)
        }
    }

    @Test fun allFourWebTracksCanBeFinishedWithOnlyOneRemoteKeyAtATime() {
        game.tap(BattleKey.OK)
        for ((i,song) in songs.withIndex()) {
            assertEquals(i,game.round)
            for (note in song.notes.distinctBy { it.beat }) {
                game.beat(note.beat)
                val key = if (note.pair) BattleKey.OK else BattleKey.values().first { it.bit == note.mask }
                game.key(key)
                game.beat(note.beat+note.duration)
                game.key(key,false)
                assertEquals(BattleHit.PERFECT,game.feedback)
            }
            assertTrue(song.notes.indices.all { game.status(it) == 1 })
            game.beat(song.changeAt)
        }
        assertTrue(game.won)
        assertEquals(BattlePhase.RESULT,game.phase)
        assertTrue(game.score >= 341*100)
        assertTrue(BattleCue.MEGA_IN in events && BattleCue.WRAP in events)
        assertEquals(3,events.count { it == BattleCue.TRANSITION })
        game.tap(BattleKey.OK)
        assertEquals(0,game.round)
        assertEquals(0,game.score)
    }

    @Test fun pairsAcceptOkOrBothDirectionsButNotOneAndOkCannotHitSingles() {
        val notes = listOf(BattleNote(1.0,9,0.0,-1,false),BattleNote(2.0,5,0.0,-1,false),
            BattleNote(3.0,4,0.0,-1,false))
        val g = BattleGame(listOf(BattleSong(140,5,notes)),true)
        g.tap(BattleKey.OK)
        g.beat(1.0)
        g.key(BattleKey.LEFT)
        assertEquals(0,g.status(0))
        g.tap(BattleKey.RIGHT)
        g.key(BattleKey.LEFT,false)
        assertEquals(1,g.status(0))
        g.beat(2.0)
        g.tap(BattleKey.OK)
        assertEquals(1,g.status(1))
        g.beat(3.0)
        g.tap(BattleKey.OK)
        assertEquals(0,g.status(2))
    }

    @Test fun holdScoringIsIndependentOfRefreshRateAndStopsUponRelease() {
        fun score(step: Double): Int {
            val note = BattleNote(1.0,1,2.0,-1,false)
            val g = BattleGame(listOf(BattleSong(120,4,listOf(note))),false)
            g.tap(BattleKey.OK)
            g.beat(1.0)
            g.key(BattleKey.LEFT)
            while (g.elapsed < 1250) g.advanceTo(minOf(1250.0,g.elapsed+step))
            g.key(BattleKey.LEFT,false)
            val score = g.score
            g.beat(3.0)
            assertEquals(score,g.score)
            return score
        }
        assertTrue(score(15.0)>140)
        assertEquals(score(8.0),score(53.0))
    }

    @Test fun sixConsecutiveMissesEndPlayAndBackExits() {
        game.tap(BattleKey.OK)
        game.beat(10.0)
        assertEquals(5,game.misses)
        assertEquals(BattlePhase.PLAY,game.phase)
        game.beat(12.0)
        assertEquals(6,game.misses)
        assertEquals(BattlePhase.RESULT,game.phase)
        assertFalse(game.won)
        game.tap(BattleKey.BACK)
        assertEquals(BattlePhase.EXIT,game.phase)
    }

    @Test fun pauseRestoreResumeRestartMuteAndExit() {
        game.tap(BattleKey.OK)
        game.beat(4.0)
        game.tap(BattleKey.UP)
        val g = BattleGame(songs,false)
        g.restore(game.save())
        g.beat(6.0)
        assertEquals(4.0,g.beat,1e-6)
        assertEquals(100,g.score)
        assertEquals(BattlePhase.PAUSE,g.phase)
        g.tap(BattleKey.DOWN)
        g.tap(BattleKey.DOWN)
        g.tap(BattleKey.OK)
        assertTrue(g.muted)
        g.tap(BattleKey.BACK)
        g.beat(6.0)
        g.tap(BattleKey.RIGHT)
        assertEquals(200,g.score)
        g.tap(BattleKey.BACK)
        g.tap(BattleKey.DOWN)
        g.tap(BattleKey.OK)
        assertEquals(0,g.score)
        assertTrue(g.muted)
        g.pause()
        g.tap(BattleKey.UP)
        g.tap(BattleKey.OK)
        assertEquals(BattlePhase.EXIT,g.phase)
    }
}
