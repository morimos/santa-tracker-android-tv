// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class VillageRoomsTest {
    private val rooms = VillageRooms()
    private val pending = mutableListOf<VillageRooms.Ticket>()
    private val model = VillageModel()

    private fun travel(from: Float, target: Stop): Boolean {
        model.select(target)
        return rooms.prepare(model.page, from, model.camera()) { pending.add(it) }
    }

    private fun finishAll() {
        pending.forEach { assertTrue(rooms.finish(it)) }
        pending.clear()
    }

    @Test fun neighboursLoadAheadWithoutBlockingTheCurrentRow() {
        assertTrue(travel(0f, Stop.PLAY))
        assertTrue(pending.isEmpty())
        assertTrue(travel(0f, Stop.CODE))
        assertEquals(VillageRoom.Workshop, pending.single().room)
        val lab = model.camera()
        assertFalse(travel(lab, Stop.PRESENT))
        assertFalse(travel(lab, Stop.EXPRESS))
        assertEquals(listOf(VillageRoom.Workshop, VillageRoom.Kitchen), pending.map { it.room })
        assertTrue(rooms.finish(pending.removeAt(0)))
        assertTrue(travel(lab, Stop.EXPRESS))
        assertFalse(rooms.ready(VillageRoom.Kitchen))
    }

    @Test fun trackerKeepsFocusedRoomAndNeighboursWithThePreviousDivider() {
        assertFalse(travel(0f, Stop.TOP))
        finishAll()
        assertTrue(travel(model.camera(), Stop.BATTLE))
        val disco = model.camera()
        model.select(Stop.MENU)
        val dropped = mutableSetOf<VillageRoom>()
        rooms.trim(model.page) { dropped.add(it) }
        val kept = setOf(VillageRoom.Wrapping, VillageRoom.Disco, VillageRoom.Gym)
        assertEquals(VillageRoom.entries.toSet() - kept, dropped)
        assertTrue(travel(disco, Stop.BATTLE))
        assertTrue(pending.isEmpty())
        assertEquals(Stop.BATTLE, model.focus)
    }

    @Test fun returnToTopReloadsEveryMissingRoomBeforeScrollingAndReleasesItAfterArrival() {
        model.select(Stop.TOP)
        val bottom = model.camera()
        assertFalse(travel(bottom, Stop.TOP))
        finishAll()
        assertTrue(rooms.ready(VillageRoom.Finale))
        assertTrue(rooms.ready(VillageRoom.Gym))
        assertFalse(rooms.ready(VillageRoom.Disco))
        assertFalse(travel(bottom, Stop.PLAY))
        assertTrue(rooms.finish(pending.removeAt(pending.lastIndex)))
        assertFalse(travel(bottom, Stop.PLAY))
        finishAll()
        assertTrue(travel(bottom, Stop.PLAY))
        val dropped = mutableListOf<VillageRoom>()
        rooms.trim(model.page) { dropped.add(it) }
        assertEquals(VillageRoom.entries, dropped)
        assertTrue(travel(0f, Stop.CODE))
        assertEquals(VillageRoom.Workshop, pending.single().room)
    }

    @Test fun supersededLoadsCannotFillATrimmedCacheOrPublishOverTheirReplacement() {
        assertFalse(travel(0f, Stop.TOP))
        val stale = pending.toList()
        pending.clear()
        assertTrue(travel(0f, Stop.PLAY))
        rooms.trim(model.page) { fail("No room finished decoding") }
        assertFalse(travel(0f, Stop.PRESENT))
        for (ticket in stale) {
            assertTrue(ticket.cancelled)
            assertFalse(rooms.finish(ticket))
        }
        assertEquals(listOf(VillageRoom.Workshop, VillageRoom.Kitchen), pending.map { it.room })
        assertTrue(pending.none { it.cancelled })
        assertFalse(rooms.ready(VillageRoom.Workshop))
        finishAll()
        assertTrue(travel(0f, Stop.PRESENT))
    }

    @Test fun eachLateBitmapBelongsToOneBatchAndAllItsLayersExist() {
        val files = mutableSetOf<String>()
        val assets = File("src/main/assets/dorf")
        for (room in VillageRoom.entries) {
            for (file in room.files) {
                assertTrue(file, files.add(file))
                assertTrue(file, File(assets, file).isFile)
            }
            for (layer in room.layers.toList() + room.cards.map { it.asset }) {
                assertTrue(layer, File(assets, "$layer.json").isFile)
            }
        }
    }

    @Test fun everyVillageCardCanResumeWithoutReloadingTheVisibleRoomOrDivider() {
        val stops = villageSections.flatMap { it.cards } + Stop.TOP
        for (stop in stops) {
            travel(0f, stop)
            finishAll()
            val camera = model.camera()
            rooms.trim(model.page) {}
            assertTrue(stop.name, travel(camera, stop))
            assertTrue(stop.name, pending.isEmpty())
            for (room in VillageRoom.entries) {
                val visible = camera + VH > room.top && camera < room.end
                if (visible) assertTrue("$stop needs $room", rooms.ready(room))
                if (!room.near(model.page)) assertFalse("$stop retained $room", rooms.ready(room))
            }
        }
    }
}
