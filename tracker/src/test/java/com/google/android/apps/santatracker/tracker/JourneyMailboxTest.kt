// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import java.io.File
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class JourneyMailboxTest {
    private val data = File("src/main/assets/tracker")
    private val route = SantaRoute.read(data.resolve("route.tsv").inputStream())
    private val mail = JourneyMailbox(route, data.resolve("postcards/index.tsv").inputStream())
    private val berlin = route.stops.indexOfFirst { it.id == "2950159" }
    private val arrival = route.stops[berlin].arrival

    @Test fun everyArrivalUnlocksOnlyItsOwnPictureAndNeverThePoles() {
        var count = 0
        var latest = 0
        assertEquals(0, mail.deliveredThrough)
        for (i in 1 until route.stops.lastIndex) {
            val stop = route.stops[i]
            mail.update(route.at(stop.arrival - 1))
            assertEquals(i - 1, mail.deliveredThrough)
            assertEquals(latest, mail.latestPicture)
            assertFalse(mail.delivered(i))
            assertFalse(mail.showDelivered(i))
            mail.show(i)
            assertNotEquals(i, mail.selected)
            assertEquals(count, mail.count)
            mail.update(route.at(stop.arrival))
            assertEquals(i, mail.deliveredThrough)
            assertTrue(mail.delivered(i))
            assertFalse(mail.delivered(0))
            assertFalse(mail.delivered(route.stops.lastIndex))
            assertTrue(mail.showDelivered(i))
            assertEquals(i, mail.selected)
            val key = mail.picture(i)
            if (key == null) {
                assertTrue(mail.noteVariant(i) in 1..5)
                mail.flip()
                assertFalse(mail.flipped)
                assertEquals(0, mail.position)
            } else {
                count++
                latest = i
                assertTrue(data.resolve("postcards/$key.webp").length() > 0)
                assertEquals(1, mail.position)
            }
            assertEquals(count, mail.count)
            assertEquals(latest, mail.latestPicture)
        }
        assertEquals(190, count)
        assertNull(mail.picture(0))
        assertNull(mail.picture(route.stops.lastIndex))
        mail.update(route.at(JourneySchedule.DURATION_MS))
        assertEquals(600, mail.deliveredThrough)
        assertFalse(mail.showDelivered(route.stops.lastIndex))
        mail.update(route.at(0))
        assertEquals(0, mail.deliveredThrough)
        assertEquals(0, mail.count)
        assertEquals(0, mail.latestPicture)
        assertEquals(0, mail.selected)
        assertFalse(mail.canStep)
    }

    @Test fun villagePinOpensFirstNoteEvenWhenThePictureGalleryIsEmpty() {
        mail.update(route.at(route.stops[1].arrival))
        assertTrue(mail.showDelivered(1, back = true))
        assertTrue(mail.open)
        assertEquals(1, mail.selected)
        assertFalse(mail.flipped)
        assertEquals(0, mail.count)

        mail.update(route.at(route.stops[2].arrival))
        assertEquals(1, mail.selected)
        assertEquals("apia", mail.picture(mail.latestPicture))
        mail.close()
        assertTrue(mail.showDelivered(2))
        mail.flip()
        assertTrue(mail.flipped)
        mail.close()
        assertTrue(mail.showDelivered(2, back = true))
        assertTrue(mail.flipped)
        mail.close()
        assertTrue(mail.showDelivered(2))
        assertFalse(mail.flipped)
    }

    @Test fun invalidVillagePinsNeverOpenOrReplaceMailEvenAfterARewind() {
        mail.update(route.at(arrival))
        assertFalse(mail.showDelivered(berlin + 1))
        assertFalse(mail.open)
        assertTrue(mail.showDelivered(berlin, back = true))
        for (invalid in listOf(0, berlin + 1, route.stops.lastIndex)) {
            assertFalse(mail.showDelivered(invalid))
            assertTrue(mail.open)
            assertEquals(berlin, mail.selected)
            assertTrue(mail.flipped)
        }
        mail.close()
        mail.update(route.at(arrival - 1))
        assertTrue(mail.latestPicture > 0)
        assertFalse(mail.showDelivered(berlin, back = true))
        assertFalse(mail.open)
        assertEquals(0, mail.selected)
        assertFalse(mail.flipped)
    }

    @Test fun localGreetingsMatchArrivalTimesAndTheLastPictureIsNotTheLastStop() {
        fun arrivalHour(key: String): Int {
            val index = route.stops.indices.single { mail.picture(it) == key }
            val stop = route.stops[index]
            return JourneySchedule.start(2026).plusMillis(stop.arrival).atZone(ZoneId.of(stop.zone)).hour
        }
        assertEquals(21, arrivalHour("cairns"))
        assertEquals(1, arrivalHour("charleston"))

        val hilo = route.stops.indices.last { mail.picture(it) != null }
        assertEquals("hilo", mail.picture(hilo))
        assertEquals("Honolulu", route.stops[hilo + 1].city)
        assertEquals(5, route.stops.lastIndex - hilo - 1)
    }

    @Test fun noteStepsOntoNearestIllustratedNeighborWithWrap() {
        mail.update(route.at(route.stops[1].arrival))
        mail.show()
        assertEquals(0, mail.selected)
        mail.show(1)
        assertFalse(mail.canStep)
        mail.update(route.at(route.stops[4].arrival))
        assertEquals(1, mail.selected)
        mail.step(1)
        assertEquals(4, mail.selected)
        mail.show(1)
        mail.step(-1)
        assertEquals(2, mail.selected)
        mail.step(-1)
        assertEquals(4, mail.selected)
    }

    @Test fun selectionSurvivesNewArrivalsButNotARewindIntoThePast() {
        mail.update(route.at(arrival))
        mail.show()
        assertEquals("berlin", mail.picture(mail.selected))
        mail.flip()
        mail.update(route.at(JourneySchedule.DURATION_MS - 1))
        assertTrue(mail.flipped)
        assertEquals(berlin, mail.selected)
        val position = mail.position
        mail.step(1)
        assertFalse(mail.flipped)
        assertEquals(position + 1, mail.position)
        mail.step(-1)
        assertEquals(berlin, mail.selected)
        mail.update(route.at(arrival - 1))
        assertTrue(mail.selected < berlin)
        assertEquals(1, mail.position)
        mail.step(-1)
        assertEquals(mail.count, mail.position)
        mail.step(1)
        assertEquals(1, mail.position)
        mail.close()
        assertFalse(mail.open)
    }

    @Test fun deliveryWaitsFiveSecondsAndTucksAwayOnDeparture() {
        val delivery = PostcardDelivery()
        delivery.update(route.at(arrival - 1), 0, true)
        delivery.update(route.at(arrival), 100, true)
        assertEquals(0f, delivery.arriving(5099), 0f)
        assertEquals(1f, delivery.arriving(6020), 0f)
        val flight = route.at(route.stops[berlin].departure)
        delivery.update(flight, 90100, true)
        assertEquals(berlin, delivery.stop)
        delivery.update(flight, 90840, true)
        assertEquals(0, delivery.stop)
    }

    @Test fun joiningAtFirstLandingGivesTheCountryCardItsOwnTimeSlot() {
        val delivery = PostcardDelivery()
        val facts = JourneyFacts(route, setOf("de"))
        val frame = route.at(arrival)
        facts.update(frame, 0, true)
        delivery.update(frame, 0, true, facts.preview(0) != null)
        assertEquals("de", facts.preview(3999))
        assertEquals(0f, delivery.arriving(3999), 0f)
        assertNull(facts.preview(4000))
        assertEquals(0f, delivery.arriving(5000), 0f)
        assertTrue(delivery.arriving(5010) > 0)
    }

    @Test fun joiningMidStopHasAShortDelayAndOpeningMailCancelsPreview() {
        val delivery = PostcardDelivery()
        val frame = route.at(arrival + 2000)
        delivery.update(frame, 0, true)
        assertEquals(0f, delivery.arriving(600), 0f)
        assertTrue(delivery.arriving(750) > 0)
        delivery.update(frame, 750, false)
        delivery.update(frame, 3500, true)
        assertEquals(0, delivery.stop)
    }
}
