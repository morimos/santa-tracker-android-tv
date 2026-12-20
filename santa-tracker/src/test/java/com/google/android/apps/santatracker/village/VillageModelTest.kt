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
        data class State(val focus: Stop, val page: Int, val column: Int, val inner: Int)
        val states = mutableSetOf<State>()
        todo.add(VillageModel())
        while(todo.isNotEmpty()){
            val m=todo.removeFirst()
            if(!states.add(State(m.focus,m.page,m.column,m.playroomInner))) continue
            for(direction in Way.values()) {
                todo.add(VillageModel(m.focus,m.page,m.column,m.playroomInner).apply { select(m.move(direction)) })
            }
            repeat(villageSections.size + 1) { m.back()?.let(m::select) }
            assertEquals(Stop.PLAY,m.focus)
            assertNull(m.back())
        }
        assertEquals(Stop.values().toSet(),states.map { it.focus }.toSet())
    }
    @Test fun playroomRemembersBothMiddleCardsThroughCinemaHeaderAndRecreation() {
        assertEquals(Stop.MATCHING, VillageModel().move(Way.DOWN))
        assertEquals(Stop.BOATLOAD, VillageModel(Stop.FAMILY).move(Way.DOWN))
        assertEquals(Stop.LATLONG, VillageModel(Stop.PICK).move(Way.DOWN))
        assertEquals(listOf(Stop.BOATLOAD, Stop.MATCHING, Stop.POSTCARD, Stop.LATLONG), playroomCards)
        val below = listOf(Stop.LIGHT, Stop.LOG, Stop.LOG, Stop.PENGUIN)
        playroomCards.forEachIndexed { index, card ->
            val m = VillageModel().apply { select(card) }
            assertEquals(1, m.page)
            assertEquals(playroomCards[maxOf(0, index - 1)], m.move(Way.LEFT))
            assertEquals(playroomCards[minOf(3, index + 1)], m.move(Way.RIGHT))
            assertEquals(Stop.PLAY, m.move(Way.UP))
            assertEquals(Stop.PLAY, m.back())
            m.select(Stop.MENU)
            assertEquals(card, m.back())
            m.select(m.move(Way.DOWN))
            m.select(m.move(Way.DOWN))
            assertEquals(below[index], m.focus)
            val restored = VillageModel(m.focus, m.page, m.column, m.playroomInner)
            assertEquals(card, restored.move(Way.UP))
            assertEquals(card, restored.back())
        }
    }

    @Test fun playroomLaughCrossesFrameFortyOncePerLoopEvenOnSlowDevices() {
        assertFalse(playroomLaugh(0, 1666))
        assertTrue(playroomLaugh(1666, 1667))
        assertFalse(playroomLaugh(1667, 4000))
        assertTrue(playroomLaugh(5600, 5710))
        assertFalse(playroomLaugh(5710, 5711))
    }

    private val rows = listOf(
        listOf(Stop.LIGHT, Stop.LOG, Stop.PENGUIN),
        listOf(Stop.SELFIE, Stop.ELF, Stop.BOOK),
        listOf(Stop.CODE, Stop.GUMBALL, Stop.RAILROAD),
        listOf(Stop.PRESENT, Stop.EXPRESS, Stop.SNOWBALL),
        listOf(Stop.TRADITIONS, Stop.TRANSLATIONS, Stop.BUILD),
        listOf(Stop.SKETCH, Stop.CANVAS, Stop.SNOWBOX),
        listOf(Stop.JETPACK, Stop.SEARCH, Stop.DASH),
        listOf(Stop.SKI, Stop.GIVING, Stop.RACER),
        listOf(Stop.BOOGIE, Stop.JAM, Stop.BATTLE),
        listOf(Stop.MERCATOR, Stop.GLIDER, Stop.RUNNER)
    )

    @Test fun everyDirectionAndBackWorkFromEveryCard() {
        assertEquals(listOf(playroomCards) + rows + listOf(footerCards, collectionCards), villageSections.map { it.cards })
        rows.forEachIndexed { index, cards ->
            cards.forEachIndexed { col, card ->
                val m = VillageModel().apply { select(card) }
                assertEquals(index + 2, m.page)
                assertEquals(col, m.column)
                assertEquals(cards[maxOf(0, col - 1)], m.move(Way.LEFT))
                assertEquals(cards[minOf(2, col + 1)], m.move(Way.RIGHT))
                val up = rows.getOrNull(index - 1)?.get(col) ?: villageSections.first().cardForColumn(col)
                assertEquals(up, m.move(Way.UP))
                assertEquals(up, m.back())
                val down = rows.getOrNull(index + 1)?.get(col) ?: if (col == 2) Stop.DROP else Stop.DODGE
                assertEquals(down, m.move(Way.DOWN))
            }
        }
    }

    @Test fun everyColumnSurvivesACompleteRoundTripAndMenuJumps() {
        for (col in 0..2) {
            val m = VillageModel()
            m.select(films[col])
            m.select(Stop.PLAY)
            m.select(m.move(Way.DOWN))
            rows.forEach { cards ->
                m.select(m.move(Way.DOWN))
                assertEquals(cards[col], m.focus)
            }
            val finale = if (col == 2) Stop.DROP else Stop.DODGE
            m.select(m.move(Way.DOWN))
            assertEquals(finale, m.focus)
            m.select(m.move(Way.DOWN))
            val tile = if (col == 2) Stop.RECORDS else Stop.PICTURES
            assertEquals(tile, m.focus)
            m.select(m.move(Way.DOWN))
            assertEquals(Stop.TOP, m.focus)
            m.select(m.move(Way.UP))
            assertEquals(tile, m.focus)
            m.select(m.move(Way.UP))
            assertEquals(finale, m.focus)
            assertEquals(col, m.column)
            for (cards in rows.asReversed()) {
                m.select(m.move(Way.UP))
                assertEquals(cards[col], m.focus)
                m.select(Stop.MENU)
                assertEquals(cards[col], m.move(Way.DOWN))
                assertEquals(cards[col], m.back())
                rows.indices.forEach { assertEquals(rows[it][col], m.inPage(it + 2)) }
                m.select(m.move(Way.DOWN))
            }
            m.select(m.move(Way.UP))
            assertEquals(Stop.PLAY, m.move(Way.UP))
        }
    }

    @Test fun allCardsAndFocusRingsFitWithOneCameraPerSection() {
        for (section in villageSections) {
            val halfWidth = (section.cardWidth / 2f + 12) * CARD_FOCUS_SCALE
            val halfHeight = (section.cardHeight / 2f + 12) * CARD_FOCUS_SCALE
            section.cards.forEachIndexed { col, stop ->
                val m = VillageModel().apply { select(stop) }
                val x = section.centerX(col)
                val y = section.centerY(col) - m.camera()
                assertEquals(section.cameraY.toFloat(), m.camera(), 0f)
                assertTrue(stop.labelKey, x - halfWidth >= VW * .05f && x + halfWidth <= VW * .95f)
                assertTrue(stop.labelKey, y - halfHeight > 90 && y + halfHeight <= VH * .95f)
                if (col > 0) assertTrue(x - section.centerX(col - 1) > halfWidth * 2)
            }
        }
    }

    @Test fun switchingColumnsNeverMovesTheCameraOrChangesTheSection() {
        for (section in villageSections) {
            val m = VillageModel().apply { select(section.cards.first()) }
            val camera = m.camera()
            for (way in listOf(Way.RIGHT, Way.RIGHT, Way.RIGHT, Way.LEFT, Way.LEFT, Way.LEFT)) {
                m.select(m.move(way))
                assertTrue(m.focus in section.cards)
                assertEquals(camera, m.camera(), 0f)
            }
        }
    }

    @Test fun lastSectionHasReturnButton() {
        val m=VillageModel()
        m.select(Stop.BOOK)
        assertEquals(Stop.RAILROAD,m.move(Way.DOWN))
        m.select(Stop.RAILROAD)
        assertEquals(Stop.SNOWBALL,m.move(Way.DOWN))
        m.select(Stop.SNOWBALL)
        assertEquals(Stop.BUILD,m.move(Way.DOWN))
        m.select(Stop.BUILD)
        assertEquals(Stop.SNOWBOX,m.move(Way.DOWN))
        m.select(Stop.SNOWBOX)
        assertEquals(Stop.DASH,m.move(Way.DOWN))
        m.select(Stop.DASH)
        assertEquals(Stop.RACER,m.move(Way.DOWN))
        m.select(Stop.RACER)
        assertEquals(Stop.BATTLE,m.move(Way.DOWN))
        m.select(Stop.BATTLE)
        assertEquals(Stop.RUNNER,m.move(Way.DOWN))
        m.select(Stop.RUNNER)
        assertEquals(Stop.DROP,m.move(Way.DOWN))
        m.select(Stop.DROP)
        assertEquals(Stop.RECORDS,m.move(Way.DOWN))
        m.select(Stop.RECORDS)
        assertEquals(Stop.TOP,m.move(Way.DOWN))
        m.select(Stop.TOP)
        assertEquals(Stop.RECORDS,m.move(Way.UP))
        assertEquals(COLLECTION.toFloat(), m.camera(), 0f)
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
