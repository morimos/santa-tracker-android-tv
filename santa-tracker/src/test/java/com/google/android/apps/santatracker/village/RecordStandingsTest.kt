// SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import org.junit.Assert.*
import org.junit.Test

class RecordStandingsTest {
    private val boards = mutableMapOf<RecordBoard, List<RecordEntry>>()
    private fun save(id: Long, vararg scores: RoundScore) =
        rankRound(scores.toList(), id, { boards[it].orEmpty() }, { k, v -> boards[k] = v })

    @Test fun bestFiveKeepFirstTieAndRejectSixth() {
        val board = RecordBoard(Stop.MATCHING)
        for (i in 1..5) save(i.toLong(), RoundScore(board, i * 10))
        assertEquals(0, save(6, RoundScore(board, 10)).first().rank)
        assertEquals(2, save(7, RoundScore(board, 50)).first().rank)
        assertEquals(listOf(5L,7L,4L,3L,2L), boards.getValue(board).map { it.id })
        assertEquals(1, save(8, RoundScore(board, 51)).first().rank)
    }

    @Test fun bestTimesHaveReverseOrderAndTheSameRunCanPlaceTwice() {
        val points = RecordBoard(Stop.DASH)
        val time = points.copy(timed = true)
        val first = save(30, RoundScore(points, 100), RoundScore(time, 108000))
        assertEquals(first[0].id, first[1].id)
        val second = save(33, RoundScore(points, 75), RoundScore(time, 94000))
        assertEquals(listOf(2, 1), second.map { it.rank })
        assertEquals(listOf(100, 94000), second.map { it.best })
        assertEquals(1, second.distinctBy { it.id }.size)
        assertEquals(listOf("Points #2", "Time #1"), second.map { it.dashCaption("Points", "Time") })
        repeat(3) { save(36L + it, RoundScore(points, 100)) }
        val timeOnly = save(40, RoundScore(points, 30), RoundScore(time, 93000))
        assertEquals(listOf("Points", "Time #1"), timeOnly.map { it.dashCaption("Points", "Time") })
    }

    @Test fun secondDuelistCanDisplaceFirstInSameUpdate() {
        val board = RecordBoard(Stop.BUILD, 1)
        repeat(4) { save(it.toLong(), RoundScore(board, 12)) }
        val places = save(100, RoundScore(board, 8, 1), RoundScore(board, 9, 2))
        assertEquals(listOf(0, 5), places.map { it.rank })
        assertNotEquals(places.first().id, places.last().id)
    }

    @Test fun nicknamesHaveABoundAndBadRowsAreIgnored() {
        val board = RecordBoard(Stop.SKI)
        val entries = listOf(RecordEntry(10, 100, RecordPlayer("Ä🦊|星", 3)), RecordEntry(12, 4))
        assertEquals(entries, board.decodeRecords("broken\n-1|12|2|a\n" + encodeRecords(entries)))
        assertEquals("🦊".repeat(12), RecordPlayer.nickname("🦊".repeat(20)))
        assertEquals("Susi", RecordPlayer.nickname(" S\nu\u202esi "))
    }

    @Test fun allBoardsStayBoundedThroughManyRoundsAndReloads() {
        for (board in RecordBoard.games.flatMap(RecordBoard::forGame)) {
            var rows = emptyList<RecordEntry>()
            val values = (1..200).map { (it * 13) % 97 + 1 }
            for ((id, value) in values.withIndex()) {
                rows = board.rank(rows + RecordEntry(id.toLong(), value, RecordPlayer("Alex", id % 6)))
                assertTrue(rows.size <= 5)
            }
            val decoded = board.decodeRecords(encodeRecords(rows))
            assertEquals(rows, decoded)
            val sorted = if (board.timed) values.sorted() else values.sortedDescending()
            assertEquals(sorted.take(5), decoded.map { it.value })
        }
    }
}
