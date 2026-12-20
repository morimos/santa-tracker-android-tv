// SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import org.junit.Assert.*
import org.junit.Test

class GameReturnTest {
    @Test fun nearestSurfaceWinsAndSurvivesRecreation() {
        fun origin(stop: Stop, records: Boolean = false, family: Boolean = false, menu: Boolean = false) =
            GameReturn.from(stop, records, family, menu)
        assertEquals(GameReturn.RECORDS, origin(Stop.SEARCH, records = true, menu = true))
        assertEquals(GameReturn.FAMILY, origin(Stop.ELF, family = true, menu = true))
        assertEquals(GameReturn.MENU, origin(Stop.ELF, menu = true))
        listOf(Stop.PLAY, Stop.PICK).forEach { assertEquals(GameReturn.ENTRANCE, origin(it)) }
        assertEquals(GameReturn.SECTION, origin(Stop.GUMBALL))
        GameReturn.entries.forEach { assertEquals(it, GameReturn.restore(it.name)) }
        assertEquals(GameReturn.SECTION, GameReturn.restore(null))
        assertEquals(GameReturn.SECTION, GameReturn.restore("unknown"))
    }

    @Test fun exitHintsChangeWithoutRenamingOtherActionsOrTheCinema() {
        for (key in listOf("back_lab", "back_shop", "book_leave", "style_nav", "category_nav", "snow_choose", "traditions_map", "finish_hint", "gum_end")) {
            assertEquals(key, GameReturn.SECTION.caption(key) { it })
            assertTrue(GameReturn.MENU.caption(key) { it }.contains("menu"))
            assertTrue(GameReturn.RECORDS.caption(key) { it }.contains("records_title"))
        }
        assertEquals("back_home", GameReturn.ENTRANCE.caption("back_lab") { it })
        for (key in listOf("back", "back_cinema", "cinema_style_nav", "scene_family", "lab", "resume")) {
            assertEquals(key, GameReturn.FAMILY.caption(key) { it })
        }
    }
}
