/* Licensed under Apache-2.0. Topics and card order adapted from
 * Google Santa Tracker Web, Copyright 2020 Google LLC, familyguide/js/strings.js. */
package com.google.android.apps.santatracker.village

/** Each topic keeps its own selection. The final row opens the original TV instructions. */
internal class FamilyGuide(initialRow: Int = 0, selections: IntArray? = null) {
    data class Card(val stop: Stop, val id: String) {
        val description = if (stop == Stop.TRADITIONS) "family_traditions" else "familyguide_card_${id}_body"
    }
    companion object {
        val topics = listOf(
            listOf(Card(Stop.CODE, "01"), Card(Stop.BOOGIE, "03")),
            listOf(Card(Stop.TRADITIONS, "04"), Card(Stop.TRANSLATIONS, "05"), Card(Stop.MERCATOR, "06")),
            listOf(Card(Stop.CANVAS, "09"), Card(Stop.SNOWBOX, "10"), Card(Stop.ELF, "11"), Card(Stop.SELFIE, "12")),
            listOf(Card(Stop.BOOK, "16"))
        )
    }

    var row = initialRow.coerceIn(0, topics.size)
        private set
    private val columns = IntArray(topics.size) {
        (selections?.getOrNull(it) ?: 0).coerceIn(0, topics[it].lastIndex)
    }
    val card get() = topics.getOrNull(row)?.get(columns[row])
    fun selections() = columns.copyOf()

    fun move(way: Way): Boolean {
        when (way) {
            Way.UP -> if (row > 0) row-- else return false
            Way.DOWN -> if (row < topics.size) row++ else return false
            Way.LEFT -> if (row < topics.size && columns[row] > 0) columns[row]-- else return false
            Way.RIGHT -> if (row < topics.size && columns[row] < topics[row].lastIndex) columns[row]++ else return false
        }
        return true
    }
}
