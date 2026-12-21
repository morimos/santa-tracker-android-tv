// SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import org.junit.Assert.assertTrue
import org.junit.Test

class RecordHintTest {
    @Test fun resultMessagesLeaveTheBackButtonFreeWithoutMovingTheNextRoundHint() {
        for (game in listOf(Stop.SKI, Stop.DASH)) {
            assertTrue(recordAtBottom(game, brief = false))
            assertTrue(!recordAtBottom(game, brief = true))
        }
        assertTrue(!recordAtBottom(Stop.GUMBALL, brief = false))
    }

    @Test fun everyScoredGameReservesSpaceInsideTvMargins() {
        for (game in RecordBoard.games) {
            val hint = recordHint(game)
            val left = hint.left ?: (1600 - hint.maxWidth) / 2
            assertTrue(game.name, left >= 80 && left + hint.maxWidth <= 1520)
            assertTrue(game.name, hint.top in 45..755 && hint.maxWidth > 0)
        }
    }

    @Test fun evenTheWidestHintClearsBackScoreAndPause() {
        for (game in listOf(Stop.SKI, Stop.DASH)) {
            val hint = recordHint(game)
            val left = hint.left ?: (1600 - hint.maxWidth) / 2
            // Ski's Back button reaches 458 on its 1280-wide stage, Penguin's board reaches 425.
            val occupied = if (game == Stop.SKI) 458 else 425
            assertTrue(game.name, left > occupied * 1.25 && left + hint.maxWidth < 1018 * 1.25)
        }
    }

    @Test fun sideHintsClearOpeningControlsAndCounters() {
        for ((game, bottom) in mapOf(Stop.GUMBALL to 124, Stop.PRESENT to 104, Stop.SEARCH to 103,
            Stop.BUILD to 77, Stop.SKETCH to 102, Stop.BATTLE to 152, Stop.GLIDER to 111, Stop.JETPACK to 111)) {
            assertTrue(game.name, recordHint(game).top > bottom)
        }
        val delivery = recordHint(Stop.LATLONG)
        assertTrue(delivery.top > 80 && (delivery.left ?: 0) > 1370)
    }
}
