/* Google Santa Tracker Jam Band, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

internal const val JAM_RATE = 44100
internal const val JAM_BAR = JAM_RATE * 2L   // Four beats at 120 BPM

/** One stereo output for all six performers. Use Klang's explicit loop_end in
 * seconds. Some of the short Ogg files contain 32 extra frames after the loop. */
internal class JamMixer {
    companion object {
        const val BLOCK = 441
        fun frames(clip: Int) = JAM_RATE * if (clip in 2..6) 8 else 16
    }

    private val mix = FloatArray(BLOCK*2)
    private val target = FloatArray(20)
    private val level = FloatArray(20)
    private val playing = arrayOfNulls<ShortArray>(20)
    val pcm = ShortArray(BLOCK*2)

    // The sample provider never blocks. Decoding runs outside this audio thread.
    fun render(band: JamBand, frame: Long, sample: (Int) -> ShortArray?) {
        target.fill(0f)
        for (i in band.notes.indices) {
            val part = band.notes[i]
            val slot = part.playing(frame)
            if (slot < 0) continue
            val clip = 2*part.player + jamPattern[slot]
            target[clip] = jamGain[slot]
            if (playing[clip] == null) playing[clip] = sample(clip)
        }
        mix.fill(0f)
        for (clip in playing.indices) {
            val data = playing[clip] ?: continue
            val goal = target[clip]
            var gain = level[clip]
            val step = if (goal < gain) -1f/(JAM_RATE/5) else 1f/BLOCK
            var pos = 2 * Math.floorMod(frame-band.origin, data.size/2L).toInt()
            for (i in pcm.indices step 2) {
                if (goal != gain) {
                    gain = if (step < 0) maxOf(goal,gain+step) else minOf(goal,gain+step)
                }
                mix[i] += data[pos++]*gain
                mix[i+1] += data[pos++]*gain
                if (pos == data.size) pos = 0
            }
            level[clip] = gain
            if (gain == 0f) playing[clip] = null
        }
        for (i in pcm.indices) pcm[i] = (mix[i]*.48f).toInt().coerceIn(-32768,32767).toShort()
    }
}
