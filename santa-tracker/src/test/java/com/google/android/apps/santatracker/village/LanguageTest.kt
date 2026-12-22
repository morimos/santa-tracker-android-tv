// SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import java.io.File
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

class LanguageTest {
    private val tags = File("src/main/assets/i18n").listFiles()!!.filter { it.extension == "json" }
        .map { it.nameWithoutExtension }.toSet()

    private fun tv(system: String, choice: String? = null) =
        languageTag(choice, Locale.forLanguageTag(system), tags)

    @Test fun soundButtonsNameTheActionForBothStates() {
        assertEquals("unmute_sound", soundActionKey(muted = true))
        assertEquals("mute_sound", soundActionKey(muted = false))
    }

    @Test fun allBundledLanguagesCanBeSelectedAndDetected() {
        assertEquals(46, tags.size)
        for (tag in tags) {
            assertEquals(tag, tv("en", tag))
            assertEquals(tag, tv(tag))
        }
    }

    @Test fun projectNoticesFollowTheVillageLanguageEvenWhenItOverridesTheTv() {
        fun notice(system: String, choice: String? = null) =
            projectNoticeFile(Locale.forLanguageTag(tv(system, choice)))
        for (tag in tags) {
            val file = notice("de", tag)
            assertEquals(tag, if (tag == "de") "NOTICE.txt" else "NOTICE-en.txt", file)
        }
        assertEquals("NOTICE.txt", notice("de-AT"))
        assertEquals("NOTICE.txt", notice("es", "de"))
        assertEquals("NOTICE-en.txt", notice("de-CH", "es"))
        assertEquals("NOTICE-en.txt", notice("und"))
    }

    @Test fun bothProjectSummariesIncludeTheSameSourcesAndOriginalKlangLicense() {
        val legal = File("src/main/assets/legal")
        val original = legal.resolve(projectNoticeFile(Locale.GERMAN)).readText()
        val english = legal.resolve(projectNoticeFile(Locale.ENGLISH)).readText()
        val references = Regex("""https?://\S+|[\w.-]+\.json\b""")
        fun sources(text: String) = references.findAll(text).map { it.value }.sorted().toList()
        assertTrue(english.startsWith("Christmas Village TV\n"))
        assertEquals(sources(original), sources(english))
        val start = original.indexOf("The MIT License (MIT)")
        val end = original.indexOf("\nSOFTWARE.\n", start)
        assertTrue(start >= 0 && end > start)
        assertTrue(english.contains(original.substring(start, end + "\nSOFTWARE.".length)))
    }

    @Test fun languageAndRegionAreResolvedBeforeEnglishFallback() {
        for ((system, expected) in mapOf(
            "de-CH" to "de", "fr-CA" to "fr-CA", "fr-BE" to "fr", "en-GB" to "en-GB",
            "es-MX" to "es-419", "es-ES" to "es", "pt" to "pt-BR", "pt-AO" to "pt-PT",
            "zh-Hant" to "zh-TW", "zh-Hans-HK" to "zh-CN", "zh-MO" to "zh-HK",
            "zh-SG" to "zh-CN", "fil-PH" to "tl", "nb-NO" to "no", "id-ID" to "id",
            "ar" to "en", "und" to "en", "tr-TR" to "en"
        )) assertEquals(system, expected, tv(system))
    }

    @Test fun departureCanBeDisplayedForEveryLanguageAcrossTimeZones() {
        val countdown = VillageCountdown.at(java.time.Instant.parse("2026-12-01T00:00:00Z"))
        for (tag in tags) {
            val locale = Locale.forLanguageTag(tag)
            for (zone in listOf("Europe/Berlin", "Asia/Kolkata", "Pacific/Kiritimati")) {
                assertTrue(tag, countdown.departureDate(java.time.ZoneId.of(zone), locale).isNotBlank())
            }
        }
    }

    @Test fun invalidSettingsAreIgnoredAndAutomaticModeFollowsTheDevice() {
        assertEquals("ja", tv("fr-CA", "ja"))
        assertEquals("fr-CA", tv("fr-CA", null))
        assertEquals("de", tv("de-AT", "../de"))
        assertEquals("en", tv("xx", "unknown"))
    }
}
