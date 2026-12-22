// SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import java.util.Locale

/** A button names the next action. Status indicators describe the current audio state. */
internal fun soundActionKey(muted: Boolean) = if (muted) "unmute_sound" else "mute_sound"

/** Only the project's own summary follows the resolved village language. */
internal fun projectNoticeFile(locale: Locale) =
    if (locale.language == "de") "NOTICE.txt" else "NOTICE-en.txt"

/** Resolve the TV's first locale without using the host's default region or a second TV locale. */
internal fun languageTag(choice: String?, system: Locale, available: Set<String>): String {
    if (choice != null && choice in available) return choice
    val language = when (val code = system.language) {
        "in" -> "id"
        "nb", "nn" -> "no"
        "fil" -> "tl"
        else -> code
    }
    val region = system.country
    val tag = when (language) {
        "zh" -> when {
            system.script == "Hans" -> "zh-CN"
            region == "HK" || region == "MO" -> "zh-HK"
            system.script == "Hant" || region == "TW" -> "zh-TW"
            else -> "zh-CN"
        }
        "pt" -> if (region in setOf("PT","AO","CV","GW","MZ","ST","TL")) "pt-PT" else "pt-BR"
        "es" -> if (region in setOf("419","AR","BO","BR","BZ","CL","CO","CR","CU","DO","EC",
                "GT","HN","MX","NI","PA","PE","PR","PY","SV","US","UY","VE")) "es-419" else "es"
        else -> if ("$language-$region" in available) "$language-$region" else language
    }
    return if (tag in available) tag else "en"
}
