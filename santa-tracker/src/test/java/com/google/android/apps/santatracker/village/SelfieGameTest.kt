package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.village.SelfieKey.*
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class SelfieGameTest {
    private fun SelfieGame.send(vararg keys:SelfieKey) { keys.forEach { press(it) } }
    private fun select(index:Int):SelfieGame {
        val g=SelfieGame()
        if(index>=16) g.send(UP,RIGHT,OK)
        repeat(index%16/4) {g.press(DOWN)}
        repeat(index%4) {g.press(RIGHT)}
        g.press(OK)
        if(index==12) g.press(OK)
        return g
    }

    @Test fun everyOriginalToolWorksWithArrowsAndOk() {
        for(i in 0..29) {
            val g=select(i)
            assertEquals(SelfieArea.EDIT,g.area)
            assertEquals(i,g.tool.ordinal)
            assertEquals(if(i>=16) SelfieAction.PLACE else SelfieAction.START,g.press(OK))
            g.send(LEFT,LEFT,LEFT)
            assertEquals(i<16,g.active)
            if(i>=16) assertEquals(1,g.beard.points.count {it.ornament==i-15})
            if(i in 4..12) assertTrue(g.beard.points.any {it.tint!=0})
            if(i in 13..15) assertTrue(g.beard.points.any {it.pattern==i-12})
            if(i<16) assertEquals(SelfieAction.STOP,g.press(OK))
            g.press(BACK)
            assertEquals(SelfieArea.TOOLS,g.area)
            assertEquals(i,g.index)
            assertEquals(SelfieAction.EXIT,g.press(BACK))
        }
    }
    @Test fun pressAndHoldHaveNoGapsAndBackAlwaysStops() {
        val g=select(4)
        g.press(OK)
        repeat(5) {g.press(LEFT)}
        g.move(RIGHT,240f)
        for(x in 500..740 step 20) assertEquals(1,g.beard.closest(x.toFloat(),870f,false)!!.tint)
        g.press(BACK)
        assertFalse(g.active)
        assertEquals(SelfieArea.TOOLS,g.area)
        g.send(OK,OK,MENU)
        assertFalse(g.active)
        assertEquals(SelfieArea.ACTIONS,g.area)
    }
    @Test fun meshFallsRegrowsAndStaysFiniteUnderWind() {
        val g=select(0)
        val points=g.beard.points
        assertEquals(645,points.size)
        assertEquals(47,points.drop(598).count {it.root})
        val cut=g.beard.closest(600f,870f,true)!!
        g.press(OK); repeat(120) {g.tick()}
        assertFalse(cut.drawn)
        g.send(BACK,RIGHT,OK,OK)
        assertTrue(cut.attached && cut.drawn)
        g.send(BACK,RIGHT,RIGHT,OK,OK)
        val free=points[23*20+5]
        repeat(200) {g.tick()}
        assertTrue(abs(free.x-free.u)>5)
        assertTrue(points.all {it.x.isFinite() && it.y.isFinite()})
        g.stop()
        assertFalse(g.active)
    }
    @Test fun customLimitCountsOnlyColorsOnVisibleHair() {
        val b=SelfieBeard()
        for(i in 0..11) b.points[i].tint=-1-i
        assertFalse(b.canUse(-13))
        assertTrue(b.canUse(-12))
        b.points[0].attached=false
        assertTrue(b.canUse(-13))
        assertEquals(-1,SelfieGame.colorAt(0,0))
        assertEquals(0xff000000.toInt(),SelfieGame.colorAt(0,20))
    }
    @Test fun draftsRememberDecorOffsetsPatternsColorsAndCuts() {
        val g=select(16)
        g.press(OK)
        val b=g.beard
        b.stroke(SelfieTool.WAVE,760f,870f,160f,0f,-1)
        b.stroke(SelfieTool.BLUE,740f,870f,140f,0f,-1)
        b.stroke(SelfieTool.CLIP,520f,870f,0f,0f,-1)
        val saved=b.encode()
        val restored=SelfieBeard()
        restored.restore(saved)
        assertEquals(saved,restored.encode())
        assertTrue(restored.points.any {it.ornament==1})
        assertTrue(restored.points.any {it.waveLinks!=0})
        assertTrue(restored.points.any {!it.attached})
        restored.stroke(SelfieTool.CLEAN,760f,870f,160f,0f,-1)
        assertTrue(restored.points.none {it.tint!=0 || it.pattern!=0 || it.ornament!=0})
        restored.restore(saved.take(80))
        assertTrue(restored.points.all {it.attached && it.tint==0})
    }
    @Test fun photoAndResetNeedExplicitConfirmationEvenWithoutMenuButton() {
        val g=SelfieGame()
        g.send(RIGHT,RIGHT,RIGHT,RIGHT)
        assertEquals(SelfieAction.CAPTURE,g.press(OK))
        assertEquals(SelfieAction.CLOSE,g.press(OK))
        g.send(OK,RIGHT)
        assertEquals(SelfieAction.SAVE,g.press(OK))
        g.closeDialog()
        g.beard.points[0].tint=1
        g.send(UP,OK,OK)
        assertEquals(1,g.beard.points[0].tint)
        g.send(OK,RIGHT,OK)
        assertEquals(0,g.beard.points[0].tint)
    }
    @Test fun ornamentsAreSingleActionsAndCannotFloatOffTheFace() {
        val g=select(22)
        repeat(50) {g.press(LEFT)}
        assertEquals(SelfieAction.MISS,g.press(OK))
        assertTrue(g.beard.points.none {it.ornament!=0})
        g.move(RIGHT,330f)
        assertEquals(SelfieAction.PLACE,g.press(OK))
        repeat(80) {g.tick()}
        assertEquals(1,g.beard.points.count {it.ornament!=0})
    }
    @Test fun handAndLifecycleStopDoNotLeaveALatchedAction() {
        val g=SelfieGame()
        g.send(MENU,DOWN,OK,OK)
        assertEquals(SelfieTool.HAND,g.tool)
        g.send(DOWN,DOWN,DOWN,RIGHT)
        g.tick()
        g.stop()
        assertFalse(g.active)
        g.press(BACK)
        assertEquals(SelfieArea.ACTIONS,g.area)
        g.press(LEFT)
        assertEquals(SelfieTool.CLIP,g.tool)
    }
}
