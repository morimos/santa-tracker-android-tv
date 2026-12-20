/* Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.village

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class BoltGameTest {
    private val levels = BoltLevel.read(File("src/main/assets/bolt/levels.txt").inputStream())
    private val remote = -1
    private val pad = 17
    private val cues = mutableListOf<BoltCue>()
    private fun BoltGame.ok(id: Int = remote) = key(id,BoltKey.OK)
    @Test fun suggestedDuelStillRequiresTwoDevicesAndCanBeChangedToSolo() {
        val g = BoltGame(levels, true, initialDuel = true)
        assertEquals(BoltPhase.SELECT, g.phase)
        assertTrue(g.two)
        g.ok()
        g.ok()
        assertEquals(BoltPhase.JOIN, g.phase)
        assertEquals(1, g.missing)
        g.ok(pad)
        assertEquals(BoltPhase.HELP, g.phase)
        g.key(remote, BoltKey.BACK)
        g.key(remote, BoltKey.LEFT)
        g.ok()
        assertEquals(BoltPhase.HELP, g.phase)
        val restored = BoltGame(levels, true, initialDuel = true)
        restored.restore(g.save())
        assertFalse(restored.two)
        assertEquals(BoltPhase.HELP, restored.phase)
    }

    private fun start(two: Boolean = false, first: Int = 0): BoltGame {
        val game = BoltGame(levels.drop(first),true,cues::add)
        if (two) game.key(remote,BoltKey.RIGHT)
        game.ok()
        if (two) game.ok(pad)
        assertEquals(BoltPhase.HELP,game.phase)
        game.ok()
        assertEquals(BoltPhase.READY,game.phase)
        game.ok()
        assertEquals(BoltPhase.PLAY,game.phase)
        return game
    }

    private fun BoltGame.at(rect: BoltRect, id: Int = remote) {
        val elf = elves[if (id == remote) 0 else 1]
        // Approach stacks of boxes from the aisle. Above a lower box is another player's box.
        if (rect.x == 0f || rect.x + rect.w == 28f) {
            elf.x = if (rect.x == 0f) rect.w - .15f else rect.x - .85f
            elf.y = rect.y + (rect.h-1)/2
        } else {
            elf.x = rect.x + (rect.w-1)/2
            elf.y = if (rect.y > 0) rect.y - .85f else rect.y + rect.h - .15f
        }
        ok(id)
    }

    @Test fun kitchenOpensAllTenOriginalRounds() {
        assertEquals(Stop.BUILD,kitchenCards.last())
        assertEquals("car car car teddy car rocket teddy robot rocket rocket",levels.joinToString(" ") { it.toy })
        assertEquals(listOf(1,2,3,3,3,2,3,2,1,1),levels.map { it.capacity })
        assertEquals(listOf(60,60,90,90,60,60,60,90,90,60),levels.map { it.seconds })
        for (level in levels) {
            assertEquals(25,level.hurry)
            assertEquals((1..level.parts).toSet(),level.tables.map { it.part }.toSet())
            for (p in 0..1) assertEquals(level.capacity,level.boxes.count { it.owner == p })
            for (table in level.tables) {
                val side = if (table.area.w == 2f) "side" else "front"
                val art = File("src/main/assets/bolt/tables")
                assertTrue(art.resolve("table0"+table.style+"_"+side+".png").isFile)
                assertTrue(art.resolve("toys/$side/"+level.toy+"/"+table.part+".png").isFile)
            }
        }
    }

    @Test fun singlePlayerCanFillEveryBoxAndPlayAgain() {
        val game = start()
        for ((i,level) in levels.withIndex()) {
            assertEquals(level,game.level)
            assertEquals(level.capacity,game.boxes.size)
            for (box in game.boxes) {
                assertFalse(game.isClosed(box))
                game.at(level.tables.first().area)
                game.at(level.tables.first().area)
                assertEquals(1,game.elves.single().inventory.size)
                game.at(box.area)
                assertFalse(game.isClosed(box))
                for (t in level.tables.drop(1)) game.at(t.area)
                assertEquals(level.parts,game.elves.single().inventory.size)
                game.at(box.area)
                assertTrue(game.isClosed(box))
                assertTrue(game.elves.single().inventory.isEmpty())
            }
            assertEquals(BoltPhase.RESULT,game.phase)
            game.ok()
            if (i != levels.lastIndex) game.ok()
        }
        assertEquals(BoltPhase.SELECT,game.phase)
        assertEquals(21,game.scores.first().size)
        assertEquals(21,cues.count { it == BoltCue.GIFT })
        assertEquals(BoltCue.WIN,cues.last())
        game.ok()
        game.ok()
        assertEquals(0,game.index)
        assertTrue(game.scores.all { it.isEmpty() })
    }

    @Test fun countdownAndRoundClockFreezeOnPause() {
        val g = BoltGame(levels,false,cues::add)
        g.ok()
        g.ok()
        assertEquals(-1,g.countdown)
        g.advance(1.5)
        for (n in 3 downTo 1) {
            assertEquals(n,g.countdown)
            g.advance(1.0)
        }
        assertEquals(0,g.countdown)
        g.pause()
        g.advance(60.0)
        assertEquals(90,g.readyTicks)
        g.ok()
        g.advance(1.5)
        assertEquals(BoltPhase.PLAY,g.phase)
        assertEquals(3,cues.count { it == BoltCue.COUNT })
        assertEquals(1,cues.count { it == BoltCue.GO })
        g.advance(35.0)
        assertEquals(g.level.hurry,g.seconds)
        g.advance(25.0)
        assertEquals(BoltPhase.RESULT,g.phase)
        assertTrue(g.scores.first().isEmpty())
        g.ok()
        assertEquals(1,g.index)
        g.ok()
        g.key(remote,BoltKey.BACK)
        g.key(remote,BoltKey.DOWN)
        g.key(remote,BoltKey.DOWN)
        g.ok()
        assertTrue(g.muted)
        g.key(remote,BoltKey.UP)
        g.ok()
        assertEquals(0,g.index)
        assertEquals(60,g.seconds)
        g.key(remote,BoltKey.MENU)
        g.key(remote,BoltKey.UP)
        g.ok()
        assertEquals(BoltPhase.EXIT,g.phase)
    }

    @Test fun twoControllersAreRequiredAndRouteOnlyTheirOwnInputs() {
        val g = BoltGame(levels,true)
        g.key(remote,BoltKey.RIGHT)
        g.ok()
        g.ok()
        assertEquals(BoltPhase.JOIN,g.phase)
        g.key(remote,BoltKey.BACK)
        assertEquals(BoltPhase.SELECT,g.phase)
        g.ok()
        g.ok(pad)
        g.ok()
        g.ok()
        val (a,b) = g.elves
        g.key(45,BoltKey.LEFT)
        g.advance(.1)
        assertFalse(a.walking || b.walking)
        g.key(remote,BoltKey.LEFT)
        g.key(pad,BoltKey.RIGHT)
        g.advance(.2)
        assertTrue(a.x < 12f && b.x > 16f)
        g.disconnected(pad)
        val frame = g.frame
        g.advance(10.0)
        assertEquals(frame,g.frame)
        assertEquals(BoltPhase.JOIN,g.phase)
        assertEquals(1,g.missing)
        g.ok()
        assertEquals(BoltPhase.JOIN,g.phase)
        g.disconnected(remote)
        assertEquals(0,g.missing)
        g.ok(7)
        g.ok(8)
        assertEquals(BoltPhase.PAUSE,g.phase)
        g.ok(7)
        g.advance(.5)
        assertFalse(a.walking || b.walking)
        g.checkDevices { it == 8 }
        assertEquals(0,g.missing)
        g.ok(8)
        assertEquals(BoltPhase.JOIN,g.phase)
        g.ok(19)
        assertEquals(BoltPhase.PAUSE,g.phase)
    }

    @Test fun closedAndOtherPlayersBoxesRejectDeliveryAndScoresSurviveRecreation() {
        val g = start(true,1)
        val boxes = g.boxes.filter { it.owner == 1 }
        for (t in g.level.tables) g.at(t.area,pad)
        g.at(g.boxes.first { it.owner == 0 }.area,pad)
        assertTrue(g.scores.all { it.isEmpty() })
        g.at(boxes[0].area,pad)
        for (t in g.level.tables) g.at(t.area,pad)
        g.at(boxes[0].area,pad)
        assertEquals(listOf("car"),g.scores[1])
        g.disconnected(pad)
        val restored = BoltGame(levels.drop(1),false)
        restored.restore(g.save())
        assertEquals(BoltPhase.JOIN,restored.phase)
        restored.ok(pad)
        assertEquals(BoltPhase.PAUSE,restored.phase)
        restored.ok()
        assertTrue(restored.isClosed(boxes[0]))
        restored.at(boxes[1].area,pad)
        assertEquals(BoltPhase.RESULT,restored.phase)
        assertEquals(listOf("car","car"),restored.scores[1])
        assertTrue(restored.scores[0].isEmpty())
        restored.ok()
        assertEquals(1,restored.index)
        assertTrue(restored.elves.all { it.delivered == 0 && it.inventory.isEmpty() })
        assertEquals(2,restored.scores[1].size)
    }

    @Test fun tapsMoveTheElfAndHeldKeysCannotCrossWallsOrFences() {
        val g = start()
        val e = g.elves.single()
        g.key(remote,BoltKey.RIGHT)
        g.key(remote,BoltKey.RIGHT,false)
        g.advance(.5)
        assertTrue(e.x > 12 && !e.walking)
        g.key(remote,BoltKey.UP)
        g.advance(1.0)
        assertEquals(3.85f,e.y,.001f)
        g.key(remote,BoltKey.UP,false)
        e.x = 8f
        e.y = 5f
        g.key(remote,BoltKey.DOWN)
        g.advance(.7)
        assertEquals(6.15f,e.y,.001f)
    }

    @Test fun movingPlatformAndFallingElfRestoreAndRespawn() {
        val g = start(first=2)
        val platform = g.sliders.first { !it.track.penguin }
        val e = g.elves.single()
        e.x = platform.x
        e.y = platform.y
        g.advance(.5)
        assertEquals(platform.x,e.x,.01f)
        assertEquals(0,e.falling)
        e.x = 12f
        e.y = 4f
        e.inventory.add(1)
        g.advance(.2)
        assertTrue(e.falling > 0)
        val saved = g.save()
        val restored = BoltGame(levels.drop(2),false)
        restored.restore(saved)
        assertEquals(BoltPhase.PAUSE,restored.phase)
        assertEquals(g.frame,restored.frame)
        assertEquals(g.sliders.map { it.distance },restored.sliders.map { it.distance })
        restored.ok()
        restored.advance(.5)
        val spawn = restored.elves.single()
        assertEquals(g.level.starts[0],spawn.x to spawn.y)
        assertTrue(spawn.inventory.isEmpty())
        assertEquals(0,spawn.falling)
    }

    @Test fun iceIncreasesGlideAndPenguinsBounceTheElf() {
        val g = start(first=1)
        val e = g.elves.single()
        e.x = 7f
        e.y = 6f
        g.key(remote,BoltKey.RIGHT)
        g.advance(.25)
        assertTrue(e.ice && e.vx > .01f)
        g.key(remote,BoltKey.RIGHT,false)
        g.advance(.2)
        assertTrue(e.walking)
        val first = start()
        val penguin = first.sliders.first()
        first.elves.single().apply {
            x = penguin.x
            y = penguin.y
        }
        first.advance(.04)
        assertTrue(first.elves.single().bump > 0)
        assertTrue(BoltCue.PENGUIN in cues)
    }
}
