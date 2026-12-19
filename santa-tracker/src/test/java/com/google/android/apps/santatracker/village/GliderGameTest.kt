/* Google Santa Tracker Glider, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class GliderGameTest {
    private val catalog = GliderBuilding.read(File("src/main/assets/glider/buildings.tsv").readLines())
    private val cues = mutableListOf<GliderCue>()
    private fun fresh(seed: Long = 42L) = GliderGame(catalog, false, seed, cues::add)
    private fun GliderGame.tap(k: GliderKey) { key(k); key(k, false) }
    private fun start() = fresh().apply {
        assertEquals(GliderPhase.INTRO, phase)
        tap(GliderKey.OK)
        assertEquals(GliderPhase.FLIGHT, phase)
        assertEquals(60, seconds)
    }

    private fun GliderGame.touch(kind: GliderKind) {
        objects.add(GliderObject(kind, x + 5.0, y + 5.0, 0.0))
    }

    @Test fun remoteTapHoldDiagonalAndEdges() {
        val game = start()
        game.tap(GliderKey.RIGHT)
        game.advance(.3)
        assertTrue(game.x > 2.5)
        assertEquals(0.0,game.vx,.0001)
        game.key(GliderKey.RIGHT)
        game.key(GliderKey.UP)
        game.advance(.3)
        assertEquals(.6,game.vx,.0001)
        assertEquals(-.6,game.vy,.0001)
        game.advance(3.0)
        assertTrue(game.x <= GliderGame.WIDTH-20 && game.y >= 0.0)
        game.key(GliderKey.RIGHT,false)
        game.key(GliderKey.UP,false)
        game.advance(.4)
        assertEquals(0.0,game.vx,.0001)
        assertEquals(0.0,game.vy,.0001)
    }

    @Test fun shortOkQueuesOneDropAndHeldOkOnlyRepeatsEveryHalfSecond() {
        val game = start()
        game.key(GliderKey.RIGHT)
        game.tap(GliderKey.OK)
        game.advance(.19)
        assertTrue(game.gifts.isEmpty())
        game.advance(.01)
        val gift = game.gifts.single()
        assertEquals(game.x+9,gift.x,.0001)
        assertEquals(game.y+8.5,gift.y,.0001)
        game.tap(GliderKey.OK)
        val origin = gift.y
        game.advance(.1)
        assertEquals(origin + 1.08333,gift.y,.001)
        game.advance(.7)
        assertEquals(1,cues.count { it == GliderCue.DROP })
        assertTrue(game.gifts.isEmpty())
        game.key(GliderKey.OK)
        game.advance(1.11)
        game.key(GliderKey.OK,false)
        game.advance(.6)
        assertEquals(4,cues.count { it == GliderCue.DROP })
    }

    @Test fun chimneyWidthsIndependentHitsAndLevelBonus() {
        val game = start()
        game.advance(14.0)
        assertEquals(2,game.level)
        assertEquals(46,game.seconds)
        game.objects.clear()
        game.houses.clear()
        val h = GliderHouse(13,catalog[13],42.0)
        game.houses.add(h)
        assertEquals(listOf(4.0,3.0,3.0),h.shape.chimneys.map { it.width })
        repeat(2) {
            for (p in h.shape.chimneys) game.gifts.add(GliderGift(0,h.x+p.x,GliderGame.HEIGHT-h.shape.hitHeight+p.y))
            game.advance(1.0/120)
        }
        assertEquals(1600,game.score)
        assertEquals(3,cues.count { it == GliderCue.SCORE })
        assertEquals(3,game.gifts.size)
        assertTrue(h.hits.all { it > 0.0 })
    }

    @Test fun realRemoteDropHitsMovingChimney() {
        val game = start()
        // 0.2 s wind-up and about 0.33 s of fall before the gift meets this roof.
        game.houses.add(GliderHouse(3,catalog[3],12.0))
        game.tap(GliderKey.OK)
        game.advance(.6)
        assertEquals(200,game.score)
        assertTrue(game.gifts.isEmpty())
        assertEquals(listOf(GliderCue.DROP,GliderCue.SCORE),cues)
    }

    @Test fun prizesPulseAndCollisionRecovery() {
        val game = start()
        game.touch(GliderKind.CANDY)
        game.touch(GliderKind.CLOCK)
        game.advance(.05)
        assertEquals(200,game.score)
        assertEquals(65,game.seconds)
        assertEquals(listOf(GliderCue.SCORE,GliderCue.CLOCK),cues)
        game.touch(GliderKind.BALLOON)
        game.advance(.1)
        assertEquals(GliderCue.CRASH,cues.last())
        game.touch(GliderKind.CANDY)
        game.advance(2.8)
        assertEquals(200,game.score)
        assertEquals(1,cues.count { it == GliderCue.CRASH })
        game.advance(.2)
        assertEquals(400,game.score)
        game.touch(GliderKind.BIRD)
        game.advance(.05)
        assertEquals(2,cues.count { it == GliderCue.CRASH })
    }

    @Test fun timerControlsEndingEvenBeyondAdvertisedTenStages() {
        val game = start()
        repeat(140) { second ->
            game.houses.clear()
            game.objects.clear()
            if (second % 8 == 0) game.touch(GliderKind.CLOCK)
            game.advance(1.0)
        }
        assertTrue(game.active)
        assertEquals(11,game.level)
        assertEquals(10,game.seconds)
        repeat(10) { game.objects.clear(); game.advance(1.0) }
        assertEquals(GliderPhase.RESULT,game.phase)
        assertEquals(0,game.seconds)
        game.tap(GliderKey.OK)
        assertTrue(game.active)
        assertEquals(60,game.seconds)
        assertEquals(1,game.level)
        assertTrue(game.objects.isEmpty() && game.gifts.isEmpty() && game.houses.isEmpty())
        game.advance(60.0)
        assertEquals(GliderPhase.RESULT,game.phase)
        game.tap(GliderKey.DOWN)
        game.tap(GliderKey.OK)
        assertEquals(GliderPhase.EXIT,game.phase)
    }

    @Test fun pauseRestoreAndRestartResetHeldInputs() {
        val game = start()
        game.key(GliderKey.RIGHT)
        game.key(GliderKey.OK)
        game.advance(.15)
        game.tap(GliderKey.BACK)
        val first = game.save()
        game.advance(4.0)
        assertArrayEquals(first,game.save())
        val copy = fresh(999L)
        copy.restore(first)
        assertEquals(GliderPhase.PAUSE,copy.phase)
        assertArrayEquals(first,copy.save())
        game.tap(GliderKey.OK)
        copy.tap(GliderKey.BACK)
        copy.advance(.1)
        assertEquals(1,copy.gifts.size)
        copy.advance(.9)
        assertEquals(0.0,copy.vx,.0001)
        repeat(300) { copy.advance(1.0/30) }
        game.advance(11.0)
        assertEquals(game.x,copy.x,.0001)
        assertEquals(game.houses.map { it.x },copy.houses.map { it.x })
        assertEquals(game.objects.map { it.y },copy.objects.map { it.y })
        assertEquals(1,cues.count { it == GliderCue.DROP })
        val restored = fresh()
        restored.restore(copy.save())
        assertEquals(GliderPhase.PAUSE,restored.phase)
        repeat(2) { restored.tap(GliderKey.DOWN) }
        restored.tap(GliderKey.OK)
        assertTrue(restored.muted)
        restored.tap(GliderKey.UP)
        restored.tap(GliderKey.OK)
        assertTrue(restored.active)
        assertEquals(60,restored.seconds)
        restored.tap(GliderKey.MENU)
        restored.tap(GliderKey.UP)
        restored.tap(GliderKey.OK)
        assertEquals(GliderPhase.EXIT,restored.phase)
        val intro = fresh()
        intro.tap(GliderKey.BACK)
        assertEquals(GliderPhase.EXIT,intro.phase)
    }

    @Test fun bundledArtAndAllChimneysArePresent() {
        val files = File("src/main/assets/glider")
        assertEquals(48,files.listFiles().orEmpty().count { it.extension == "webp" })
        assertEquals(24,catalog.count { it.chimneys.isNotEmpty() })
        assertEquals(32,catalog.sumOf { it.chimneys.size })
        for (h in catalog) assertTrue(File(files,h.image + ".webp").length() > 0)
        for (n in listOf("wind","drop")) assertTrue(File("src/main/res/raw/glider_$n.ogg").length() > 0)
    }
}
