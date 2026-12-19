/* Copyright 2026 Weihnachtsdorf TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.village.BounceKey.*
import java.io.File
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class BounceTest {
    private val levels = File("src/main/assets/presentbounce/levels.txt").reader().use { BounceLevel.read(it) }
    private val game = BounceGame(levels,false)
    private fun press(vararg keys: BounceKey) = keys.forEach { game.key(it) }
    private fun advance(count: Int) = repeat(count) { game.tick() }
    private fun belt(x: Int,y: Int,angle: Int = 0,dir: Int = 1) = Part(Tool.BELT,x,y,angle,dir)
    private fun spring(x: Int,y: Int,angle: Int = 0) = Part(Tool.SPRING,x,y,angle)

    private fun moveTo(x: Int,y: Int) {
        val p = game.draft!!
        repeat(abs(x-p.x)/5) { press(if (p.x < x) RIGHT else LEFT) }
        repeat(abs(y-p.y)/5) { press(if (p.y < y) DOWN else UP) }
    }

    /** Exercise only the TV keys, including selection, rotation and confirmation. */
    private fun place(goal: Part) {
        repeat(game.dropSlot+1) { if (game.tool != goal.tool) press(RIGHT) }
        assertEquals(goal.tool,game.tool)
        press(OK)
        if (goal.degrees != 0) {
            // Rotate in open space first, then carry the angled piece through narrow gaps.
            val clear = (200..1400 step 100).flatMap { x -> (200..700 step 100).map { y ->
                goal.copy(x=x,y=y)
            } }.first { game.world.fits(it) && game.world.fits(it.copy(degrees=0)) }
            moveTo(clear.x,clear.y)
            press(OK,OK,DOWN,OK)
            assertEquals(BounceMode.ROTATE,game.mode)
            repeat(abs(goal.degrees)) { press(if (goal.degrees < 0) LEFT else RIGHT) }
            press(OK,OK,OK)
        }
        moveTo(goal.x,goal.y)
        assertTrue("Level ${game.number} at $goal",game.valid)
        press(OK)
        if (goal.direction == -1) press(OK,DOWN,DOWN,OK)
        assertEquals(goal,game.selection)
    }

    @Test fun allTenBoardsFinishWithRemoteInputAndTheRealPhysics() {
        val layouts = listOf(
            listOf(belt(530,430)),
            listOf(spring(290,485,32),belt(720,395,9)),
            listOf(spring(300,715,41)),
            listOf(belt(1060,295,-12)),
            listOf(spring(455,545,38)),
            listOf(belt(1125,345,-21,-1),spring(480,510)),
            listOf(spring(280,565,29)),
            listOf(spring(255,590,8)),
            listOf(spring(795,360,-46),belt(655,620,0,-1)),
            listOf(spring(385,640,7),belt(755,500,-46),spring(1165,570,12))
        )
        assertEquals(10,levels.size)
        assertEquals(List(10) { it >= 6 },levels.map { it.square })
        layouts.forEachIndexed { index,parts ->
            assertEquals(index+1,game.number)
            parts.forEach(::place)
            val before = game.score
            press(UP,OK)
            assertTrue(game.world.falling)
            repeat(450) { if (game.mode == BounceMode.SELECT) game.tick() }
            assertTrue("Level ${index+1}",game.score > before)
            if (index < 9) {
                assertEquals(BounceMode.NEXT,game.mode)
                advance(105)
            }
        }
        assertEquals(BounceMode.FINISHED,game.mode)
        press(OK)
        assertEquals(1,game.number)
        assertEquals(0,game.score)
    }

    @Test fun cancelDoesNotConsumeInventoryOrChangeExistingPart() {
        press(OK,RIGHT,BACK)
        assertEquals(1,game.belts)
        place(belt(540,450))
        assertEquals(0,game.belts)
        press(OK,OK,DOWN,BACK)
        assertEquals(belt(540,450),game.selection)
        press(OK,DOWN,OK,LEFT,BACK)
        assertEquals(belt(540,450),game.selection)
        press(UP,OK)
        advance(300)
        assertTrue(game.score>0)
    }

    @Test fun invalidPlacementKeepsTheToolInHand() {
        press(OK)
        moveTo(640,700)
        press(OK)
        assertFalse(game.valid)
        assertTrue(game.error>0)
        assertTrue(game.parts.isEmpty())
        assertFalse(game.world.fits(spring(400,85)))
        moveTo(540,450)
        press(OK)
        assertFalse(game.world.fits(spring(540,450)))
        assertEquals(1,game.parts.size)
    }

    @Test fun heldDirectionsAccelerateAndHeldOkDoesNotDoubleConfirm() {
        press(OK)
        val start = game.draft!!
        game.key(RIGHT,1)
        game.key(RIGHT,10)
        game.key(OK,1)
        assertEquals(start.x+45,game.draft!!.x)
        press(LEFT)
        assertEquals(start.x+40,game.draft!!.x)
        repeat(75) { game.key(LEFT,12) }
        assertEquals(190,game.draft!!.x)
    }

    @Test fun missingTheBowlAllowsAnotherDropAndEditingClearsFlight() {
        press(UP,OK)
        advance(120)
        assertTrue(game.missed)
        assertEquals(0,game.score)
        press(OK)
        advance(9)
        assertTrue(game.world.y>0)
        press(OK)
        assertEquals(0f,game.world.y,0f)
        press(DOWN,OK)
        assertFalse(game.world.falling)
    }

    @Test fun pauseSilenceRestartAndExitWorkWithBasicKeys() {
        press(BACK,DOWN,DOWN,DOWN,OK)
        assertTrue(game.muted)
        advance(60)
        assertEquals(0,game.ticks)
        press(BACK,OK,OK,BACK,DOWN,OK)
        assertEquals(1,game.belts)
        assertTrue(game.parts.isEmpty())
        press(MENU,DOWN,DOWN,DOWN,DOWN,OK)
        assertTrue(game.exit)
    }

    @Test fun switchingTheBeltTwiceRestoresMotionAndScoresOnlyOnce() {
        place(belt(540,450,0,-1))
        press(UP,OK)
        advance(360)
        assertEquals(0,game.score)
        press(LEFT,OK,DOWN,DOWN,OK)
        assertEquals(1,game.selection!!.direction)
        press(UP,OK)
        while (game.mode == BounceMode.SELECT && game.ticks<800) game.tick()
        assertEquals(BounceMode.NEXT,game.mode)
        val points = game.score
        assertEquals((90000.0/game.ticks + 50.5).toInt(),points)
        game.pause()
        assertEquals(BounceMode.PAUSE,game.mode)
        press(DOWN,OK)
        assertEquals(2,game.number)
        assertEquals(points,game.score)
    }

    @Test fun restoreDraftOrFlightAndResumeExactlyOnce() {
        place(belt(540,450))
        press(OK,DOWN,OK,RIGHT,MENU)
        val copy = BounceGame(levels,true)
        copy.restore(game.save())
        copy.key(BACK)
        assertEquals(BounceMode.ROTATE,copy.mode)
        assertEquals(1,copy.draft!!.degrees)
        copy.key(BACK)
        copy.key(UP)
        copy.key(OK)
        repeat(80) { copy.tick() }
        game.restore(copy.save())
        assertEquals(copy.world.x,game.world.x,.001f)
        assertEquals(copy.world.y,game.world.y,.001f)
        advance(240)
        assertEquals(2,game.number)
        assertTrue(game.score>0)
    }
}
