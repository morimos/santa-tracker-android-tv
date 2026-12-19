/* Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0 */
package com.google.android.apps.santatracker.village

import java.io.File
import java.util.Locale
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class TranslationsTest {
    private val art = File("src/main/assets/translations")
    private val table = PhraseTable.read(art.resolve("phrases.tsv").inputStream())
    private fun model(tag: String = "de") = TranslationsModel(table, tag, random = Random(31))

    @Test fun middleKitchenCardOpensTheOriginalTable() {
        val village = VillageModel()
        repeat(5) { village.select(village.move(Way.DOWN)) }
        assertEquals(Stop.TRANSLATIONS, village.focus)
        assertEquals(Stop.TRANSLATIONS, kitchenCards[1])
        assertEquals("ar zh-CN zh-TW cs da nl elvish en fr de el hi hu it ja ko no pl pt ru sk es sv th tr",
            table.languages.joinToString(" "))
        assertEquals(listOf("Weihnachtsmann", "Ho Ho Ho", "Frohes neues Jahr", "Frohes Fest"),
            table.rows.indices.map { table.text(it, "de") })
        assertEquals("Season's Greetings", table.text(3, "en"))
        for ((i, cue) in listOf("santaclaus", "hohoho", "happynewyear", "seasonsgreetings").withIndex()) {
            assertEquals("translations_elf_" + cue, table.text(i, "elvish"))
            assertTrue(art.resolve("elf_" + i + ".png").length() > 0)
            assertTrue(File("src/main/res/raw/translation_elf_" + i + ".ogg").length() > 0)
        }
    }

    @Test fun languageDetectionHandlesRegionalVariantsAndFallback() {
        val cases = mapOf("de" to "de", "es-419" to "es", "en-GB" to "en", "pt-BR" to "pt",
            "fr-CA" to "fr", "zh-HK" to "zh-TW", "zh-CN" to "zh-CN", "ta" to "en")
        for ((tag, source) in cases) {
            val m = model(tag)
            assertEquals(tag, source, m.source)
            assertNotEquals(source, m.target)
        }
        assertNull(model("ta").detected)
    }

    @Test fun leftRightWrapAndOkReadsWithoutChangingThePair() {
        val m = model()
        val initial = m.state()
        m.handle(TranslationKey.LEFT)
        assertEquals(3, m.phrase)
        repeat(5) { m.handle(TranslationKey.RIGHT) }
        assertEquals(TranslationAction.LISTEN, m.handle(TranslationKey.OK))
        assertEquals(initial, m.state())
        assertEquals(TranslationAction.EXIT, m.handle(TranslationKey.BACK))
    }

    @Test fun bothSelectorsReachAllLanguagesAndSupportCancelAndRestore() {
        for (source in listOf(false, true)) {
            val m = model()
            m.handle(TranslationKey.UP)
            if (source) m.handle(TranslationKey.LEFT)
            val original = m.state()
            m.handle(TranslationKey.OK)
            val seen = mutableSetOf<Int>()
            repeat(25) {
                seen.add(m.cursor)
                m.handle(TranslationKey.DOWN)
            }
            assertEquals(table.languages.indices.toSet(), seen)
            repeat(5) { m.handle(TranslationKey.LEFT) }
            assertEquals(0, m.cursor)
            m.handle(TranslationKey.UP)
            assertEquals(24, m.cursor)
            m.handle(TranslationKey.DOWN)
            m.handle(TranslationKey.RIGHT)
            assertEquals(5, m.cursor)
            val restored = TranslationsModel(table, "de", m.state())
            assertEquals(TranslationAction.UPDATE, m.handle(TranslationKey.BACK))
            assertEquals(original, m.state())
            restored.handle(TranslationKey.DOWN)
            restored.handle(TranslationKey.OK)
            assertFalse(restored.choosing)
            assertEquals("elvish", restored.selected)
            if (source) assertEquals(original.target, restored.target)
            else assertEquals(original.source, restored.source)
            restored.handle(TranslationKey.DOWN)
            assertEquals(TranslationFocus.PLAY, restored.focus)
        }
    }

    @Test fun shuffleChangesBothPhraseAndTargetButPreservesSource() {
        val m = model()
        m.handle(TranslationKey.UP)
        m.handle(TranslationKey.RIGHT)
        assertEquals(TranslationFocus.SHUFFLE, m.focus)
        repeat(300) {
            val before = m.state()
            m.handle(TranslationKey.OK)
            assertNotEquals(before.target, m.target)
            assertNotEquals(before.phrase, m.phrase)
            assertNotEquals(m.source, m.target)
            assertEquals("de", m.source)
            assertTrue(m.phrase in table.rows.indices)
        }
        m.handle(TranslationKey.LEFT)
        assertEquals(TranslationFocus.TO, m.focus)
        assertEquals(TranslationAction.EXIT, m.handle(TranslationKey.BACK))
    }

    private class ReadingClock {
        private var now = 0L
        val alarms = mutableMapOf<Runnable, Long>()
        var expirations = 0
        val timer = ReadingTimer(
            { task, delay -> alarms[task] = now + delay },
            { task -> alarms.remove(task) },
            { expirations++ }
        )

        fun advance(ms: Long) {
            now += ms
            for (task in alarms.filterValues { it <= now }.keys) {
                alarms.remove(task)
                task.run()
            }
        }
    }

    @Test fun coldVoiceCanFinishAcrossTheOldEightSecondLimit() {
        val clock = ReadingClock()
        clock.timer.preparing()
        clock.advance(7_600)
        clock.timer.speaking()
        clock.advance(1_400)
        clock.timer.cancel()
        assertTrue(clock.alarms.isEmpty())
        clock.advance(60_000)
        assertEquals(0, clock.expirations)
    }

    @Test fun playbackGetsItsFullLimitEvenAfterASlowStart() {
        val clock = ReadingClock()
        clock.timer.preparing()
        clock.advance(29_999)
        assertEquals(0, clock.expirations)
        clock.timer.speaking()
        assertEquals(1, clock.alarms.size)
        clock.advance(19_999)
        assertEquals(0, clock.expirations)
        clock.advance(1)
        assertEquals(1, clock.expirations)
        assertTrue(clock.alarms.isEmpty())
    }

    @Test fun stalledPreparationExpiresOnceAndCancelledAlarmsCannotStopARetry() {
        val clock = ReadingClock()
        clock.timer.preparing()
        clock.advance(30_000)
        assertEquals(1, clock.expirations)
        clock.timer.preparing()
        val stale = clock.alarms.keys.single()
        clock.timer.cancel()
        assertTrue(clock.alarms.isEmpty())
        clock.timer.preparing()
        clock.timer.speaking()
        stale.run()
        assertEquals(1, clock.expirations)
        clock.advance(20_000)
        assertEquals(2, clock.expirations)
    }

    @Test fun onlyInstalledOfflineVoicesInTheRequestedLanguageQualify() {
        assertFalse(matchesLocalVoice("de", Locale.GERMAN, network = true, missing = false))
        assertFalse(matchesLocalVoice("de", Locale.GERMAN, network = false, missing = true))
        assertFalse(matchesLocalVoice("de", Locale.ENGLISH, false, false))
        assertFalse(matchesLocalVoice("elvish", Locale.ENGLISH, false, false))
        assertTrue(matchesLocalVoice("de", Locale.GERMANY, false, false))
        assertTrue(matchesLocalVoice("no", Locale.forLanguageTag("nb-NO"), false, false))
        assertTrue(matchesLocalVoice("zh-TW", Locale.forLanguageTag("zh-Hant-TW"), false, false))
        assertFalse(matchesLocalVoice("zh-TW", Locale.SIMPLIFIED_CHINESE, false, false))
        assertTrue(matchesLocalVoice("zh-CN", Locale.SIMPLIFIED_CHINESE, false, false))
        assertFalse(matchesLocalVoice("zh-CN", Locale.TRADITIONAL_CHINESE, false, false))
    }
}
