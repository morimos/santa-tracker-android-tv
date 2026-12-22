// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import java.util.EnumMap

// The first four sections stay resident. Each later batch also owns its trailing divider.
internal enum class VillageRoom(
    val cards: List<Stop>, val top: Int, val end: Int, val files: List<String>, vararg val layers: String
) {
    Workshop(workshopCards, WORKSHOP, WORKSHOP_END,
        listOf("toymaking_0.webp", "toymaking_4.webp", "toy_divider.webp"), "toymaking_2"),
    Kitchen(kitchenCards, KITCHEN, KITCHEN_END,
        listOf("kitchen_0.webp", "kitchen_2.webp", "kitchen_4.webp", "kitchen_divider.webp"), "kitchen_1"),
    Nursery(nurseryCards, NURSERY, NURSERY_END,
        listOf("nursery_0.webp", "nursery_divider.webp"), "nursery_1", "nursery_3"),
    Greenhouse(greenhouseCards, GREENHOUSE, GREENHOUSE_END,
        listOf("greenhouse_0.png", "greenhouse_3.png", "greenhouse_divider.webp"), "greenhouse_1", "greenhouse_2"),
    Wrapping(wrappingCards, WRAPPING, WRAPPING_END,
        listOf("wrapping_0.webp", "wrapping_3.webp", "wrapping_divider.webp"), "wrapping_1", "wrapping_2"),
    Disco(discoCards, DISCO, DISCO_END,
        listOf("disco_0.webp", "disco_divider.webp"), "disco_1", "disco_2"),
    Gym(gymCards, GYM, GYM_END,
        listOf("gym_0.webp", "gym_divider.webp"), "gym_1", "gym_2"),
    Finale(footerCards, FINALE, COLLECTION + VH,
        listOf("footer_0.webp", "bg_finalscore.webp", "penguin_swim_banner.webp") +
            collectionCards.map { it.asset + ".webp" });

    // The collection and its return button share the final batch with the two games.
    fun near(page: Int) = kotlin.math.abs(cards.first().row - minOf(page, Stop.DODGE.row)) <= 1
}

// Only the UI thread manages tickets. A discarded batch may finish decoding, but it
// cannot replace a newer request for the same room or repopulate the trimmed cache.
internal class VillageRooms {
    class Ticket(val room: VillageRoom) {
        @Volatile var cancelled = false
            internal set
        var ready = false
            internal set
    }
    private val loads = EnumMap<VillageRoom, Ticket>(VillageRoom::class.java)

    fun ready(room: VillageRoom) = loads[room]?.ready == true

    fun request(room: VillageRoom, start: (Ticket) -> Unit) {
        if (room in loads) return
        val ticket = Ticket(room)
        loads[room] = ticket
        start(ticket)
    }

    // Prefetch both neighbours. Only wait for rooms the camera actually crosses.
    fun prepare(page: Int, from: Float, goal: Float, start: (Ticket) -> Unit): Boolean {
        val top = minOf(from, goal)
        val bottom = maxOf(from, goal) + VH
        var clear = true
        for (room in VillageRoom.entries) {
            val crossed = bottom > room.top && top < room.end
            if (crossed || room.near(page)) request(room, start)
            if (crossed && !ready(room)) clear = false
        }
        return clear
    }

    fun finish(ticket: Ticket): Boolean {
        if (loads[ticket.room] !== ticket || ticket.ready) return false
        ticket.ready = true
        return true
    }

    fun trim(page: Int, drop: (VillageRoom) -> Unit) {
        for (room in VillageRoom.entries) {
            if (room.near(page)) continue
            val ticket = loads.remove(room) ?: continue
            if (ticket.ready) drop(room) else ticket.cancelled = true
        }
    }
}
