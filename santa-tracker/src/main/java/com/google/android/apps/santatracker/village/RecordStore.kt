// SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.content.Context

/** All callers run on the main thread. The activity sees each edit immediately, disk writes are async. */
internal class RecordStore(context: Context) {
    private val prefs = context.getSharedPreferences("records", Context.MODE_PRIVATE)

    fun read(board: RecordBoard): List<RecordEntry> {
        val key = "top.${board.key}"
        if (prefs.contains(key)) return board.decodeRecords(prefs.getString(key, "").orEmpty())
        // A 0.65 single record remains a guest until that board is updated or cleared.
        val old = prefs.getInt(board.key, 0)
        return if (old > 0) listOf(RecordEntry(0, old)) else emptyList()
    }

    fun save(scores: List<RoundScore>): List<Placement> {
        if (scores.isEmpty()) return emptyList()
        val id = prefs.getLong("next", 1)
        val edit = prefs.edit()
        val positions = rankRound(scores, id, ::read) { board, rows ->
            edit.remove(board.key).putString("top.${board.key}", encodeRecords(rows))
        }
        if (positions.any { it.rank > 0 }) edit.putLong("next", id + 3).apply()
        return positions
    }

    fun clear(board: RecordBoard) {
        prefs.edit().remove(board.key).remove("top.${board.key}").apply()
    }

    fun clearAll() = prefs.edit().clear().apply()

    fun recent(): List<RecordPlayer> = RecordBoard.games.flatMap(RecordBoard::forGame)
        .flatMap(::read).sortedByDescending { it.id }.map { it.player }
        .filter { it.elf >= 0 || it.name.isNotEmpty() }.distinct().take(4)

    fun assign(placements: List<Placement>, id: Long, player: RecordPlayer) {
        val edit = prefs.edit()
        placements.filter { it.id == id && it.rank > 0 }.forEach { place ->
            val board = place.score.board
            val rows = read(board).map { if (it.id == id) it.copy(player = player) else it }
            edit.putString("top.${board.key}", encodeRecords(rows))
        }
        edit.apply()
    }
}

internal fun RecordPlayer.label(ui: TvText) = name.ifBlank {
    if (elf < 0) ui["record_guest"] else "${ui["record_elf"]} ${elf + 1}"
}
