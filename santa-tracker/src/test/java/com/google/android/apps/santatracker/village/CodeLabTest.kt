/* Copyright 2026 Weihnachtsdorf TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.village

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class CodeLabTest {
    private val levels=File("src/main/assets/codelab/levels.txt").reader().use { CodeMaze.read(it) }
    private val game=CodeLabGame(levels)
    private fun keys(input:String) {
        for(c in input.filterNot(Char::isWhitespace)) game.key(when(c) {
            'u' -> LabKey.UP
            'd' -> LabKey.DOWN
            'l' -> LabKey.LEFT
            'r' -> LabKey.RIGHT
            'o' -> LabKey.OK
            'b' -> LabKey.BACK
            'p' -> LabKey.PLAY
            else -> error("Unknown key")
        })
    }
    private fun settle() {
        repeat(400) { if(game.mode==LabMode.RUN) game.advance(100) }
        assertEquals(LabMode.RESULT,game.mode)
    }

    @Test fun mapHasTwelveValidStartsAndGoals() {
        assertEquals(12,levels.size)
        levels.forEach {
            assertTrue(it.free(it.startX,it.startY))
            assertTrue(it.free(it.goalX,it.goalY))
            assertTrue(it.tiles.size==14 && it.tiles.all { row -> row.length==8 })
            assertFalse(it.free(7,3))
            assertFalse(it.free(3,-1))
            assertFalse(it.free(3,12))
        }
    }

    @Test fun solveEveryChallengeWithOnlyArrowsAndOk() {
        // Puzzle slots are chosen with Up/Down. In mazes each row below ends on Start.
        val remote=listOf(
            "odooo", "oddoodooo", "orro", "ooddorro", "ooooorro", "oorrroro",
            "oddddorrodddo rdluuuooddddorroddo rdluuorro", "dodddorodddo rdldorroorro",
            "ddddorrooddorro", "ddddoodddouuuooddouuoorro",
            "ddddoorro","dddodororro","ddddororro","ddddorodddddoorro")
        val programs=listOf("!NN","NNW","NNNNN","R5(N)","NR4(E)NNR4(W)N","SR3(E)R4(N)",
            "R4(NW)","R2(ENNWNN)","J1N","EJ2N","J2N","R3(J1N)")
        remote.forEachIndexed { index,seq ->
            assertEquals(index+1,game.level)
            keys(seq)
            if(!game.puzzle) assertEquals("Task "+game.level,programs[index-2],game.savedProgram())
            settle()
            assertTrue("Task "+game.level,game.run.won)
            assertFalse("Expected ideal solution at "+game.level,game.run.retry)
            keys("o")
        }
        assertTrue(game.exit)
    }

    @Test fun puzzleCanBeCancelledAndReorderedAfterWrongPlacement() {
        keys("ob")
        assertArrayEquals(intArrayOf(-1,-1),game.pieces)
        keys("oooo")
        assertEquals(LabMode.PIECES,game.mode)
        assertArrayEquals(intArrayOf(0,1),game.pieces)
        keys("odo")
        assertTrue(game.run.won)
    }

    @Test fun jumpSkipsTreesButRequiresFreeLanding() {
        val board=levels[8]
        assertTrue(board.execute(CodeBlock.read("J1N")).won)
        assertTrue(board.execute(CodeBlock.read("N")).steps.single().blocked)
        assertTrue(levels[9].execute(CodeBlock.read("J2N")).steps.single().blocked)
        assertTrue(levels[11].execute(CodeBlock.read("R2(J2N)")).steps.single().blocked)
        assertTrue(levels[11].execute(CodeBlock.read("R3(J1N)")).won)
    }

    @Test fun errorsGiveSpecificWebHintsAndStopAtFirstCollision() {
        val board=levels.first()
        assertEquals("result-too-few-blocks-fail",board.execute(CodeBlock.read("N")).message)
        val missing=board.execute(CodeBlock.read("WS"))
        assertEquals('N',missing.missing)
        assertEquals("result-missing-block-fail",missing.message)
        assertEquals("result-generic-fail",board.execute(CodeBlock.read("WNNNN")).message)
        assertTrue(board.execute(CodeBlock.read("WWNN")).steps.last().blocked)
        assertEquals(2,board.execute(CodeBlock.read("WWNN")).steps.size)
        assertEquals("result-empty-repeat-fail",levels[3].execute(CodeBlock.read("R2()")).message)
    }

    @Test fun alternativeSuccessCanImproveOrAdvance() {
        val extra=levels.first().execute(CodeBlock.read("NNWWW"))
        assertEquals(2,extra.steps.size)
        assertTrue(extra.won && extra.retry)
        assertEquals("result-too-many-blocks-success",extra.message)
        val noLoop=levels[3].execute(CodeBlock.read("NNNNN"))
        assertTrue(noLoop.won && noLoop.retry)
        assertEquals("result-missing-block-success",noLoop.message)
    }

    @Test fun failedRunAndStopKeepTheProgram() {
        game.open(3)
        keys("rro")
        settle()
        assertFalse(game.run.won)
        keys("olopb")
        assertEquals("!NN",game.savedProgram())
        assertEquals(LabMode.PROGRAM,game.mode)
        keys("p")
        settle()
        assertTrue(game.run.won)
    }

    @Test fun lockedStarterCannotBeDeleted() {
        game.open(3)
        keys("ruo")
        assertEquals(listOf(BlockAction.INSERT),game.actions)
        keys("oo")
        assertEquals("N!N",game.savedProgram())
    }

    @Test fun insertChangeReorderAndDeleteFromTheRemote() {
        game.open(4)
        keys("odo")
        assertEquals("NS",game.savedProgram())
        keys("ruooro")
        assertEquals("NW",game.savedProgram())
        keys("odouo")
        assertEquals("WN",game.savedProgram())
        keys("odddo")
        assertEquals("N",game.savedProgram())
    }

    @Test fun cancelledMovePreservesChildrenAndStateAcrossRecreation() {
        game.open(6)
        keys("odod")
        assertEquals(LabMode.MOVE,game.mode)
        val saved=game.savedProgram()
        assertEquals("R1(N)",saved)
        keys("b")
        assertEquals(saved,game.savedProgram())
        game.restore(6,intArrayOf(),saved,0,'N',false)
        assertEquals(saved,game.savedProgram())
    }

    @Test fun jumpLengthAndDirectionCanBeEdited() {
        game.open(11)
        keys("ddddorrdro")
        assertEquals("J3E",game.savedProgram())
        keys("ruoolldlo")
        assertEquals("J1N",game.savedProgram())
    }

    @Test fun emptyOrExcessiveLoopsCannotHangPlayback() {
        game.open(9)
        keys("ddddoo p")
        assertEquals(LabMode.RESULT,game.mode)
        assertFalse(game.run.won)
        assertEquals("result-empty-repeat-fail",game.run.message)
        val long=levels.first().execute(CodeBlock.read("R6(R6(R6(R6(NS))))"))
        assertEquals("limit",long.message)
        assertTrue(long.steps.isEmpty())
    }

    @Test fun walkStopsAtThePresentBeforeTheResultAppears() {
        val cues=mutableListOf<LabSound>()
        game.sound={ cues.add(it) }
        game.open(3)
        keys("bddob orro")
        repeat(8) { game.advance(100) }
        assertTrue(cues.contains(LabSound.WALK))
        assertEquals(LabSound.STOP_WALK,cues.last())
        assertEquals(LabMode.RUN,game.mode)
        settle()
        assertEquals(LabSound.SUCCESS,cues.last())
        keys("obddobop")
        settle()
        assertEquals(LabSound.SUCCESS,cues.last())
    }

    @Test fun editorLimitsLeaveTheExistingProgramIntact() {
        game.open(4)
        keys("o".repeat(65))
        assertEquals("N".repeat(64),game.savedProgram())
        assertTrue(game.hint.isNotEmpty())
        game.open(9)
        keys("ddddoo".repeat(5))
        assertEquals("R2(R2(R2(R2())))",game.savedProgram())
        assertTrue(game.hint.isNotEmpty())
    }

    @Test fun downAtLastToolReachesStartOnceAndUpRestoresTheTool() {
        game.open(3)
        keys("oddd")
        assertTrue(game.downToStart)
        keys("ddddd")
        assertEquals(LabMode.START,game.mode)
        keys("bbu")
        assertEquals(LabMode.TOOLS,game.mode)
        assertEquals(game.maze.tools.lastIndex,game.tool)
        keys("do")
        settle()
        assertTrue(game.run.won)
    }

    @Test fun downTraversesNestedInsertionsAndUpReturnsToTheSameRow() {
        game.open(6)
        keys("dd")
        assertEquals(1,game.rows[game.row].depth)
        assertFalse(game.downToStart)
        keys("d")
        assertTrue(game.downToStart)
        keys("dddu")
        assertEquals(LabMode.PROGRAM,game.mode)
        assertEquals(game.rows.lastIndex,game.row)
        keys("uru")
        assertEquals(LabMode.PROGRAM,game.mode)
        assertEquals(1,game.rows[game.row].depth)
    }

    @Test fun holdingDownInLongProgramDoesNotTriggerMenuOrChangeBlocks() {
        game.open(4)
        keys("o".repeat(12)+"r"+"u".repeat(12))
        assertEquals(0,game.row)
        keys("d".repeat(22))
        assertEquals(LabMode.START,game.mode)
        keys("u")
        assertEquals(game.rows.lastIndex,game.row)
        assertEquals("N".repeat(12),game.savedProgram())
    }

    @Test fun optionsToggleSoundRestartAndExitWithoutMenuKey() {
        game.open(4)
        keys("obddo")
        assertFalse(game.muted)
        keys("uo")
        assertEquals("",game.savedProgram())
        keys("bdddo")
        assertTrue(game.exit)
    }
}
