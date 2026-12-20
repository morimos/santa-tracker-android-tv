// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import java.io.File
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class JourneyCameraTest {
    private val route = SantaRoute.read(File("src/main/assets/tracker/route.tsv").inputStream())

    @Test fun villageCountdownFramesTheWholeItineraryButReservesOnlyTheFloe() {
        val camera = JourneyCamera(route)
        val pins = JourneyPins(route.mapPoints)
        val waiting = route.at(-10_001)
        val view = camera.villageFrame(waiting, null, 2, true, 0)
        assertEquals(0, camera.level)
        assertEquals(800f, view.x(waiting.position), .001f)
        val y = view.y(waiting.position) - 80f
        assertTrue(y - 50f > 130f && y + 50f < 418f)
        for (city in route.mapPoints) {
            assertTrue(view.x(city) in 0f..1600f)
            assertTrue(view.y(city) - 80f in 0f..642f)
        }
        pins.layout(view, camera.level, waiting.visitedThrough, null)
        assertEquals(listOf(0), route.stops.indices.filter(pins::isVisible))
        waiting.forEachTrailLeg { _, _, _ -> fail("No route before takeoff") }
    }

    @Test fun villageRewindClearsExplorationAndTheFirstFlightStartsOnTheFloe() {
        val camera = JourneyCamera(route)
        val visit = route.at(route.stops[100].arrival)
        camera.villageFrame(visit, 99, 2, true, 0)
        camera.villageFrame(visit, 98, 2, true, 50)
        val waiting = route.at(-1)
        val pole = camera.villageFrame(waiting, null, 4, true, 100)
        camera.villageFrame(visit, 90, 4, true, 150, route.mapPoints[90])
        assertEquals(pole, camera.villageFrame(waiting, null, 2, false, 200))
        assertEquals(0, camera.level)
        val start = route.at(0)
        val departure = camera.villageFrame(start, null, 2, true, 233)
        assertEquals(pole.x(waiting.position), departure.x(start.position), .01f)
        assertEquals(pole.y(waiting.position), departure.y(start.position), .01f)
        assertTrue(departure.scale / pole.scale in .94f..1.06f)
        camera.villageFrame(route.at(10_000), null, 2, true, 10_233)
        assertEquals(2, camera.level)
    }

    @Test fun villageCropKeepsTheSleighBetweenHeaderAndCardsOnEveryLeg() {
        val camera = JourneyCamera(route)
        for (i in 1..route.stops.lastIndex) {
            val departure = route.stops[i - 1].departure
            val arrival = route.stops[i].arrival
            for (time in listOf(departure, (departure + arrival) / 2, arrival - 1, arrival)) {
                val frame = route.at(time)
                if (frame.finished) continue
                val shot = camera.frame(frame, null, 2, false, true, time, compact = true)
                val view = shot.forVillage(frame.position)
                assertEquals(shot.scale, view.scale, 0f)
                assertEquals(shot.x(frame.position), view.x(frame.position), 0f)
                assertTrue("leg $i at $time", view.y(frame.position) - 80f in 214.99f..310.01f)
            }
        }
    }

    @Test fun everyVillagePinClearsTheControlsEvenWithSantaNearThePole() {
        val camera = JourneyCamera(route)
        val journey = route.at(JourneySchedule.DURATION_MS - 1)
        for (i in 1 until route.stops.lastIndex) {
            val view = camera.villageFrame(journey, i, 0, false, i * 16L)
            val city = route.mapPoints[i]
            assertEquals(800f, view.x(city), .001f)
            assertEquals(250f, view.y(city) - 80f, .001f)
            assertFalse(underVillageControls(view.x(city), view.y(city), 39f, true))
            assertEquals(2, camera.level)
        }
        val live = camera.villageFrame(journey, null, 0, false, 10_000L)
        assertEquals(800f, live.x(journey.position), .001f)
        assertTrue(live.y(journey.position) in 294.99f..390.01f)
        assertEquals(0, camera.level)
    }

    @Test fun villagePanCrossesTheDateLineAndReversesFromTheVisibleFrame() {
        val camera = JourneyCamera(route)
        val points = route.mapPoints
        val i = (2 until points.lastIndex).single { abs(points[it].lng - points[it - 1].lng) > 180.0 }
        val journey = route.at(route.stops[i].arrival)
        fun shot(stop: Int, time: Long, animate: Boolean = true) =
            camera.villageFrame(journey, stop, 2, animate, time)
        val from = shot(i, 0L)
        assertEquals(from, shot(i - 1, 16L))
        val mid = shot(i - 1, 176L)
        val other = longitudeNear(points[i - 1].lng, points[i].lng)
        assertEquals((points[i].lng + other) / 2, mid.lng, .001)
        assertEquals(mid, shot(i, 180L))
        assertEquals(from, shot(i, 500L))
        assertEquals(from, shot(i - 1, 520L))
        val reduced = shot(i - 1, 530L, false)
        assertEquals(800f, reduced.x(points[i - 1]), .001f)
        assertEquals(reduced, shot(i - 1, 550L))
    }

    @Test fun villageReturnsFromADistantCityToTheLiveSleighAcrossAnArrival() {
        val camera = JourneyCamera(route)
        val reference = JourneyCamera(route)
        val start = route.stops[400].arrival - 400L
        val first = camera.villageFrame(route.at(start - 16), 1, 2, true, 0L)
        reference.villageFrame(route.at(start - 16), null, 2, true, 0L)
        for (t in 0L..900L step 50L) {
            val frame = route.at(start + t)
            val live = reference.villageFrame(frame, null, 2, true, 16 + t)
            val view = camera.villageFrame(frame, null, 2, true, 16 + t)
            if (t == 0L) assertEquals(first, view)
            if (t == 400L) assertEquals((first.lat + live.lat) / 2, view.lat, .001)
            if (t >= 800L) assertEquals(live, view)
        }
    }

    @Test fun villageExplorerKeepsTheFullscreenScaleAndCursorThroughPanAndZoom() {
        val camera = JourneyCamera(route)
        val frame = route.at(route.stops[218].arrival)
        val centers = listOf(GeoPoint(90.0, 180.0), GeoPoint(-90.0, -180.0),
            GeoPoint(-18.14, -179.9), frame.position)
        for (center in centers) for (zoom in 0..4) {
            val view = camera.villageFrame(frame, null, zoom, true, zoom * 30L, center)
            val full = JourneyProjection.explore(center, zoom)
            assertEquals(zoom, camera.level)
            assertEquals(800f, view.x(center), .001f)
            assertEquals(250f, view.y(center) - 80f, .001f)
            assertEquals(full.scale, view.scale, 0f)
            assertEquals(full.x(frame.position), view.x(frame.position), .001f)
            assertEquals(full.y(frame.position) - 110f, view.y(frame.position), .001f)
        }
    }

    @Test fun villageExplorerPinsAgreeWithHitsAtTheDateLineAndInAnOverlappingPair() {
        val camera = JourneyCamera(route)
        val targets = JourneyTargets(route)
        val berlin = route.stops.indexOfFirst { it.city == "Berlin" }
        val frame = route.at(route.stops[berlin].departure)
        val suva = route.stops.indexOfFirst { it.city == "Suva" }
        for (point in listOf(route.mapPoints[suva].copy(lng = -179.9), route.mapPoints[berlin])) {
            val hits = targets.nearby(point, 2, frame)
            if (point.lng < 0) assertEquals(suva, hits.first())
            else assertEquals(listOf(berlin, berlin + 1), hits.take(2))
            val view = camera.villageFrame(frame, hits.first(), 2, true, 10L, point)
            for (i in 1..frame.stopIndex) {
                val city = route.mapPoints[i]
                val dx = view.x(city) - 800f
                val dy = view.y(city) - 330f
                assertEquals(i in hits, dx * dx + dy * dy <= JourneyTargets.RADIUS * JourneyTargets.RADIUS)
            }
        }
    }

    @Test fun villageExplorerGlidesBackToTheMovingSleighAndCanInterruptAPan() {
        val camera = JourneyCamera(route)
        val reference = JourneyCamera(route)
        val start = route.stops[400].arrival - 400L
        val frame = route.at(start)
        camera.villageFrame(frame, 2, 2, true, 0L)
        camera.villageFrame(frame, null, 2, true, 10L)
        val point = route.mapPoints[1]
        val free = camera.villageFrame(frame, 1, 4, true, 20L, point)
        assertEquals(800f, free.x(point), .001f)
        assertEquals(330f, free.y(point), .001f)
        for (t in 0L..900L step 50L) {
            val journey = route.at(start + t)
            val live = reference.villageFrame(journey, null, 2, true, 30 + t)
            val view = camera.villageFrame(journey, null, 2, true, 30 + t)
            if (t == 0L) assertEquals(free, view)
            if (t == 400L) assertEquals((free.lat + live.lat) / 2, view.lat, .001)
            if (t >= 800L) assertEquals(live, view)
        }
        camera.villageFrame(frame, null, 1, false, 1_000L, point)
        val instant = camera.villageFrame(frame, null, 2, false, 1_010L)
        assertEquals(JourneyCamera(route).villageFrame(frame, null, 2, false, 1_010L), instant)
    }

    @Test fun overviewCruiseApproachAndVisitUseTheLegClock() {
        val arrival = route.stops[1].arrival
        val camera = JourneyCamera(route)
        fun shot(at: Long) = camera.frame(route.at(at), null, 2, true, true, at)
        val wide = shot(0)
        assertTrue(wide.y(route.mapPoints.first().lat) >= 244.99f)
        assertTrue(wide.y(route.mapPoints[1].lat) in 300f..700f)
        val opening = shot(8_000)
        val cruise = shot(10_000)
        assertTrue(wide.scale < opening.scale && opening.scale < cruise.scale)
        assertEquals(2, camera.level)
        assertEquals(cruise.scale, shot(arrival - 15_000).scale, 0f)
        val approach = shot(arrival - 7_500)
        val visit = shot(arrival)
        assertTrue(cruise.scale < approach.scale && approach.scale < visit.scale)
        assertEquals(2 * cruise.scale, visit.scale, .001f)
        assertEquals(3, camera.level)
        assertEquals(visit, shot(route.stops[1].departure - 1))
    }

    @Test fun everyDepartureOverviewAndApproachFramedWithOrWithoutDashboard() {
        for (panel in listOf(false, true)) {
            for (i in 1..route.stops.lastIndex) {
                val destination = route.mapPoints[i]
                val arrival = route.stops[i].arrival
                val departure = route.stops[i - 1].departure
                for (time in listOf(departure + 2_000, arrival - 15_000, arrival - 1)) {
                    val frame = route.at(time)
                    val view = JourneyCamera(route).frame(frame, null, 2, panel, true, 0)
                    assertTrue(abs(view.x(frame.position.lng) - view.anchorX) <= 230.01f)
                    assertTrue(view.y(frame.position.lat) in 244.99f..628.01f)
                    val label = "leg $i at $time"
                    assertTrue(label, view.x(destination.lng) in 510f..1195f)
                    assertTrue(label, view.y(destination.lat) in 135f..745f)
                }
            }
        }
    }

    @Test fun selectingAPinOrDisablingFollowRestoresTheManualProjection() {
        val stop = route.at(route.stops[218].arrival)
        val camera = JourneyCamera(route)
        camera.frame(stop, null, 4, true, true, 0)
        assertEquals(4, camera.level)
        val manual = camera.frame(stop, null, 1, true, false, 1_000)
        assertEquals(JourneyProjection.follow(stop.position, 1, true), manual)
        val pin = camera.frame(stop, 13, 0, false, true, 1_600)
        assertEquals(JourneyProjection.follow(route.mapPoints[13], 0, false), pin)
        assertEquals(0, camera.level)
        val resumed = camera.frame(stop, null, 2, true, true, 2_500)
        assertEquals(JourneyProjection.follow(stop.position, 3, true), resumed)
        assertEquals(3, camera.level)
    }

    @Test fun departingAVisitEasesThroughContinuousScales() {
        val camera = JourneyCamera(route)
        val start = route.stops[1].departure
        fun draw(t: Long) = camera.frame(route.at(t), null, 2, true, true, t)
        var previous = draw(start - 16)
        val levels = mutableSetOf<Int>()
        for (dt in 0L..12_000L step 16L) {
            val view = draw(start + dt)
            assertTrue(view.scale / previous.scale in .94f..1.06f)
            levels.add(camera.level)
            previous = view
        }
        assertEquals(setOf(1, 2, 3), levels)
        assertEquals(2, camera.level)
    }

    @Test fun datelineKeepsTheDestinationOnTheSameSideOfTheSleigh() {
        val i = (1..route.mapPoints.lastIndex).first {
            abs(route.mapPoints[it].lng - route.mapPoints[it - 1].lng) > 180.0
        }
        val camera = JourneyCamera(route)
        val start = route.stops[i - 1].departure
        val target = route.mapPoints[i]
        var lastX = Float.NaN
        var side = 0f
        for (time in start until route.stops[i].arrival step 100L) {
            val frame = route.at(time)
            val view = camera.frame(frame, null, 2, true, true, time)
            val x = view.x(target.lng)
            val delta = x - view.x(frame.position.lng)
            if (lastX.isNaN()) side = delta else assertTrue(abs(lastX - x) < 10f)
            assertTrue(delta * side >= 0f)
            lastX = x
        }
    }

    @Test fun shortLegCompressesWindowsWithoutOverlappingThem() {
        val sample = SantaRoute.read(listOf(
            "id\tcity\tcityDe\tregion\tzone\tlat\tlng\tarrivalMs\tdepartureMs\tpresents",
            "takeoff\tPole\tPol\tZZ\tUTC\t90\t0\t0\t0\t0",
            "1\tA\tA\tDE\tEurope/Berlin\t52\t13\t1000\t2000\t1",
            "2\tB\tB\tDE\tEurope/Berlin\t51\t13\t12000\t15000\t2",
            "landing\tPole\tPol\tZZ\tUTC\t90\t0\t90000000\t90000000\t2"
        ).joinToString("\n").byteInputStream())
        val camera = JourneyCamera(sample)
        for ((time, level) in listOf(2_000L to 1, 6_000L to 2, 12_000L to 3)) {
            camera.frame(sample.at(time), null, 2, true, true, time)
            assertEquals(level, camera.level)
        }
    }
}
