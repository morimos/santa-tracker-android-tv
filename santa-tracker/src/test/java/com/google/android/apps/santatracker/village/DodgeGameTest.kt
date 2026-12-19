/* Google Santa Tracker Snow Dodgeball, Copyright 2025 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class DodgeGameTest {
    private val sounds = mutableListOf<DodgeCue>()
    private fun start(seed: Int = 744) = DodgeGame(false,seed,sounds::add).apply { key(DodgeKey.OK) }
    private fun DodgeGame.frames(n: Int = 1) = advance(n / 60.0)
    private fun DodgeGame.stationary() {
        for (elf in elves) {
            elf.seek = 2000
            elf.wander = 2000
            elf.tx = elf.x
            elf.ty = elf.y
            elf.dodge = 1000
        }
    }

    private fun DodgeGame.hit(victim: Int) {
        val e = elves[victim]
        balls.add(DodgeBall(e.x,e.y,from = if (victim < 3) 4 else 1))
        frames()
    }

    @Test fun tutorialAndInitialCourt() {
        val game = DodgeGame(true)
        game.key(DodgeKey.RIGHT)
        game.advance(20.0)
        assertEquals(DodgePhase.INTRO,game.phase)
        game.key(DodgeKey.BACK)
        assertEquals(DodgePhase.EXIT,game.phase)
        val match = start()
        assertTrue(match.active)
        assertEquals(1,match.level)
        assertEquals(3,match.elves.count { it.opponent })
        assertEquals(3,match.elves.count { !it.opponent })
        assertEquals(listOf(200f,400f,600f,800f,1000f),match.balls.map { it.x })
        assertTrue(match.balls.all { it.y == 450f })
    }

    @Test fun arrowsFollowCurrentScreenOrderAndRememberBothTeams() {
        val game = start()
        game.elves[0].x = 940f
        game.key(DodgeKey.RIGHT)
        assertEquals(2,game.selected)
        game.key(DodgeKey.RIGHT)
        assertEquals(0,game.selected)
        game.key(DodgeKey.DOWN)
        game.key(DodgeKey.LEFT)
        assertEquals(3,game.selected)
        game.key(DodgeKey.UP)
        assertEquals(0,game.selected)
        game.key(DodgeKey.DOWN)
        game.frames(200)
        assertEquals(3,game.selected)
    }

    @Test fun dodgeIsInstantBoundedAndLocksOnlyTheChosenElf() {
        val game = start()
        val elf = game.elves[4]
        elf.tx = 900f
        game.key(DodgeKey.DOWN)
        game.key(DodgeKey.OK)
        assertEquals(670f,elf.x)
        assertEquals(0,game.elves[3].dodge)
        game.key(DodgeKey.OK)
        assertEquals(670f,elf.x)
        assertTrue(game.blocked > 0)
        game.frames(11)
        assertEquals(670f,elf.x)
        game.frames(19)
        assertEquals(0,elf.dodge)
        elf.x = 1160f
        elf.tx = 1170f
        game.key(DodgeKey.OK)
        assertEquals(1170f,elf.x)
    }

    @Test fun throwNeedsAReadyElfAndSnapshotsTheTargetWithoutHoming() {
        val game = start()
        game.key(DodgeKey.OK)
        assertEquals(0,game.thrown)
        assertTrue(game.blocked > 0)
        game.elves[4].holding = true
        game.key(DodgeKey.OK)
        assertEquals(listOf(DodgeCue.THROW),sounds)
        assertEquals(1,game.thrown)
        assertEquals(0,game.ammo)
        val b = game.balls.single { it.flying }
        assertEquals(4,b.from)
        assertEquals(0f,b.vx,.001f)
        assertEquals(-500f,b.vy,.001f)
        game.elves[1].x = 1100f
        game.stationary()
        game.frames(90)
        assertFalse(game.balls.any { it.flying })
        assertEquals(0,game.hits)
        assertEquals(0,game.accuracy)
    }

    @Test fun impactDropsTheHeldBallAndNeverDamagesAllies() {
        val game = start()
        game.stationary()
        val e = game.elves[1]
        e.holding = true
        e.delay = 90
        game.balls.add(DodgeBall(e.x,e.y,from = 0))
        game.frames()
        assertEquals(0,game.hits)
        assertTrue(e.holding)
        game.hit(1)
        assertEquals(1,game.hits)
        assertEquals(0,game.taken)
        assertFalse(e.holding)
        assertEquals(e.y + 110f,game.balls.single { it.dropped }.y)
        assertEquals(listOf(DodgeCue.HIT),sounds)
    }

    @Test fun pickupRadiiDifferAndOnlyOneBallIsTaken() {
        val game = start()
        game.stationary()
        game.balls.clear()
        game.balls.add(DodgeBall(500f,405f))
        game.balls.add(DodgeBall(500f,495f))
        game.balls.add(DodgeBall(600f,535f,dropped = true))
        repeat(2) { game.balls.add(DodgeBall(700f,540f)) }
        game.frames()
        assertTrue(game.elves[0].holding)
        assertFalse(game.elves[3].holding)
        assertTrue(game.elves[4].holding)
        assertTrue(game.elves[5].holding)
        assertEquals(2,game.balls.size)
    }

    @Test fun vacantSpawnRefillsAfterFourSecondsWithoutDuplicates() {
        val game = start()
        game.stationary()
        game.balls.removeAt(0)
        game.frames()
        game.frames(239)
        assertEquals(4,game.balls.size)
        game.frames()
        assertEquals(5,game.balls.size)
        game.frames(241)
        assertEquals(5,game.balls.size)
    }

    @Test fun opponentsThrowAtNearestWithWebDelay() {
        val game = start()
        val enemy = game.elves[1]
        game.balls.add(DodgeBall(enemy.x,enemy.y))
        game.frames()
        assertTrue(enemy.holding)
        assertEquals(90,enemy.delay)
        game.frames(89)
        assertTrue(enemy.holding)
        game.frames()
        assertFalse(enemy.holding)
        assertTrue(game.balls.any { it.from == 1 })
        assertEquals(0,game.thrown)
    }

    @Test fun fullThreeLevelCampaignResetsCountersAndStartsAgain() {
        val game = start()
        for (level in 1..3) {
            game.stationary()
            assertEquals(level,game.level)
            assertEquals(0,game.hits)
            assertEquals(0,game.thrown)
            assertEquals(0,game.taken)
            assertEquals(0,game.accuracy)
            game.hit(4)
            repeat(5) {
                game.elves[4].holding = true
                game.key(DodgeKey.OK)
                game.frames(40)
            }
            assertEquals(DodgePhase.RESULT,game.phase)
            assertTrue(game.won)
            assertEquals(1,game.taken)
            assertEquals(5,game.thrown)
            assertEquals(100,game.accuracy)
            assertEquals(level < 3,game.nextLevel)
            game.key(DodgeKey.OK)
        }
        assertEquals(1,game.level)
        assertTrue(game.active)
    }

    @Test fun fifthHitAgainstOurTeamEndsMatchEvenOnSimultaneousKnockout() {
        val game = start()
        game.stationary()
        repeat(4) { game.hit(4); game.hit(1) }
        game.balls.add(DodgeBall(600f,300f,from = 4))
        game.hit(4)
        assertEquals(5,game.hits)
        assertEquals(5,game.taken)
        assertFalse(game.won)
        assertEquals(DodgePhase.RESULT,game.phase)
        game.key(DodgeKey.DOWN)
        game.key(DodgeKey.OK)
        assertEquals(DodgePhase.EXIT,game.phase)
    }

    @Test fun pauseResumeMuteRestartAndExitAreRemoteOnly() {
        val game = start()
        game.frames(72)
        game.key(DodgeKey.BACK)
        assertEquals(DodgePhase.PAUSE,game.phase)
        val frozen = game.save()
        game.frames(500)
        assertArrayEquals(frozen,game.save())
        game.key(DodgeKey.OK)
        assertTrue(game.active)
        game.key(DodgeKey.MENU)
        repeat(2) { game.key(DodgeKey.DOWN) }
        game.key(DodgeKey.OK)
        assertTrue(game.muted)
        game.key(DodgeKey.UP)
        game.key(DodgeKey.OK)
        assertEquals(0,game.ammo)
        assertTrue(game.active)
        sounds.clear()
        game.elves[4].holding = true
        game.key(DodgeKey.OK)
        assertTrue(sounds.isEmpty())
        game.pause()
        game.key(DodgeKey.UP)
        game.key(DodgeKey.OK)
        assertEquals(DodgePhase.EXIT,game.phase)
    }

    @Test fun recreationPausesAndRestoresTargetsTimersAndFlightsExactly() {
        val original = start()
        original.frames(83)
        original.key(DodgeKey.RIGHT)
        original.elves[5].holding = true
        original.key(DodgeKey.OK)
        original.key(DodgeKey.DOWN)
        original.key(DodgeKey.OK)
        val restored = DodgeGame(true)
        restored.restore(original.save())
        assertEquals(DodgePhase.PAUSE,restored.phase)
        restored.key(DodgeKey.BACK)
        assertArrayEquals(original.save(),restored.save())
        repeat(12) {
            original.frames(44)
            restored.frames(44)
            assertArrayEquals(original.save(),restored.save())
        }
    }

    @Test fun remoteOnlyCampaignCanWinAllThreeRoundsAgainstMovingOpponents() {
        // A reproducible complete playthrough, without placing elves, balls or hits.
        val game = DodgeGame(true,14)
        for (round in 1..3) {
            game.key(DodgeKey.OK)
            assertEquals(round,game.level)
            var remaining = 900
            while (game.active && remaining-- > 0) {
                if (game.ammo > 0) game.key(DodgeKey.OK)
                game.advance(.25)
                game.advance(.15)
            }
            assertEquals(DodgePhase.RESULT,game.phase)
            assertTrue(game.won)
            assertTrue(game.thrown >= 5)
            assertTrue(game.accuracy in 1..100)
            assertTrue(game.taken < 5)
        }
    }

    @Test fun realAiRespectsTerritoryAndCanFinishWithoutInput() {
        val game = start()
        repeat(180) {
            game.advance(1.0)
            assertTrue(game.elves.all {
                it.x in 30f..1170f && if (it.opponent) it.y in 30f..410f else it.y in 450f..870f
            })
            assertTrue(game.balls.all { abs(it.vx) <= 500.01f && abs(it.vy) <= 500.01f })
        }
        assertEquals(5,game.taken)
        assertEquals(DodgePhase.RESULT,game.phase)
        assertFalse(game.won)
    }
}
