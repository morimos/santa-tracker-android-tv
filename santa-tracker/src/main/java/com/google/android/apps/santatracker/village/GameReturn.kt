// SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

/** The actual back stack stays in VillageActivity. Only the captions travel with the game. */
internal enum class GameReturn(val title: String?) {
    SECTION(null), ENTRANCE("village"), MENU("menu"), FAMILY("scene_family"), RECORDS("records_title");

    companion object {
        const val EXTRA = "game_return"

        fun from(request: Stop, records: Boolean, family: Boolean, menu: Boolean) = when {
            records -> RECORDS
            family -> FAMILY
            menu -> MENU
            request == Stop.PLAY || request == Stop.PICK -> ENTRANCE
            else -> SECTION
        }

        fun restore(name: String?) = entries.firstOrNull { it.name == name } ?: SECTION

        private val exits = setOf("back_disco", "back_footer", "back_greenhouse", "back_gym",
            "back_home", "back_kitchen", "back_lab", "back_nursery", "back_playroom",
            "back_shop", "back_wrapping")
    }

    /** Compose compound control hints from the active pack, never by rewriting translated words. */
    fun caption(id: String, text: (String) -> String): String {
        val destination = title ?: return text(id)
        val exit = { text("back") + "  ·  " + text(destination) }
        return when (id) {
            in exits -> if (this == ENTRANCE) text("back_home") else exit()
            "gum_end", "finish_hint" -> "↑ ↓   ${text("select")}     OK   ${text("confirm")}     ${exit()}"
            "snow_choose" -> "← →   ${text("select")}     OK   ${text("start")}     ${exit()}"
            "traditions_map" -> "↔ ↕   ${text("select")}     OK   ${text("read")}     ${exit()}"
            "style_nav" -> "OK   ${text("select")}    ↑   ${text("tabs")}    ${text("menu")}   Selfie    ${exit()}"
            "category_nav" -> "↔ ↕   ${text("category")}    OK   ${text("select")}    ↑   ${text("actions")}    ${exit()}"
            "book_leave" -> "${exit()}      ${text("menu")}   ${text("close")}"
            else -> text(id)
        }
    }
}
