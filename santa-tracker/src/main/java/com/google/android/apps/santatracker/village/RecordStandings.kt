// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

internal data class RecordPlayer(val name: String = "", val elf: Int = -1) {
    companion object {
        const val LIMIT = 12

        fun nickname(input: String): String {
            val text = input.filterNot {
                it.isISOControl() || it.category == CharCategory.FORMAT ||
                    it.category == CharCategory.LINE_SEPARATOR || it.category == CharCategory.PARAGRAPH_SEPARATOR
            }.trim()
            return text.substring(0, text.offsetByCodePoints(0, minOf(LIMIT, text.codePointCount(0, text.length))))
        }
    }
}

internal data class RecordEntry(val id: Long, val value: Int, val player: RecordPlayer = RecordPlayer())

/** First to reach a tied score keeps their place. One row per qualifying attempt. */
internal fun RecordBoard.rank(entries: List<RecordEntry>): List<RecordEntry> {
    val order = compareBy<RecordEntry> { if (timed) it.value else -it.value }.thenBy { it.id }
    return entries.filter { it.value > 0 }.distinctBy { it.id }.sortedWith(order).take(5)
}

// One bounded preference per board. A nickname may contain punctuation, including '|'.
internal fun encodeRecords(rows: List<RecordEntry>) = rows.joinToString("\n") {
    "${it.id}|${it.value}|${it.player.elf}|${RecordPlayer.nickname(it.player.name)}"
}

internal fun RecordBoard.decodeRecords(raw: String): List<RecordEntry> = rank(raw.lines().mapNotNull { line ->
    val parts = line.split('|', limit = 4)
    if (parts.size != 4) return@mapNotNull null
    val id = parts[0].toLongOrNull()?.takeIf { it >= 0L } ?: return@mapNotNull null
    val value = parts[1].toIntOrNull() ?: return@mapNotNull null
    val elf = parts[2].toIntOrNull()?.takeIf { it in -1..5 } ?: -1
    RecordEntry(id, value, RecordPlayer(RecordPlayer.nickname(parts[3]), elf))
})

internal data class Placement(val score: RoundScore, val id: Long, val rank: Int, val best: Int, val previous: Int)

/** Rank both duelists together. The same run ID links Penguin Dash's two independent boards. */
internal fun rankRound(
    scores: List<RoundScore>, firstId: Long,
    read: (RecordBoard) -> List<RecordEntry>,
    write: (RecordBoard, List<RecordEntry>) -> Unit
): List<Placement> = scores.groupBy { it.board }.flatMap { (board, group) ->
    val before = read(board)
    val entries = group.map { RecordEntry(firstId + it.player, it.value) }
    val after = board.rank(before + entries)
    if (after != before) write(board, after)
    group.mapIndexed { index, score ->
        val entry = entries[index]
        Placement(score, entry.id, after.indexOf(entry) + 1, after.first().value, before.firstOrNull()?.value ?: 0)
    }
}
