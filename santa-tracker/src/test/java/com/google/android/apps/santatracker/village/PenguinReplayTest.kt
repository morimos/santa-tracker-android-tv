// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import java.io.File
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class PenguinReplayTest {
    @Test fun allTenCoursesCanBeCompletedUsingOnlySingleDirectionHolds() {
        // Each character holds one direction for half a second, or coasts for a dot.
        // Release immediately at the line. Moving-platform timing carries across courses.
        val routes = listOf(
            "DDDDDDD",
            "DLDLDDDD",
            "R.DDR.RRRRRURRL",
            "RRRDDRRRDDDDD.ULULL",
            "LLLLLDLLDLRDRDRRRUDDRDDDDLDLLLLLLLLL.UUUL",
            "LUR.D...UD..U.DUDUDLLU.RDLR.LUR.LDLLD",
            "RRUUUUL.LLLDDDLDRDRRDRRDDDLLLLULUURRR",
            "DDDDRLDDDURRLUULUL.LRRRRRRRL",
            "UUR.LUUU.R",
            "DRRRRRDDLLLRLLDRR.RRRRLU.URRDDDD.RRUULUURULRR.DDDRUR"
        )
        val controls = mapOf('U' to PenguinKey.UP, 'D' to PenguinKey.DOWN,
            'L' to PenguinKey.LEFT, 'R' to PenguinKey.RIGHT)
        for (seed in 1..3) {
            val file = File("src/main/assets/penguin/levels.txt")
            val game = PenguinGame(PenguinLevel.read(file.inputStream()), false, Random(seed))
            game.key(PenguinKey.OK)
            for ((index, route) in routes.withIndex()) {
                assertEquals(index, game.page)
                for (symbol in route) {
                    assertEquals(PenguinPhase.PLAY, game.phase)
                    val key = if (symbol == '.') null else controls.getValue(symbol)
                    if (key != null) game.key(key)
                    repeat(30) { if (game.phase == PenguinPhase.PLAY) game.step() }
                    if (key != null) game.key(key, false)
                }
                if (index < routes.lastIndex) {
                    assertEquals(PenguinPhase.NEXT, game.phase)
                    repeat(110) { game.step() }
                }
            }
            assertEquals(PenguinPhase.RESULT, game.phase)
            assertEquals(124, game.seconds)
        }
    }
}
