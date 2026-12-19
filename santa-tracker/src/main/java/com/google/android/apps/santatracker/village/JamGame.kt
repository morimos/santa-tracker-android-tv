/* Google Santa Tracker Jam Band, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import kotlin.random.Random

internal enum class JamKey { UP, DOWN, LEFT, RIGHT, OK, BACK, MENU }
internal enum class JamPhase { STAGE, PAUSE, EXIT }

// The first five slots run left to right. The sixth sits at the front of the stage.
internal const val JAM_FRONT = 5
internal const val JAM_TRAY = 6
internal const val JAM_SOUND = 10
internal const val JAM_SHUFFLE = 11
internal val jamOrder = intArrayOf(5,4,1,0,7,2,6,3,8,9)
internal val jamPattern = intArrayOf(0,1,0,1,0,1)
internal val jamGain = floatArrayOf(.6f,.8f,1f,.8f,.6f,1f)

internal data class JamNote(val player: Int, val slot: Int, val start: Long, val previous: Int) {
    fun playing(frame: Long) = if (frame < start) previous else slot
    val clip get() = 2*player + jamPattern[slot]
}

/** Immutable snapshots shared with the audio thread. Switching a part keeps
 * the previous pattern going until the downbeat. Removing it stops it now. */
internal class JamBand(val notes: List<JamNote> = emptyList(), val origin: Long = 0) {
    fun at(slot: Int) = notes.firstOrNull { it.slot == slot }
    fun find(player: Int) = notes.firstOrNull { it.player == player }

    fun arrange(seats: IntArray, frame: Long): JamBand {
        val next = (frame / JAM_BAR + 1) * JAM_BAR
        val parts = buildList {
            seats.forEachIndexed { index, player ->
                if (player >= 0) {
                    val old = find(player)
                    add(if (old?.slot == index) old else JamNote(player,index,next,old?.playing(frame) ?: -1))
                }
            }
        }
        return JamBand(parts,if (notes.isEmpty()) next else origin)
    }
}

internal class JamGame(var muted: Boolean, private val random: Random = Random.Default) {
    var phase = JamPhase.STAGE
        private set
    var menu = 0
        private set
    var focus = JAM_TRAY
        private set
    var tray = 0
        private set
    var held = -1
        private set
    var band = JamBand()
        private set
    private var lastSlot = 2
    private var pickup = JAM_TRAY
    val onTray get() = focus == JAM_TRAY
    val carrying get() = held >= 0
    val selected get() = if (onTray) jamOrder.getOrNull(tray) ?: -1 else band.at(focus)?.player ?: -1

    private fun seats() = IntArray(6) { band.at(it)?.player ?: -1 }

    // Preserve the Web configuration order (right to left, then the front).
    // No share URL, remote request or analytics.
    fun save(): String {
        val ids = seats()
        ids.reverse(0,5)
        return ids.joinToString(",")
    }

    fun restore(data: String, frame: Long = 0) {
        val ids = data.split(',').map { it.toIntOrNull() ?: return }.toIntArray()
        if (ids.size != 6 || ids.any { it !in -1..9 }) return
        val placed = ids.filter { it >= 0 }
        if (placed.distinct().size != placed.size) return
        ids.reverse(0,5)
        band = JamBand().arrange(ids,frame)
        tray = jamOrder.indexOfFirst { it !in ids }
    }

    private fun cancel() {
        if (carrying) focus = pickup
        held = -1
    }

    fun pause() {
        if (phase != JamPhase.STAGE) return
        cancel()
        menu = 0
        phase = JamPhase.PAUSE
    }

    private fun pauseKey(key: JamKey) {
        when (key) {
            JamKey.UP, JamKey.LEFT -> menu = (menu+3)%4
            JamKey.DOWN, JamKey.RIGHT -> menu = (menu+1)%4
            JamKey.BACK, JamKey.MENU -> phase = JamPhase.STAGE
            JamKey.OK -> when (menu) {
                0 -> phase = JamPhase.STAGE
                1 -> {
                    band = JamBand()
                    tray = 0
                    focus = JAM_TRAY
                    lastSlot = 2
                    phase = JamPhase.STAGE
                }
                2 -> muted = !muted
                3 -> phase = JamPhase.EXIT
            }
        }
    }

    private fun move(key: JamKey) {
        when (key) {
            JamKey.LEFT, JamKey.RIGHT -> {
                val d = if (key == JamKey.LEFT) -1 else 1
                if (onTray) {
                    if (!carrying) tray = (tray+d+12)%12
                } else focus = (focus+d+6)%6
            }
            JamKey.UP -> focus = if (onTray && carrying) JAM_FRONT else lastSlot
            JamKey.DOWN -> if (!onTray) focus = if (focus == JAM_FRONT) JAM_TRAY else JAM_FRONT
            else -> return
        }
        if (focus < JAM_FRONT) lastSlot = focus
    }

    private fun drop(frame: Long) {
        val slots = seats()
        val from = slots.indexOf(held)
        if (from >= 0) slots[from] = slots.getOrElse(focus) { -1 }
        if (!onTray) slots[focus] = held
        band = band.arrange(slots,frame)
        if (onTray) tray = jamOrder.indexOf(held)
        if (pickup == JAM_TRAY && !onTray) {
            focus = JAM_TRAY
            // Advance directly to the next available musician in the drawer.
            while (jamOrder[tray] in slots) tray = (tray+1)%10
        }
        held = -1
    }

    /** Return a player id for a short preview, only when taking a new player. */
    fun key(key: JamKey, frame: Long): Int {
        when (phase) {
            JamPhase.EXIT -> return -1
            JamPhase.PAUSE -> pauseKey(key)
            JamPhase.STAGE -> when (key) {
                JamKey.BACK -> if (carrying) cancel() else pause()
                JamKey.MENU -> pause()
                JamKey.OK -> when {
                    carrying -> drop(frame)
                    onTray && tray == JAM_SOUND -> muted = !muted
                    onTray && tray == JAM_SHUFFLE -> {
                        val players = jamOrder.toList().shuffled(random).take(6)
                        band = JamBand().arrange(players.toIntArray(),frame)
                    }
                    selected < 0 -> {
                        focus = JAM_TRAY
                        if (tray >= JAM_SOUND) tray = 0
                    }
                    else -> {
                        held = selected
                        pickup = focus
                        if (onTray) {
                            val current = band.find(held)
                            focus = current?.slot ?: listOf(lastSlot,2,1,3,0,4,5)
                                .firstOrNull { band.at(it) == null } ?: lastSlot
                            if (focus < JAM_FRONT) lastSlot = focus
                            if (current == null) return held
                        }
                    }
                }
                else -> move(key)
            }
        }
        return -1
    }
}
