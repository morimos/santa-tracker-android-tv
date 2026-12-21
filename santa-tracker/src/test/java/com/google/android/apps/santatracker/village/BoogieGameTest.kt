/* Google Santa Tracker Code Boogie. Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC. Native Android TV adaptation under Apache-2.0.
 * See assets/legal for the upstream files and changes. */
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.village.LabKey.*
import java.io.File
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class BoogieGameTest {
    private val dir = File("src/main/assets/boogie")
    private val lessons = dir.resolve("levels.tsv").bufferedReader().use(BoogieLesson::read)
    private val game = BoogieGame(lessons,false,Random(8037))
    private fun keys(vararg k: LabKey) = k.forEach(game::key)
    private fun add(kind: Char) {
        assertEquals(BoogieMode.TOOLS,game.mode)
        val index = game.lesson.tools.indexOf(kind)
        check(index >= 0)
        while (game.tool < index) keys(DOWN)
        while (game.tool > index) keys(UP)
        keys(OK)
    }
    private fun applyCode(code: String) = code.forEach(::add)
    private fun saved() = game.program.joinToString("") { it.save() }

    @Test fun allNineClassesCanBeCompletedInSequenceWithTheRemote() {
        val solutions = listOf("AB","ABCD","CDCD","EAEBEAEB","EDACEDAC","EFEFDAEF",
            "GGGGEDCG","DEGACEFB","GCEDGCEDABABABEF")
        assertEquals(9,lessons.size)
        for ((n,solution) in solutions.withIndex()) {
            keys(OK)
            assertEquals(n,game.level)
            assertEquals(120+n/3*10,game.lesson.bpm)
            assertEquals(BoogieMode.RUN,game.mode)
            assertTrue(game.demo)
            assertEquals(if (n%3 == 0) 4 else 2,game.lesson.intro)
            game.advance(90000)
            if (n == 2) assertEquals("R2(AB)",saved())
            applyCode(solution)
            keys(RIGHT,RIGHT,OK)
            assertEquals(BoogieMode.RUN,game.mode)
            assertFalse(game.demo)
            assertTrue(game.won)
            assertEquals(game.lesson.steps.length,game.routine.count { it.move != null })
            assertEquals(game.lesson.finish,game.routine.last().dancer)
            game.advance(90000)
            assertEquals(BoogieMode.RESULT,game.mode)
        }
        keys(OK)
        assertEquals(BoogieMode.CHOOSE,game.mode)
    }

    @Test fun downFromLastToolReachesStartAndHoldingDownNeverPauses() {
        keys(OK,OK)
        applyCode("AB")
        keys(DOWN)
        assertEquals(BoogieMode.START,game.mode)
        keys(DOWN,DOWN)
        assertEquals(BoogieMode.START,game.mode)
        keys(BACK)
        assertEquals(BoogieMode.OPTIONS,game.mode)
        keys(OK,UP)
        assertEquals(BoogieMode.TOOLS,game.mode)
        assertEquals('B',game.lesson.tools[game.tool])
        keys(DOWN,OK)
        assertEquals(BoogieMode.RUN,game.mode)
        assertTrue(game.won)
    }

    @Test fun downPassesTheInnerRepeatSlotBeforeReachingStartInFreestyle() {
        keys(RIGHT,OK)
        add('R')
        keys(OK)
        applyCode("AB")
        keys(RIGHT)
        assertEquals(1,game.rows[game.row].depth)
        keys(DOWN)
        assertEquals(BoogieMode.PROGRAM,game.mode)
        assertEquals(game.rows.lastIndex,game.row)
        keys(DOWN)
        assertEquals(BoogieMode.START,game.mode)
        keys(MENU)
        assertEquals(BoogieMode.OPTIONS,game.mode)
        keys(MENU,UP)
        assertEquals(BoogieMode.PROGRAM,game.mode)
        assertEquals(game.rows.lastIndex,game.row)
        keys(UP,RIGHT)
        assertEquals(BoogieMode.START,game.mode)
        keys(LEFT)
        assertEquals(BoogieMode.PROGRAM,game.mode)
        assertEquals(1,game.rows[game.row].depth)
        keys(DOWN,DOWN,OK)
        assertEquals(BoogieMode.RUN,game.mode)
        assertEquals("ABAB",game.routine.mapNotNull { it.move }.joinToString(""))
    }

    @Test fun countInBeatsAndMusicRemainAlignedWhenPaused() {
        val ticks = mutableListOf<Int>()
        game.sound = { effect,index -> if (effect == BoogieCue.COUNT) ticks.add(index) }
        keys(OK,OK)
        applyCode("AB")
        keys(RIGHT,RIGHT,OK)
        game.advance(500)
        keys(BACK)
        game.advance(60000)
        assertEquals(500L,game.elapsed)
        assertEquals(BoogieMode.OPTIONS,game.mode)
        keys(OK)
        repeat(2) { game.advance(500) }
        assertEquals(listOf(0,1,2,3),ticks)
        game.advance(500)
        assertTrue(game.performing)
        assertEquals(0L,game.musicMillis)
        assertEquals("pointLeft",game.current?.dancer)
        game.advance(2000)
        assertEquals("pointRight",game.current?.teacher)
        keys(BACK,UP,OK)
        assertTrue(game.exit)
    }

    @Test fun wrongShortAndExcessStepsHaveIndependentFeedback() {
        keys(OK,OK)
        applyCode("B")
        keys(PLAY)
        assertEquals('A',game.expected)
        assertEquals("fail",game.routine.last().dancer)
        game.advance(10000)
        assertEquals("codeboogie-result-wrong-move",game.result)
        keys(OK,RIGHT,UP,OK,OK,LEFT,OK,LEFT,PLAY)
        assertEquals("A",saved())
        assertEquals("codeboogie-result-too-few-blocks-fail",game.result)
        game.advance(10000)
        keys(OK,RIGHT,DOWN,LEFT)
        applyCode("BA")
        keys(PLAY)
        assertEquals("ABA",saved())
        assertFalse(game.won)
        assertEquals("watch",game.routine.last().teacher)
        assertEquals("fail",game.routine.last().dancer)
    }

    @Test fun groupSlotsAllowMovingCancellingAndEditingRepeats() {
        game.open(2)
        keys(OK,RIGHT,UP,OK)
        assertEquals("R2(AB)",saved())
        add('C')
        keys(RIGHT,UP,OK,DOWN,OK)
        assertEquals("R2(AB)",saved())
        keys(DOWN,DOWN)
        assertEquals(BoogieMode.MOVE,game.mode)
        keys(BACK)
        assertEquals("R2(ABC)",saved())
        keys(OK,DOWN,OK,DOWN,OK)
        assertEquals("R2(AB)C",saved())
        keys(UP,UP,UP,UP,OK,OK,RIGHT,OK)
        assertEquals("R3(AB)C",saved())
        keys(OK,DOWN,DOWN,DOWN,OK)
        assertEquals("C",saved())
    }

    @Test fun freestyleCapsExpandedCommandsAndSupportsEmptyLoopRecovery() {
        keys(RIGHT,OK)
        assertTrue(game.freestyle)
        add('R')
        keys(RIGHT,RIGHT,OK)
        keys(PLAY)
        assertEquals("codelab-result-empty-repeat-fail",game.result)
        keys(OK)
        applyCode("ABCDEFGG")
        keys(PLAY)
        assertEquals(32,game.routine.count { it.move != null })
        assertTrue(game.won)
        game.advance(90000)
        keys(OK,RIGHT,DOWN,LEFT)
        add('A')
        keys(PLAY)
        assertEquals(BoogieMode.RESULT,game.mode)
        assertEquals("codeboogie-result-too-many-steps",game.result)
        assertFalse(game.won)
    }

    @Test fun atlasContainsOriginalFramesInTextureSafeTiles() {
        val data = dir.resolve("art.bin").readBytes()
        var offset = 0
        val keys = mutableSetOf<String>()
        dir.resolve("index.tsv").forEachLine { row ->
            val p = row.split('\t')
            assertTrue(keys.add(p.first()))
            assertEquals(offset,p[1].toInt())
            assertEquals("RIFF",String(data,offset,4,Charsets.US_ASCII))
            assertEquals("WEBP",String(data,offset+8,4,Charsets.US_ASCII))
            assertTrue(p[3].toInt() in 1..2048 && p[4].toInt() in 1..2048)
            offset += p[2].toInt()
        }
        assertEquals(data.size,offset)
        for (color in listOf("green","red")) {
            for (step in boogieSteps + listOf("watch","floss","hiphop","pony")) {
                repeat(if (step in listOf("floss","hiphop","pony")) 4 else 2) {
                    assertTrue("$color/${step}_$it" in keys)
                }
            }
            assertTrue("$color/idle_0" in keys)
        }
    }

    @Test fun localizedCountTokensAndTextWithoutCountsAreBothSupported() {
        for (key in listOf("ideal","best","idealius")) {
            assertEquals("Only 6 blocks",boogieFeedback("Only {{$key}} blocks",6))
        }
        assertEquals("Less",boogieFeedback("Less",6))
    }

    @Test fun restoredEditorKeepsLiftedLoopAndBothCancelAndDropSlots() {
        game.open(2)
        keys(OK)
        add('C')
        keys(RIGHT,UP,UP,UP,UP,UP,OK,DOWN,OK,DOWN)
        assertEquals(BoogieMode.MOVE, game.mode)
        val data = checkNotNull(game.save())
        assertTrue(data.size < 1024)
        val restored = checkNotNull(BoogieGame.restore(data, lessons))
        assertEquals("R2(AB)", restored.moving?.save())
        assertEquals(2, restored.level)
        assertEquals(game.row, restored.row)
        restored.key(BACK)
        assertEquals("R2(AB)C", restored.program.joinToString("") { it.save() })
        val moved = checkNotNull(BoogieGame.restore(data, lessons))
        moved.key(OK)
        assertEquals("CR2(AB)", moved.program.joinToString("") { it.save() })
    }

    @Test fun restoredFreestyleKeepsStageEditorFocusAndPendingCount() {
        game.open(0, free = true, stage = 3)
        add('R')
        keys(UP, RIGHT, RIGHT)
        val restored = checkNotNull(BoogieGame.restore(game.save(), lessons))
        assertTrue(restored.freestyle)
        assertEquals(3, restored.lesson.stage)
        assertEquals(game.editCount, restored.editCount)
        restored.key(OK)
        assertEquals("R4()", restored.program.single().save())
        repeat(8) { restored.key(DOWN) }
        assertEquals(BoogieMode.START, restored.mode)
        val start = checkNotNull(BoogieGame.restore(restored.save(), lessons))
        start.key(UP)
        assertEquals(BoogieMode.TOOLS, start.mode)
        assertEquals(start.lesson.tools.lastIndex, start.tool)
    }

    @Test fun restoredPerformanceWaitsForResumeAndDoesNotLoseTimingOrResult() {
        keys(OK, OK)
        applyCode("AB")
        keys(PLAY)
        game.advance(2400)
        val restored = checkNotNull(BoogieGame.restore(game.save(), lessons))
        assertEquals(BoogieMode.OPTIONS, restored.mode)
        restored.advance(60000)
        assertEquals(game.musicMillis, restored.musicMillis)
        restored.key(OK)
        assertEquals(BoogieMode.RUN, restored.mode)
        assertSame(restored.program.first(), restored.current?.block)
        restored.advance(60000)
        restored.key(DOWN)
        val result = checkNotNull(BoogieGame.restore(restored.save(), lessons))
        assertEquals(BoogieMode.RESULT, result.mode)
        assertEquals(1, result.option)
        assertTrue(result.won)
        assertEquals(restored.result, result.result)
        result.key(OK)
        assertEquals(BoogieMode.TOOLS, result.mode)
    }

    @Test fun interruptedDemoKeepsIntroAndInvalidStateFallsBackToFreshStart() {
        game.open(6)
        game.advance(2100)
        game.pausePerformance()
        keys(DOWN, DOWN, DOWN, OK)
        val data = checkNotNull(game.save())
        val restored = checkNotNull(BoogieGame.restore(data, lessons))
        assertTrue(restored.muted)
        assertTrue(restored.demo)
        assertEquals(game.routine, restored.routine)
        assertEquals(game.option, restored.option)
        assertNull(BoogieGame.restore(data.copyOf(data.size - 1), lessons))
        data[8] = (data[8].toInt() xor 1).toByte()
        assertNull(BoogieGame.restore(data, lessons))
        assertNull(GameCheckpoint.save("test") { it.write(ByteArray(100_000)) })
    }
}
