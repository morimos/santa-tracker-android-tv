package com.google.android.apps.santatracker.village

import org.junit.Assert.*
import org.junit.Test

class VillageModelTest {
    @Test fun focusedCardSettlesInsteadOfLooping() {
        assertEquals(0f,cardPose(0,0f,1f))
        assertEquals(1f,cardPose(500,0f,1f))
        assertEquals(1f,cardPose(3_200,0f,1f))
        assertEquals(.5f,cardPose(50,1f,0f),.001f)
        assertEquals(0f,cardPose(750,1f,0f))
    }
    @Test fun allControlsReachableAndReturnToStart() {
        val todo = ArrayDeque<VillageModel>()
        data class State(val focus: Stop, val page: Int, val column: Int, val workshop: Stop, val left: Stop)
        val states = mutableSetOf<State>()
        todo.add(VillageModel())
        while(todo.isNotEmpty()){
            val m=todo.removeFirst()
            if(!states.add(State(m.focus,m.page,m.column,m.workshopFocus,m.workshopLeft))) continue
            for(direction in Way.values()) {
                todo.add(VillageModel(m.focus,m.page,m.column,m.workshopFocus,m.workshopLeft).apply { select(m.move(direction)) })
            }
            repeat(5) { m.back()?.let(m::select) }
            assertEquals(Stop.PLAY,m.focus)
            assertNull(m.back())
        }
        assertEquals(Stop.values().toSet(),states.map { it.focus }.toSet())
    }
    @Test fun downAndBackPreserveColumn() {
        for(i in 0..2) {
            val m=VillageModel()
            m.select(films[i])
            m.select(m.move(Way.DOWN))
            assertEquals(stationCards[i],m.focus)
            assertEquals(films[i],m.back())
            assertEquals(films[i],m.move(Way.UP))
        }
    }
    @Test fun lastSectionHasReturnButton() {
        val m=VillageModel()
        m.select(Stop.BOOK)
        assertEquals(Stop.RAILROAD,m.move(Way.DOWN))
        m.select(Stop.RAILROAD)
        assertEquals(Stop.SNOWBALL,m.move(Way.DOWN))
        m.select(Stop.SNOWBALL)
        assertEquals(Stop.TOP,m.move(Way.DOWN))
        m.select(Stop.TOP)
        assertEquals(Stop.SNOWBALL,m.move(Way.UP))
        assertEquals(RETURN_Y+72f,m.camera()+VH)
        m.select(Stop.PLAY)
        assertEquals(0f,m.camera())
    }
    @Test fun countdownRoundsUpAndStopsAtZero() {
        assertEquals(listOf("00","00","00","00"),countdown(-1))
        assertEquals(listOf("00","00","00","01"),countdown(1))
        assertEquals(listOf("05","01","02","03"),countdown(5*86400000L+3723000L))
        assertEquals("364",countdown(364*86400000L).first())
    }
    @Test fun scrollFollowsVisibilityAndWebCurve() {
        val start=TRANSIT.toFloat()
        assertEquals(0f,scrollProgress(start-VH,start,1440f),.001f)
        assertEquals(.5f,scrollProgress(start+270,start,1440f),.001f)
        assertEquals(1f,scrollProgress(start+1440,start,1440f),.001f)
        assertTrue(scrollProgress(start,start,1440f) < scrollProgress(start+120,start,1440f))
    }
}
