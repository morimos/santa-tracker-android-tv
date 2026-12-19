/* Apache-2.0. Native adaptation of Google Santa Tracker Web, static/scenes/translations.
 * Copyright 2015 Google Inc. All rights reserved. Copyright 2020 Google LLC. */
package com.google.android.apps.santatracker.village

import java.io.InputStream
import java.util.Locale
import kotlin.random.Random

/** The Web scene has its own language list, independent of the app interface. */
internal class PhraseTable private constructor(val languages: List<String>, val rows: List<List<String>>) {
    fun text(phrase: Int, code: String) = rows[phrase][languages.indexOf(code)]

    fun detected(tag: String): String? {
        val code = when (tag) {
            "zh-HK" -> "zh-TW"
            "zh-CN", "zh-TW" -> tag
            else -> tag.substringBefore('-')
        }
        return code.takeIf { it in languages && it != ELVISH }
    }

    companion object {
        const val ELVISH = "elvish"
        fun read(input: InputStream): PhraseTable {
            val lines = input.bufferedReader().useLines { seq -> seq.map { it.split('\t') }.toList() }
            val codes = lines.first()
            val rows = lines.drop(1)
            require(codes.distinct().size == codes.size && ELVISH in codes && "en" in codes)
            require(rows.size == 4 && rows.all { it.size == codes.size && it.none(String::isBlank) })
            return PhraseTable(codes, rows)
        }
    }
}

internal enum class TranslationKey { LEFT, RIGHT, UP, DOWN, OK, BACK }
internal enum class TranslationFocus { PLAY, FROM, TO, SHUFFLE }
internal enum class TranslationAction { UPDATE, LISTEN, EXIT }

internal data class TranslationState(
    val source: String, val target: String, val phrase: Int,
    val focus: TranslationFocus, val cursor: Int
)

internal class TranslationsModel(
    val table: PhraseTable, tag: String, saved: TranslationState? = null,
    private val random: Random = Random.Default
) {
    val detected = table.detected(tag)
    var source = saved?.source ?: detected ?: "en"
        private set
    var target = saved?.target ?: randomLanguage(source)
        private set
    var phrase = saved?.phrase ?: 0
        private set
    var focus = saved?.focus ?: TranslationFocus.PLAY
        private set
    var cursor = saved?.cursor ?: -1
        private set
    val choosing get() = cursor >= 0
    val selected get() = if (focus == TranslationFocus.FROM) source else target
    fun state() = TranslationState(source, target, phrase, focus, cursor)

    private fun randomLanguage(previous: String) =
        table.languages.filterNot { it == source || it == previous }.random(random)

    private fun choose(key: TranslationKey) {
        val last = table.languages.lastIndex
        when (key) {
            TranslationKey.UP -> cursor = if (cursor == 0) last else cursor - 1
            TranslationKey.DOWN -> cursor = if (cursor == last) 0 else cursor + 1
            TranslationKey.LEFT -> cursor = (cursor - 5).coerceAtLeast(0)
            TranslationKey.RIGHT -> cursor = (cursor + 5).coerceAtMost(last)
            TranslationKey.OK -> {
                if (focus == TranslationFocus.FROM) source = table.languages[cursor]
                else target = table.languages[cursor]
                cursor = -1
            }
            TranslationKey.BACK -> cursor = -1
        }
    }

    fun handle(key: TranslationKey): TranslationAction {
        if (choosing) {
            choose(key)
        } else if (focus == TranslationFocus.PLAY) {
            when (key) {
                TranslationKey.LEFT -> phrase = Math.floorMod(phrase - 1, table.rows.size)
                TranslationKey.RIGHT -> phrase = (phrase + 1) % table.rows.size
                TranslationKey.UP -> focus = TranslationFocus.TO
                TranslationKey.DOWN -> Unit
                TranslationKey.OK -> return TranslationAction.LISTEN
                TranslationKey.BACK -> return TranslationAction.EXIT
            }
        } else {
            when (key) {
                TranslationKey.LEFT -> focus = if (focus == TranslationFocus.SHUFFLE)
                    TranslationFocus.TO else TranslationFocus.FROM
                TranslationKey.RIGHT -> focus = if (focus == TranslationFocus.FROM)
                    TranslationFocus.TO else TranslationFocus.SHUFFLE
                TranslationKey.UP -> Unit
                TranslationKey.DOWN -> focus = TranslationFocus.PLAY
                TranslationKey.OK -> if (focus == TranslationFocus.SHUFFLE) {
                    target = randomLanguage(target)
                    phrase = (phrase + random.nextInt(1, table.rows.size)) % table.rows.size
                } else cursor = table.languages.indexOf(selected)
                TranslationKey.BACK -> return TranslationAction.EXIT
            }
        }
        return TranslationAction.UPDATE
    }
}

/** Never substitute a network voice, a download candidate, or the user's default language. */
internal fun matchesLocalVoice(code: String, locale: Locale, network: Boolean, missing: Boolean): Boolean {
    if (network || missing || code == PhraseTable.ELVISH) return false
    if (code == "no") return locale.language == "no" || locale.language == "nb"
    if (!code.startsWith("zh-")) return code == locale.language
    if (locale.language != "zh") return false
    return when (locale.script) {
        "Hans" -> code == "zh-CN"
        "Hant" -> code == "zh-TW"
        else -> locale.country == code.substringAfter('-')
    }
}
