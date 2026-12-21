/* Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.village

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class SnowTest {
    private val files = File("src/main/assets/snowball")
    private val rules = SnowRules.read(files.resolve("modes.txt").readLines())
    private fun game() = SnowGame(rules,true) { 42 }
    private fun SnowGame.tap(k: SnowKey) { key(k,true); key(k,false) }
    private fun SnowGame.start() {
        tap(SnowKey.OK)
        tap(SnowKey.OK)
        assertEquals(SnowMode.PLAY,mode)
    }

    @Test fun suggestedModeWaitsForConfirmationAndCanBeChanged() {
        val arena = SnowGame(rules, true, initialMode = 1) { 42 }
        assertEquals(SnowMode.SELECT, arena.mode)
        assertEquals(1, arena.index)
        assertNull(arena.match)
        arena.start()
        assertEquals(rules[1], arena.match?.rules)
        val quick = SnowGame(rules, true, initialMode = 1) { 42 }
        quick.tap(SnowKey.LEFT)
        quick.start()
        assertEquals(rules[0], quick.match?.rules)
        assertEquals(0, SnowGame(rules, true, initialMode = -1).index)
    }

    @Test fun bothLocalModesMatchTheWebConfiguration() {
        assertEquals(listOf(SnowRules(25,12,.1,32,32,300), SnowRules(100,25,.15,64,64,625)),rules)
        for (r in rules) {
            val m = SnowMatch(r,42) {}
            assertEquals(1+r.bots,m.elves.size)
            assertEquals(r.maximum/4,m.gifts.size)
            assertTrue(m.gifts.all { !it.shield && it.landing == 300 })
            val starts = m.gifts.map { it.tile } + m.elves.map { it.tile }
            assertEquals(starts.size,starts.toSet().size)
            assertTrue(starts.all(m.island::open))
            repeat(128) { m.advance() }
            assertEquals(1+r.bots,m.elves.size)
            m.advance()
            assertEquals(2+r.bots,m.elves.size)
            assertEquals(429,m.elves.last().landing)
        }
    }

    @Test fun hexesAndTreesMatchTheOriginalSeedStream() {
        for ((i,r) in rules.withIndex()) {
            val m = SnowIsland(r,42)
            assertEquals(listOf(778,3149)[i],m.initial)
            assertEquals(listOf(91,484)[i],m.tree.indices.count { m.tree[it] >= 0 && m.state[it] != 0 })
            assertTrue(m.state.any { it == SnowIsland.CLIFF })
            for (n in m.state.indices) assertEquals(n,m.at(m.x[n],m.y[n]))
            assertEquals(-1,m.at(-100f,-100f))
        }
    }

    @Test fun fixedPosesAndIndicesFitTheSingleSharedVertexBuffer() {
        val b = ByteBuffer.wrap(files.resolve("elf.bin").readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        val v = b.getShort(0).toInt()
        val n = b.getShort(2).toInt()
        assertTrue(v > 0 && n > 0 && n%3 == 0)
        repeat(n) { assertTrue(b.getShort(4+it*2).toInt() in 0 until v) }
        var offset = 4+2*n+4*v
        repeat(9) {
            val frames = b.getShort(offset).toInt()
            assertTrue(frames > 1)
            assertEquals(if (it == 0) 6 else 24,b.getShort(offset+2).toInt())
            offset += 4+frames*v*6
        }
        assertEquals(b.capacity(),offset)
        assertEquals(0,b.position())
    }

    @Test fun introAndParachutesCanBePausedWithoutStartingEarly() {
        val g = game()
        g.tap(SnowKey.RIGHT)
        g.tap(SnowKey.OK)
        assertEquals(100,g.match!!.remaining)
        repeat(100) { g.step() }
        g.pause()
        repeat(300) { g.step() }
        assertEquals(100,g.ticks)
        g.tap(SnowKey.BACK)
        repeat(199) { g.step() }
        assertEquals(SnowMode.INTRO,g.mode)
        g.step()
        assertEquals(SnowMode.PLAY,g.mode)
        g.tap(SnowKey.OK)
        assertTrue(g.match!!.shots.isEmpty())
        assertEquals(1,g.match!!.tick)
    }

    @Test fun pauseMenuTogglesSoundRestartsAndExitsTheSelectedMode() {
        val g = game()
        g.tap(SnowKey.LEFT)
        g.start()
        val old = g.match
        g.tap(SnowKey.BACK)
        g.tap(SnowKey.DOWN)
        g.tap(SnowKey.DOWN)
        g.tap(SnowKey.OK)
        assertFalse(g.muted)
        assertEquals(SnowMode.PAUSE,g.mode)
        g.tap(SnowKey.UP)
        g.tap(SnowKey.OK)
        assertNotSame(old,g.match)
        assertEquals(100,g.match!!.remaining)
        assertEquals(0,g.match!!.tick)
        g.tap(SnowKey.MENU)
        g.tap(SnowKey.UP)
        g.tap(SnowKey.OK)
        assertTrue(g.exit)
    }

    // Isolate input, pickup and collisions on level ice during the first landing.
    private fun landed(): SnowMatch {
        val m = SnowMatch(rules.first().copy(maximum=2,bots=0),7) {}
        repeat(300) { m.advance() }
        m.island.tree.fill(-1)
        m.island.state.fill(SnowIsland.ICE)
        return m
    }

    @Test fun tapBetweenFramesWalksOneTileAndKeepsTheThrowHeading() {
        val m = landed()
        val before = m.me.tile
        m.steer(1,0)
        m.stop()
        repeat(40) { m.advance() }
        assertEquals(-1,m.me.goal)
        assertEquals(m.island.x[before]+48,m.me.x,.01f)
        m.toss()
        assertEquals(1f,m.shots.single().dx,.01f)
        assertEquals(0f,m.shots.single().dy,.01f)
        repeat(41) { m.advance() }
        assertEquals(1,m.shots.size)
        m.advance()
        assertTrue(m.shots.isEmpty())
        assertEquals(m.me.x+256,m.bursts.last().x,.01f)
    }

    @Test fun heldArrowAlternatesStaggeredRowsAndReleaseEndsThePath() {
        val m = landed()
        val y = m.me.y
        val x = m.me.x
        m.steer(-1,0)
        repeat(50) { m.advance() }
        m.stop()
        repeat(28) { m.advance() }
        assertEquals(x-96,m.me.x,.01f)
        assertEquals(y,m.me.y,.01f)
        assertEquals(-1,m.me.goal)
    }

    @Test fun repeatIsNotAnExtraThrowAndPauseReleasesTheDpad() {
        val g = game()
        g.start()
        repeat(300) { g.step() }
        g.key(SnowKey.UP,true)
        g.key(SnowKey.OK,true)
        g.key(SnowKey.OK,true,1)
        val m = g.match!!
        assertEquals(1,m.shots.count { it.owner === m.me })
        g.pause()
        val position = m.me.y
        repeat(180) { g.step() }
        assertEquals(position,m.me.y,0f)
        assertEquals(300,m.tick)
        g.tap(SnowKey.BACK)
        repeat(48) { g.step() }
        assertEquals(-1,m.me.goal)
    }

    @Test fun bothAmmoSlotsHoldThreeAndTheSpareCannotStack() {
        val m = landed()
        repeat(3) { m.gifts.add(SnowGift(m.me.tile,false,m.tick)); m.advance() }
        assertTrue(m.me.reserve)
        assertEquals(3,m.me.ammo)
        repeat(7) { m.toss() }
        assertEquals(6,m.shots.count { it.big })
        assertFalse(m.shots.last().big)
        assertFalse(m.me.reserve)
        assertEquals(0,m.me.ammo)
    }

    @Test fun shieldRefreshAbsorbsAShotWithoutConsumingAmmo() {
        val m = landed()
        val elf = m.me
        elf.collect(false,m.tick)
        elf.collect(true,m.tick-30)
        m.gifts.add(SnowGift(elf.tile,true,m.tick))
        m.shots.add(SnowShot(SnowElf(2,elf.tile,0,m.island),1f,0f,256f,m.tick,false))
        m.advance()
        assertEquals(m.tick+180,elf.shield)
        assertEquals(3,elf.ammo)
        assertTrue(elf.alive)
        assertTrue(m.shots.isEmpty())
    }

    @Test fun lastLivingElfWinsAndCannotHitItself() {
        val m = landed()
        m.elves.removeAt(1)
        val opponent = SnowElf(1,m.me.tile+1,0,m.island)
        opponent.lastAim = m.tick
        m.elves.add(opponent)
        m.toss()
        var result: SnowMode? = null
        repeat(10) { if (result == null) result = m.advance() }
        assertTrue(m.me.alive)
        assertFalse(opponent.alive)
        assertEquals(1,m.score)
        assertEquals(SnowMode.WON,result)
    }

    @Test fun lossNeverAddsThePlayerOrLaterEliminationsToTheFinalScore() {
        val m = landed()
        m.shots.add(SnowShot(SnowElf(2,m.me.tile,0,m.island),1f,0f,256f,m.tick,false))
        m.advance()
        assertFalse(m.me.alive)
        assertEquals(1,m.iced)
        repeat(131) { assertNull(m.advance()) }
        assertEquals(SnowMode.LOST,m.advance())
        assertEquals(0,m.score)
    }

    @Test fun erodedTreesStopBlockingAndOnlyLandedElvesSink() {
        val m = SnowMatch(rules.first(),39) {}
        val i = m.me.tile
        val map = m.island
        map.tree[i] = 2
        assertTrue(map.blocked(map.x[i],map.y[i]+17,6f))
        map.state[i] = SnowIsland.SINK
        assertFalse(map.blocked(map.x[i],map.y[i]+17,6f))
        repeat(299) { m.advance() }
        assertTrue(m.me.alive)
        m.advance()
        assertTrue(m.me.sunk)
        assertFalse(m.me.alive)
    }

    @Test fun erosionShakesBeforeSinkingAndEventuallyRemovesAllIce() {
        for (r in rules) {
            val map = SnowIsland(r,5)
            val repeat = SnowIsland(r,5)
            var seen = false
            for (tick in 17..90000 step 17) {
                map.erode(tick)
                repeat.erode(tick)
                if (tick <= 400 && map.state.contains(SnowIsland.SHAKE)) seen = true
            }
            assertTrue(seen)
            assertArrayEquals(map.state,repeat.state)
            assertTrue(map.state.all { it == 0 || it == SnowIsland.SINK })
        }
    }

    @Test fun bothModesFinishAndTheResultMenuReturnsToModeSelection() {
        for (i in rules.indices) {
            val g = game()
            if (i == 1) g.tap(SnowKey.RIGHT)
            g.start()
            for (tick in 0..90000) {
                if (g.mode != SnowMode.PLAY) break
                g.step()
            }
            assertTrue(g.mode == SnowMode.WON || g.mode == SnowMode.LOST)
            val end = g.match!!.tick
            repeat(100) { g.step() }
            assertEquals(end,g.match!!.tick)
            g.tap(SnowKey.DOWN)
            g.tap(SnowKey.OK)
            assertEquals(SnowMode.SELECT,g.mode)
            assertEquals(i,g.index)
            g.tap(SnowKey.BACK)
            assertTrue(g.exit)
        }
    }

    @Test fun restoredArenaKeepsIceBotsShotsAndSpawnStreamInBothModes() {
        for (i in rules.indices) {
            val g = SnowGame(rules, false, i) { 42 }
            g.start()
            repeat(300) { g.step() }
            g.key(SnowKey.RIGHT, true)
            g.tap(SnowKey.OK)
            g.pause()
            g.tap(SnowKey.DOWN)
            g.tap(SnowKey.DOWN)
            g.tap(SnowKey.OK)
            val bytes = checkNotNull(g.save())
            assertTrue(bytes.size < 32 * 1024)
            val restored = checkNotNull(SnowGame.restore(bytes, rules))
            assertEquals(SnowMode.PAUSE, restored.mode)
            assertEquals(2, restored.choice)
            assertTrue(restored.muted)
            repeat(100) { restored.step() }
            assertArrayEquals(bytes, restored.save())
            val before = g.match!!
            val after = restored.match!!
            assertArrayEquals(before.island.state, after.island.state)
            assertArrayEquals(before.island.changed, after.island.changed)
            assertSame(after.me, after.shots.last().owner)
            g.tap(SnowKey.BACK)
            restored.tap(SnowKey.BACK)
            repeat(4) {
                repeat(100) { g.step(); restored.step() }
                assertArrayEquals(g.save(), restored.save())
            }
        }
    }

    @Test fun interruptedIntroAndFinalScoreAreDistinctFromNewRounds() {
        val g = game()
        g.tap(SnowKey.RIGHT)
        val select = checkNotNull(SnowGame.restore(g.save(), rules))
        assertEquals(SnowMode.SELECT, select.mode)
        assertEquals(1, select.index)
        g.tap(SnowKey.OK)
        repeat(180) { g.step() }
        val restored = checkNotNull(SnowGame.restore(g.save(), rules))
        assertEquals(SnowMode.PAUSE, restored.mode)
        restored.tap(SnowKey.OK)
        assertEquals(SnowMode.INTRO, restored.mode)
        repeat(120) { restored.step() }
        assertEquals(SnowMode.PLAY, restored.mode)
        for (frame in 0..90000) {
            if (restored.mode != SnowMode.PLAY) break
            restored.step()
        }
        restored.tap(SnowKey.DOWN)
        val result = checkNotNull(SnowGame.restore(restored.save(), rules))
        assertTrue(result.mode == SnowMode.WON || result.mode == SnowMode.LOST)
        assertEquals(1, result.choice)
        assertEquals(restored.match!!.score, result.match!!.score)
        assertArrayEquals(restored.save(), result.save())
    }
}
