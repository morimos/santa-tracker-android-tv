/* Google Santa Tracker Jam Band, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test
import com.google.android.apps.santatracker.village.JamKey.*

class JamGameTest {
    private val game = JamGame(true,Random(5931))
    private fun press(vararg keys: JamKey) = keys.map { game.key(it,100) }.last()

    @Test fun pickPreviewsAndPlacesAtTheNextFreeSpot() {
        assertTrue(game.onTray)
        assertEquals(5,press(OK))
        assertEquals(2,game.focus)
        assertTrue(game.carrying)
        press(BACK)
        assertEquals(JamPhase.STAGE,game.phase)
        assertTrue(game.onTray)
        assertFalse(game.carrying)
        repeat(6) { press(OK,OK) }
        assertEquals(listOf(0,1,2,4,5,7),game.band.notes.map { it.player }.sorted())
        assertEquals(6,game.band.notes.map { it.slot }.distinct().size)
        press(OK,OK)
        assertEquals(6,game.band.notes.size)
        assertNotNull(game.band.find(6))
    }

    @Test fun swapRemoveAndCancelUsingOnlyDirectionalButtons() {
        press(OK,OK,OK,OK)
        assertEquals(5,game.band.at(2)?.player)
        assertEquals(4,game.band.at(1)?.player)
        press(UP,OK,RIGHT,OK)
        assertEquals(4,game.band.at(2)?.player)
        assertEquals(5,game.band.at(1)?.player)
        press(OK,DOWN,DOWN,BACK)
        assertEquals(2,game.focus)
        assertEquals(2,game.band.notes.size)
        press(OK,DOWN,DOWN,OK)
        assertEquals(1,game.band.notes.size)
        assertTrue(game.onTray)
        assertEquals(4,game.selected)
        press(OK,DOWN,OK)
        assertEquals(4,game.band.at(JAM_FRONT)?.player)
    }

    @Test fun shuffleMuteAndPauseAreAvailableOnTheSmallestRemote() {
        press(LEFT,LEFT,OK)
        assertFalse(game.muted)
        press(RIGHT,OK)
        assertEquals(6,game.band.notes.map { it.player }.distinct().size)
        val data = game.save()
        press(BACK,DOWN,DOWN,OK)
        assertTrue(game.muted)
        assertEquals(JamPhase.PAUSE,game.phase)
        press(BACK)
        assertEquals(data,game.save())
        press(BACK,DOWN,OK)
        assertTrue(game.band.notes.isEmpty())
        press(BACK,UP,OK)
        assertEquals(JamPhase.EXIT,game.phase)
    }

    @Test fun savedBandUsesOriginalSlotOrderAndRejectsDuplicatePlayers() {
        val lineup = "4,2,-1,8,7,0"
        game.restore(lineup)
        assertEquals(7,game.band.at(0)?.player)
        assertEquals(4,game.band.at(4)?.player)
        assertEquals(0,game.band.at(5)?.player)
        for (invalid in listOf("0,0,0,0,0,0","0,1,2,-1,-1,10","1,2,3","")) {
            game.restore(invalid)
            assertEquals(lineup,game.save())
        }
    }

    @Test fun downbeatAndPhaseSurviveRearrangingMidBar() {
        val band = JamBand().arrange(intArrayOf(0,1,-1,-1,-1,-1),88900)
        assertEquals(176400L,band.origin)
        val note = band.find(0)!!
        assertEquals(-1,note.playing(176399))
        assertEquals(0,note.playing(176400))
        val moved = band.arrange(intArrayOf(-1,1,-1,0,-1,-1),189202)
        assertEquals(0,moved.find(0)!!.playing(264599))
        assertEquals(3,moved.find(0)!!.playing(264600))
        assertSame(band.find(1),moved.find(1))
        assertEquals(band.origin,moved.origin)
    }

    @Test fun stereoMixerAlignsShortAndLongLoopsWithoutAnExtraVorbisTail() {
        val band = JamBand().arrange(intArrayOf(-1,-1,0,-1,-1,1),100)
        val bass = ShortArray(2*JamMixer.frames(0))
        val drums = ShortArray(2*JamMixer.frames(3))
        val samples = mapOf(0 to bass,3 to drums)
        val mixer = JamMixer()
        assertEquals(16*44100*2,bass.size)
        assertEquals(8*44100*2,drums.size)
        assertEquals(8*44100,JamMixer.frames(6))
        assertEquals(16*44100,JamMixer.frames(7))
        bass[0] = 10000
        drums[1] = -10000
        mixer.render(band,0,samples::get)
        assertTrue(mixer.pcm.all { it == 0.toShort() })
        mixer.render(band,band.origin,samples::get)
        mixer.render(band,band.origin+4*JAM_BAR,samples::get)
        assertEquals(0,mixer.pcm[0].toInt())
        assertEquals(-4800,mixer.pcm[1].toInt())
        mixer.render(band,band.origin+8*JAM_BAR,samples::get)
        assertEquals(4800,mixer.pcm[0].toInt())
        assertEquals(-4800,mixer.pcm[1].toInt())
    }

    @Test fun localArtTracksRespectParentOrderAndContainFiniteTransforms() {
        val dir = File("src/main/assets/jam")
        val bytes = dir.resolve("art.bin").readBytes()
        val chunks = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val players = mutableListOf<String>()
        var count = 0
        var tracks = 0
        dir.resolve("catalog.tsv").forEachLine { row ->
            val columns = row.split('\t')
            when (columns[0]) {
                "p" -> {
                    players += columns[1]
                    count = 0
                }
                "i" -> {
                    assertEquals(chunks.position(),columns[2].toInt())
                    assertEquals("WEBP",String(bytes,chunks.position()+8,4,Charsets.US_ASCII))
                    chunks.position(chunks.position()+columns[3].toInt())
                }
                "a" -> {
                    assertEquals(chunks.position(),columns[3].toInt())
                    assertTrue(columns[2].toInt() in -1 until count)
                    count++
                    for (n in columns.drop(4)) {
                        if (n.toInt() > 0) tracks++
                        repeat(6*n.toInt()) { assertTrue(chunks.float.isFinite()) }
                    }
                }
            }
        }
        assertFalse(chunks.hasRemaining())
        assertTrue(tracks >= 80)
        assertEquals(10,players.size)
        for (player in players) {
            for (suffix in listOf("1","2","_preview")) {
                assertTrue(File("src/main/res/raw/jam_" + player + suffix + ".ogg").length() > 1000)
            }
        }
    }
}
