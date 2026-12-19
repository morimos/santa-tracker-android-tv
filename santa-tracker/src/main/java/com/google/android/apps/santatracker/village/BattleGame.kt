/* Google Santa Tracker Wrap Battle, Copyright 2016 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC. Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import kotlin.math.*

internal enum class BattlePhase { INTRO, PLAY, PAUSE, RESULT, EXIT }
internal enum class BattleCue { HIT, MISS, WRAP, FAIL, MEGA_IN, MEGA_OUT, TRANSITION, END }
internal enum class BattleKey(val bit: Int) { LEFT(1), UP(2), DOWN(4), RIGHT(8), OK(16), BACK(0) }
internal enum class BattleHit(val points: Int,val charge: Double,val label: String) {
    MISS(0,-.03,"wrapbattle_feedback_miss"), OK(10,0.0,"wrapbattle_feedback_okay"),
    GOOD(50,.03,"wrapbattle_feedback_good"), PERFECT(100,.1,"wrapbattle_feedback_perfect")
}
internal data class BattleNote(val beat: Double,val mask: Int,val duration: Double,val group: Int,val last: Boolean) {
    val pair = Integer.bitCount(mask) > 1
}
internal class BattleSong(val bpm: Int,val beats: Int,val notes: List<BattleNote>) {
    val beatMs = 60_000.0/bpm
    val changeAt = ceil((beats+2)/4.0)*4
    companion object {
        fun read(input: InputStream) = input.bufferedReader().use { file ->
            List(4) {
                val header = file.readLine().split(' ')
                require(header[0] == "track")
                BattleSong(header[1].toInt(),header[2].toInt(),List(header[3].toInt()) {
                    val fields = file.readLine().split(' ')
                    BattleNote(fields[0].toDouble(),fields[1].toInt(),fields[2].toDouble(),
                        fields[3].toInt(),fields[4] == "1")
                })
            }
        }
    }
}

/** Note and animation positions use the same unwrapped music clock, including
 * the Web track's lead-in. Only charge decay and hold points use 60 Hz ticks. */
internal class BattleGame(val songs: List<BattleSong>,var muted: Boolean,
                          private val cue: (BattleCue) -> Unit = {}) {
    var phase = BattlePhase.INTRO
        private set
    var round = 0
        private set
    val song get() = songs[round]
    var elapsed = 0.0
        private set
    val beat get() = elapsed/song.beatMs
    val changing get() = beat >= song.beats
    var score = 0
        private set
    var misses = 0
        private set
    var focus = 0
        private set
    var won = false
        private set
    var charge = 0.0
        private set
    var mega = false
        private set
    var feedback: BattleHit? = null
        private set
    var feedbackAt = -1000.0
        private set
    var comboAt = -1000.0
        private set
    var keys = 0
        private set
    var holding = -1
        private set
    // State 0 = pending, 1 = caught, -1 = missed.
    private val state = IntArray(songs.maxOf { it.notes.size })
    private val broken = BooleanArray(state.size)
    val wrapping = doubleArrayOf(-10.0,-10.0)
    val gifts = intArrayOf(0,0)
    val failed = booleanArrayOf(false,false)
    private var side = 0
    private var first = 0
    fun status(index: Int) = state[index]

    private fun start(index: Int) {
        round = index
        if (index == 0) score = 0
        phase = BattlePhase.PLAY
        elapsed = 0.0
        feedback = null
        comboAt = -1000.0
        focus = 0
        won = false
        misses = 0
        first = 0
        charge = 0.0
        mega = false
        side = 0
        wrapping.fill(-10.0)
        state.fill(0)
        broken.fill(false)
        release()
    }

    private fun release() {
        keys = 0
        holding = -1
    }

    fun pause() {
        if (phase != BattlePhase.PLAY) return
        phase = BattlePhase.PAUSE
        release()
        focus = 0
    }

    private fun finish(success: Boolean) {
        won = success
        focus = 0
        phase = BattlePhase.RESULT
        release()
        cue(BattleCue.END)
    }

    fun key(key: BattleKey, down: Boolean = true, eventMs: Double = elapsed) {
        if (!down) {
            keys = keys and key.bit.inv()
            if (holding >= 0 && keys and song.notes[holding].mask == 0) holding = -1
            return
        }
        val ok = key == BattleKey.OK
        val back = key == BattleKey.BACK
        when (phase) {
            BattlePhase.INTRO -> when {
                ok -> start(0)
                back -> phase = BattlePhase.EXIT
            }
            BattlePhase.PLAY -> if (back) pause() else if (keys and key.bit == 0) {
                keys = keys or key.bit
                if (!changing) strike(key,eventMs.coerceIn(max(0.0,elapsed-120),elapsed)/song.beatMs)
            }
            BattlePhase.PAUSE, BattlePhase.RESULT -> {
                val paused = phase == BattlePhase.PAUSE
                val count = if (paused) 4 else 2
                when {
                    back -> phase = if (paused) BattlePhase.PLAY else BattlePhase.EXIT
                    !ok -> {
                        val delta = if (key == BattleKey.UP || key == BattleKey.LEFT) -1 else 1
                        focus = (focus+delta+count)%count
                    }
                    focus == count-1 -> phase = BattlePhase.EXIT
                    !paused || focus == 1 -> start(0)
                    focus == 2 -> muted = !muted
                    else -> phase = BattlePhase.PLAY
                }
            }
            BattlePhase.EXIT -> Unit
        }
    }

    // One initial key-down per note. The OK shortcut preserves the timings of
    // opposing directions on remotes that can only send a single D-pad event.
    private fun strike(key: BattleKey,position: Double) {
        var index = -1
        var distance = Double.MAX_VALUE
        for (i in first until song.notes.size) {
            val n = song.notes[i]
            if (n.beat > position + .4) break
            if (state[i] != 0 || position >= n.beat+n.duration+.4) continue
            val matched = if (key == BattleKey.OK) n.pair else
                n.mask and key.bit != 0 && n.mask and keys == n.mask
            val delta = abs(n.beat-position)
            if (matched && delta < distance) {
                index = i
                distance = delta
            }
        }
        if (index < 0) return
        val hit = when {
            distance*150 < 10 -> BattleHit.PERFECT
            distance*150 < 25 -> BattleHit.GOOD
            else -> BattleHit.OK
        }
        val n = song.notes[index]
        misses = 0
        cue(BattleCue.HIT)
        for (i in index until song.notes.size) {
            val current = song.notes[i]
            if (current.beat != n.beat) break
            if (current.mask != n.mask || state[i] != 0) continue
            // The first song includes two overlapping phrases at beats 20 and 20.5.
            state[i] = 1
            feedback(hit)
            if (current.duration > 0) holding = i
            if (current.last && !broken[current.group]) combo(true,current.group)
        }
    }

    private fun combo(success: Boolean,id: Int) {
        if (success) {
            comboAt = elapsed
            award(50,.05)
        } else broken[id] = true
        // Every pose contains 24 frames played over two beats.
        wrapping[side] = ceil(beat*2)/2
        gifts[side] = (id+round*7)%24
        failed[side] = !success
        side = 1-side
        cue(if (success) BattleCue.WRAP else BattleCue.FAIL)
    }

    private fun feedback(hit: BattleHit) {
        feedback = hit
        feedbackAt = elapsed
        award(hit.points,hit.charge)
    }

    private fun award(points: Int,energy: Double) {
        score += if (mega) points*2 else points
        charge = (charge+energy).coerceIn(0.0,1.0)
        if (!mega && charge >= 1.0) {
            mega = true
            cue(BattleCue.MEGA_IN)
        }
    }

    fun advanceTo(ms: Double) {
        if (phase != BattlePhase.PLAY || ms <= elapsed) return
        val old = elapsed
        elapsed = min(ms,song.changeAt*song.beatMs)
        val tick = 1000.0/60
        val tail = if (holding == -1) 0.0 else song.notes[holding].let { (it.beat+it.duration)*song.beatMs }
        for (frame in (old/tick).toInt()+1..(elapsed/tick).toInt()) {
            if (frame*tick <= tail) award(1,.001)
            if (mega) {
                charge = max(0.0,charge-.0035)
                if (charge == 0.0) {
                    mega = false
                    cue(BattleCue.MEGA_OUT)
                }
            }
        }
        if (elapsed >= tail) holding = -1
        while (first < song.notes.size) {
            val n = song.notes[first]
            if (beat <= n.beat+n.duration+.4) break
            if (state[first] == 0) {
                state[first] = -1
                feedback(BattleHit.MISS)
                cue(BattleCue.MISS)
                if (n.group != -1 && !broken[n.group]) combo(false,n.group)
                if (++misses >= 6) return finish(false)
            }
            first++
        }
        if (old < song.beats*song.beatMs && changing && round < songs.lastIndex) cue(BattleCue.TRANSITION)
        if (elapsed >= song.changeAt*song.beatMs) {
            if (round == songs.lastIndex) finish(true) else start(round+1)
        }
    }

    fun save(): ByteArray {
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { out ->
            out.writeUTF(if (phase == BattlePhase.PLAY) BattlePhase.PAUSE.name else phase.name)
            out.writeBoolean(muted)
            out.writeBoolean(won)
            out.writeBoolean(mega)
            out.writeDouble(charge)
            out.writeDouble(elapsed)
            for (v in intArrayOf(round,focus,score,misses,side,first)) out.writeInt(v)
            state.forEach(out::writeInt)
            broken.forEach(out::writeBoolean)
            wrapping.forEach(out::writeDouble)
            gifts.forEach(out::writeInt)
            failed.forEach(out::writeBoolean)
        }
        return buffer.toByteArray()
    }

    fun restore(data: ByteArray) {
        DataInputStream(data.inputStream()).use { input ->
            phase = BattlePhase.valueOf(input.readUTF())
            muted = input.readBoolean()
            won = input.readBoolean()
            mega = input.readBoolean()
            charge = input.readDouble()
            elapsed = input.readDouble()
            round = input.readInt()
            focus = input.readInt()
            score = input.readInt()
            misses = input.readInt()
            side = input.readInt()
            first = input.readInt()
            state.indices.forEach { state[it] = input.readInt() }
            broken.indices.forEach { broken[it] = input.readBoolean() }
            wrapping.indices.forEach { wrapping[it] = input.readDouble() }
            gifts.indices.forEach { gifts[it] = input.readInt() }
            failed.indices.forEach { failed[it] = input.readBoolean() }
            release()
        }
    }
}
