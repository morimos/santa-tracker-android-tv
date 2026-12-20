/* Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.village.SearchInput.*
import java.io.File
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class SearchGameTest {
    private val dir = File("src/main/assets/search")
    private val maps = SearchMap.read { dir.resolve(it).inputStream() }
    private fun game() = SearchGame(maps,true,Random(1987))
    private fun SearchGame.press(vararg keys: SearchInput) = keys.map(::key).last()
    private fun SearchGame.aim(i: Int) {
        val target = spot(i)
        move((target.cx-x)*SearchGame.SCALE*zoom,(target.cy-y)*SearchGame.SCALE*zoom)
    }

    @Test fun suggestedMapLeavesTheChoiceOpenAndRestoredRoundsTakePriority() {
        for (index in maps.indices) {
            val g = SearchGame(maps, true, initialMap = index)
            assertEquals(SearchMode.CHOOSE, g.mode)
            assertEquals(index, g.choice)
            g.press(RIGHT, OK)
            val restored = SearchGame(maps, true, initialMap = index)
            restored.restore(g.save())
            assertEquals(SearchMode.FIND, restored.mode)
            assertEquals((index + 1) % maps.size, restored.choice)
        }
        assertEquals(0, SearchGame(maps, true, initialMap = maps.size).choice)
    }

    @Test fun packedImagesHaveValidOffsetsAndCoverEveryMapAndOriginalSpot() {
        for (name in SearchMap.maps+"ui") {
            val rows = SearchFrame.read(dir.resolve("$name.tsv").inputStream())
            val bytes = dir.resolve("$name.bin").readBytes()
            assertEquals(rows.size,rows.distinctBy { it.id }.size)
            var end = 0
            for (f in rows) {
                assertEquals(f.id,end,f.offset)
                assertTrue(f.w > 0 && f.h > 0 && f.length > 12)
                assertEquals("RIFF",String(bytes,f.offset,4,Charsets.US_ASCII))
                assertEquals("WEBP",String(bytes,f.offset+8,4,Charsets.US_ASCII))
                end += f.length
            }
            assertEquals(bytes.size,end)
        }
        assertEquals(listOf(33,35,36,36),maps.map { it.options.flatten().size })
        for (map in maps) {
            assertEquals(60,map.tiles.size)
            map.tiles.forEachIndexed { index, tile ->
                val x = index%10*512
                val y = index/10*480
                assertEquals("tile-$index",tile.id)
                assertTrue(tile.x <= x && tile.y <= y)
                assertTrue(tile.x+tile.w >= x+512 && tile.y+tile.h >= y+480)
            }
            for (f in map.options.flatten()) {
                assertTrue(f.id,f.x >= 0 && f.y >= 0 && f.x+f.w <= 5120 && f.y+f.h <= 2880)
                // Do not let a distant duplicate or prop create an enormous hitbox.
                assertTrue(f.id,f.w in 16..450 && f.h in 16..450)
            }
        }
        assertEquals(listOf("PEGMAN-1","PEGMAN-2","PEGMAN-3","PEGMAN-6"),maps[0].options[4].map { it.id })
        assertFalse(maps[1].options[3].any { it.id == "REINDEER-5" })
    }

    @Test fun all140HideoutsAreReachableInAnyOrderIncludingAfterReplay() {
        val seen = mutableSetOf<Pair<String,String>>()
        for (scene in maps.indices) {
            val g = game()
            repeat(scene) { g.key(RIGHT) }
            repeat(80) { round ->
                assertEquals(SearchEffect.OPEN,g.key(OK))
                assertEquals(0,g.score)
                assertEquals(1,g.zoom)
                repeat(round%4) { g.key(LONG_OK) }
                for (i in 5 downTo 0) {
                    seen += g.map.id to g.spot(i).id
                    g.aim(i)
                    assertTrue(abs(g.x-g.cx) <= SearchGame.WIDTH/(2f*g.zoom))
                    assertTrue(abs(g.y-g.cy) <= SearchGame.HEIGHT/(2f*g.zoom))
                    assertEquals(SearchEffect.FOUND,g.key(OK))
                    assertTrue(g.found(i))
                    assertEquals(6-i,g.score)
                    if (i > 0) assertEquals(0,g.focused)
                }
                assertEquals(SearchMode.RESULT,g.mode)
            }
        }
        assertEquals(140,seen.size)
    }

    @Test fun zoomFollowsTheCursorAndHintsSkipFoundCharactersWithoutClaimingThem() {
        val g = game()
        g.key(OK)
        g.move(9000f,-9000f)
        assertEquals(5120f,g.x,0f)
        assertEquals(0f,g.y,0f)
        assertEquals(SearchEffect.MISS,g.key(OK))
        repeat(3) { g.key(LONG_OK) }
        assertEquals(4,g.zoom)
        assertEquals(4480f,g.cx,0f)
        assertEquals(360f,g.cy,0f)
        g.key(LONG_OK)
        assertEquals(1,g.zoom)
        g.aim(0)
        assertEquals(SearchEffect.FOUND,g.key(OK))
        assertEquals(SearchEffect.MISS,g.key(OK))
        assertEquals(1,g.focused)
        g.press(BACK,DOWN,LEFT)
        assertEquals(SearchAction.HINT,g.action)
        assertEquals(5,g.focused)
        assertEquals(SearchEffect.HINT,g.key(OK))
        assertEquals(2,g.zoom)
        assertTrue(abs(g.spot(5).cx-g.cx) <= 1280)
        assertTrue(abs(g.spot(5).cy-g.cy) <= 720)
        assertEquals(1,g.score)
        assertEquals(SearchMode.FIND,g.mode)
    }

    @Test fun restorePreservesSpotsFoundFlagsCursorAndMenu() {
        val g = game()
        g.press(LEFT,OK,LONG_OK)
        g.aim(3)
        g.press(OK,BACK,RIGHT,DOWN,RIGHT)
        val restored = game()
        restored.restore(g.save())
        assertArrayEquals(g.save(),restored.save())
        assertEquals(3,restored.choice)
        assertEquals(3,restored.zoom)
        assertEquals(SearchMode.TOOLS,restored.mode)
        assertTrue(restored.found(3))
        assertEquals(List(6,g::spot),List(6,restored::spot))
        restored.press(BACK,BACK,DOWN,DOWN,OK)
        assertEquals(SearchMode.FIND,restored.mode)
        assertEquals(0,restored.score)
    }

    @Test fun activeTimeIncludesStationarySearchButSkipsMenusFocusLossAndRecreation() {
        val g = game()
        g.syncClock(0,true)
        g.press(LEFT,OK)
        g.syncClock(240,true)
        g.key(BACK)
        g.syncClock(1477,true)
        assertEquals(1237,g.elapsedMs)
        g.key(BACK)
        g.syncClock(6000,true)
        g.syncClock(6300,false)
        g.syncClock(9000,true)
        g.syncClock(9025,true)
        assertEquals(1562,g.elapsedMs)

        val resumed = game()
        resumed.restore(g.save())
        assertEquals(3,resumed.choice)
        resumed.syncClock(11000,true)
        repeat(6) { resumed.aim(it); resumed.key(OK) }
        resumed.syncClock(11100,true)
        assertEquals(SearchMode.RESULT,resumed.mode)
        resumed.syncClock(40000,true)
        assertEquals(1662,resumed.elapsedMs)
        resumed.key(OK)
        assertEquals(0,resumed.elapsedMs)
    }

    @Test fun legacyRoundStaysUntimedUntilRestart() {
        val g = game()
        g.key(OK)
        val restored = game()
        restored.restore(g.save().copyOf(18))
        restored.syncClock(20,true)
        restored.syncClock(5000,true)
        assertEquals(SearchMode.FIND,restored.mode)
        assertEquals(-1,restored.elapsedMs)
        restored.press(BACK,DOWN,DOWN,OK)
        restored.syncClock(6000,true)
        restored.syncClock(6123,true)
        assertEquals(123,restored.elapsedMs)
    }

    @Test fun everyActionIsAvailableWithArrowsOkAndBackOnly() {
        val g = game()
        g.press(OK,BACK)
        assertEquals(SearchAction.ZOOM,g.action)
        g.press(RIGHT,RIGHT,OK)
        assertEquals(3,g.zoom)
        assertEquals(SearchMode.FIND,g.mode)
        assertEquals(SearchEffect.SOUND,g.press(BACK,UP,UP,UP,OK))
        assertFalse(g.muted)
        assertEquals(SearchEffect.CLOSE,g.press(UP,OK))
        assertEquals(SearchMode.CHOOSE,g.mode)
        assertEquals(SearchEffect.EXIT,g.key(BACK))
        assertEquals(SearchEffect.EXIT,g.press(OK,BACK,UP,UP,OK))
    }
}
