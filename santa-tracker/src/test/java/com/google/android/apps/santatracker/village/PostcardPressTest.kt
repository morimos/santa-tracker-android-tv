// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.tracker.JourneyMailbox
import com.google.android.apps.santatracker.tracker.SantaRoute
import com.google.android.apps.santatracker.village.PostcardPress.Action
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class PostcardPressTest {
    private val data = File("../tracker/src/main/assets/tracker")
    private val route = SantaRoute.read(data.resolve("route.tsv").inputStream())
    private val mail = JourneyMailbox(route, data.resolve("postcards/index.tsv").inputStream())
    private val press = PostcardPress()
    private val apia = 2

    private fun begin(stop: Int = apia) {
        mail.update(route.at(route.stops[stop].arrival))
        press.begin(code = 23, device = 1, downTime = 1000L, stop = stop)
    }

    @Test fun tapOpensOnlyTheMenuEvenOnTheLastMillisecond() {
        begin()
        assertFalse(press.tick(1479L, mail))
        assertEquals(Action.MENU, press.finish(1479L, mail))
        assertFalse(press.tick(1480L, mail))
        assertFalse(mail.open)
    }

    @Test fun holdWithoutRepeatsOpensTheFrontOnceEvenAcrossDeparture() {
        begin()
        mail.update(route.at(route.stops[apia].departure))
        assertTrue(press.tick(1480L, mail))
        assertTrue(mail.open)
        assertEquals(apia, mail.selected)
        assertFalse(press.tick(1600L, mail))
        assertEquals(Action.NONE, press.finish(1700L, mail))
        assertFalse(mail.flipped)
    }

    @Test fun releaseBetweenTicksAndSystemHoldAreBothRecognized() {
        begin()
        assertEquals(Action.OPENED, press.finish(1480L, mail))
        mail.close()
        begin()
        assertEquals(Action.OPENED, press.finish(1400L, mail, systemHold = true))
        assertEquals(Action.NONE, press.finish(1500L, mail))
    }

    @Test fun cancellationDisarmsBothTheTimerAndTheRelease() {
        begin()
        assertTrue(press.matches(23, 1))
        assertFalse(press.matches(23, 2))
        assertFalse(press.matches(66, 1))
        press.cancel()
        assertFalse(press.matches(23, 1))
        assertFalse(press.tick(1600L, mail))
        assertEquals(Action.NONE, press.finish(1601L, mail))
        assertFalse(mail.open)
    }

    @Test fun aNewerPictureNeverReplacesTheOnePressed() {
        begin()
        mail.update(route.at(route.stops[4].arrival))
        assertNotEquals(apia, mail.latestPicture)
        assertTrue(press.tick(1480L, mail))
        assertEquals(apia, mail.selected)
    }

    @Test fun rewindOrTextOnlyStopNeverOpensFallbackMail() {
        begin(4)
        mail.update(route.at(route.stops[apia].arrival))
        assertEquals(Action.NONE, press.finish(1500L, mail))
        begin(3)
        assertFalse(press.tick(1500L, mail))
        assertFalse(mail.open)
    }
}
