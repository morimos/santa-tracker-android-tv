// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.animation.TimeInterpolator
import com.google.android.apps.santatracker.tracker.JourneyMailbox
import com.google.android.apps.santatracker.tracker.SantaRoute
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class VillagePostFlightTest {
    private val data = File("../tracker/src/main/assets/tracker")
    private val route = SantaRoute.read(data.resolve("route.tsv").inputStream())
    private val mail = JourneyMailbox(route, data.resolve("postcards/index.tsv").inputStream())
    private val apia = route.stops[2]
    // Sample the original keyframe offsets independently of Android's timing curves.
    private val linear = TimeInterpolator { it }
    private var flight = VillagePostFlight(0, linear, linear, linear)

    private fun draw(elapsed: Long, enabled: Boolean = true, anchor: Float = 800f) {
        val frame = route.at(elapsed)
        mail.update(frame)
        flight.update(frame, elapsed, mail.latestPicture, enabled, anchor, 250f)
    }

    private fun assertResting() {
        assertTrue(flight.visible)
        assertEquals(1216f, flight.x, .001f)
        assertEquals(516f, flight.y, .001f)
        assertEquals(1f, flight.scale, .001f)
        assertEquals(3f, flight.rotation, .001f)
        assertEquals(1f, flight.alpha, .001f)
    }

    @Test fun touchdownUnlocksImmediatelyButMovesTheThumbnailOnlyAfterFiveSeconds() {
        draw(apia.arrival - 1)
        assertResting()
        draw(apia.arrival)
        assertEquals(1, mail.count)
        assertFalse(flight.visible)
        draw(apia.arrival + 5000)
        assertFalse(flight.visible)
        assertEquals(800f, flight.x, .001f)
        assertEquals(250f, flight.y, .001f)
        draw(apia.arrival + 5368, anchor = 840f)
        assertEquals(1041.28f, flight.x, .001f)
        assertEquals(362.28f, flight.y, .001f)
        assertEquals(.62f, flight.scale, .001f)
        assertEquals(-4f, flight.rotation, .001f)
        draw(apia.arrival + 5920)
        assertResting()
        draw(apia.departure)
        assertResting()
        draw(apia.departure + 333)
        assertEquals(1221.85f, flight.x, .001f)
        assertEquals(306.3f, flight.y, .001f)
        assertEquals(.55f, flight.scale, .001f)
        draw(apia.departure + 739)
        assertEquals(1229f, flight.x, .1f)
        assertEquals(90f, flight.y, 1f)
        draw(apia.departure + 740)
        assertFalse(flight.visible)
        draw(apia.departure + 880)
        assertEquals(.5f, flight.alpha, .001f)
        draw(apia.departure + 1020)
        assertResting()
        assertFalse(mail.open)
    }

    @Test fun lateEntryWaitsBrieflyThenTucksFromTheActualPosition() {
        draw(apia.departure - 1000)
        draw(apia.departure - 400)
        assertFalse(flight.visible)
        draw(apia.departure - 200)
        assertTrue(flight.visible && flight.scale < 1f)
        val x = flight.x
        val y = flight.y
        draw(apia.departure)
        assertEquals(x, flight.x, .001f)
        assertEquals(y, flight.y, .001f)
        draw(apia.departure + 500)
        assertTrue(flight.x > x && flight.y < y)
    }

    @Test fun cancellationAndReturningToTheVillageNeverReplayAnOldDelivery() {
        draw(apia.arrival)
        draw(apia.arrival + 750)
        assertTrue(flight.visible && flight.scale < 1f)
        draw(apia.arrival + 800, enabled = false)
        assertResting()
        draw(apia.arrival + 850)
        assertResting()
        flight = VillagePostFlight(mail.latestPicture, linear, linear, linear)
        draw(apia.arrival + 1000)
        assertResting()
        draw(apia.departure + 200)
        assertResting()
        draw(route.stops[3].arrival) // Text greeting
        assertEquals(2, mail.latestPicture)
        assertResting()
        draw(route.stops[4].arrival)
        assertFalse(flight.visible)
    }

    @Test fun onlyIllustratedLandingsMoveTheCardAcrossTheWholeRoute() {
        var deliveries = 0
        for (i in 1 until route.stops.lastIndex) {
            val stop = route.stops[i]
            draw(stop.arrival - 1)
            assertResting()
            draw(stop.arrival)
            if (mail.picture(i) != null) {
                deliveries++
                assertFalse(flight.visible)
                draw(stop.arrival + 5200)
                assertTrue(flight.visible && flight.scale < 1f)
            } else assertResting()
            draw(stop.departure - 1)
            assertResting()
            draw(stop.departure)
            draw(stop.departure + 740)
            draw(stop.departure + 1020)
            assertResting()
        }
        assertEquals(190, deliveries)
    }

    @Test fun disablingMotionAtArrivalOrLeavingBeforeTheDelayKeepsTheThumbnail() {
        draw(apia.arrival, enabled = false)
        draw(apia.arrival + 750)
        assertResting()
        flight = VillagePostFlight(0, linear, linear, linear)
        draw(apia.departure - 400)
        draw(apia.departure)
        assertResting()
        draw(apia.departure + 500)
        assertResting()
    }

    private fun fullscreen() = VillagePostFlight(0, linear, linear, linear, fullscreen = true)

    @Test fun fullscreenCardFollowsTheWebArcAndOnlyTheIncomingImageCanBeOpened() {
        flight = fullscreen()
        draw(apia.arrival - 1)
        draw(apia.arrival)
        assertEquals(2, flight.stop)
        assertFalse(flight.visible)
        assertFalse(flight.interactive)
        draw(apia.arrival + 5000)
        draw(apia.arrival + 5368, anchor = 960f)
        assertTrue(flight.interactive)
        assertEquals(1132.92f, flight.x, .001f)
        assertEquals(262.52f, flight.y, .001f)
        assertEquals(.96f, flight.alpha, .001f)
        assertEquals(.62f, flight.scale, .001f)
        assertEquals(-4f, flight.rotation, .001f)
        draw(apia.arrival + 5920)
        assertEquals(1374f, flight.x, .001f)
        assertEquals(344f, flight.y, .001f)
        assertEquals(1f, flight.rotation, .001f)
        draw(apia.departure)
        assertFalse(flight.interactive)
        draw(apia.departure + 333)
        assertEquals(1412.7f, flight.x, .001f)
        assertEquals(253.1f, flight.y, .001f)
        assertEquals(.88f, flight.alpha, .001f)
        assertEquals(.55f, flight.scale, .001f)
        assertEquals(6f, flight.rotation, .001f)
        draw(apia.departure + 740)
        assertFalse(flight.visible)
        draw(apia.departure + 1100)
        assertFalse(flight.visible)
        draw(route.stops[3].arrival + 5000)
        assertEquals(0, flight.stop)
        assertFalse(flight.visible)
    }

    @Test fun mailboxBouncesOnceEvenAfterThePictureItselfHasDisappeared() {
        for (map in listOf(flight, fullscreen())) {
            flight = map
            draw(apia.arrival)
            draw(apia.arrival + 1600)
            draw(apia.departure)
            for ((age, expected) in listOf(519L to 1f, 520L to 1f, 640L to 1.07f,
                760L to 1.14f, 940L to .96f, 1120L to 1f, 1500L to 1f)) {
                draw(apia.departure + age)
                assertEquals(expected, flight.mailboxScale, .001f)
            }
        }
    }

    @Test fun disablingSystemMotionKeepsAStaticFullscreenShortcutWithoutASubsequentBounce() {
        flight = fullscreen()
        for (at in listOf(apia.arrival, apia.arrival + 601, apia.departure, apia.departure + 760)) {
            val frame = route.at(at)
            mail.update(frame)
            flight.observe(frame, at, mail.latestPicture, enabled = true)
            flight.position(at, motion = false, anchorX = 0f, anchorY = 0f)
            assertEquals(at == apia.arrival + 601, flight.interactive)
            assertEquals(flight.interactive, flight.visible)
            assertEquals(1374f, flight.x, .001f)
            assertEquals(1f, flight.scale, .001f)
            assertEquals(1f, flight.mailboxScale, .001f)
        }
    }

    @Test fun openingDuringArrivalOrJumpingBetweenCitiesNeverReplaysThePost() {
        flight = fullscreen()
        draw(apia.arrival)
        draw(apia.arrival + 750)
        assertTrue(flight.interactive)
        draw(apia.arrival + 800, enabled = false)
        draw(apia.arrival + 1800)
        assertFalse(flight.visible)
        assertFalse(flight.interactive)
        draw(apia.departure)
        draw(apia.departure + 760)
        assertEquals(1f, flight.mailboxScale, .001f)
        val berlin = route.stops[218]
        draw(berlin.arrival)
        draw(berlin.arrival + 2000)
        assertFalse(flight.visible)
        draw(apia.arrival)
        draw(apia.arrival + 6000)
        assertFalse(flight.visible)
    }
}
