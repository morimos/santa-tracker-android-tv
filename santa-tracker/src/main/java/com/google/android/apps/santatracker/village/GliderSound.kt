/* Google Santa Tracker Glider, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import com.google.android.apps.santatracker.R

/** Glider shares the generic score group, Jetpack clock and three crash clips. */
internal class GliderSound(context: VillageScreen) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attr = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attr).setMaxStreams(8).build()
    private fun clips(vararg ids: Int) = ids.map { pool.load(app, it, 1) }
    private val effects = mapOf(
        GliderCue.DROP to clips(R.raw.glider_drop),
        GliderCue.SCORE to clips(R.raw.snow_pick1, R.raw.pb_goal, R.raw.snow_pick2),
        GliderCue.CRASH to clips(R.raw.jetpack_hit1, R.raw.jetpack_hit2, R.raw.jetpack_hit3),
        GliderCue.CLOCK to clips(R.raw.jetpack_clock)
    )
    private val wind = pool.load(app, R.raw.glider_wind, 1)
    private var windStream = 0
    private var music: MediaPlayer? = null
    private var track = 0
    private var requested = false
    private var focused = false
    private var game: GliderGame? = null
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attr).setOnAudioFocusChangeListener { change ->
            if (requested) {
                focused = change == AudioManager.AUDIOFOCUS_GAIN
                if (focused) game?.let(::update) else silence()
            }
        }.build()

    fun play(cue: GliderCue) {
        if (!focused) return
        val volume = if (cue == GliderCue.DROP) .36f else .56f
        pool.play(effects.getValue(cue).random(), volume, volume, 1, 0, 1f)
    }

    fun sync(next: GliderGame, visible: Boolean) {
        if (!visible || next.muted || !(next.active || next.phase == GliderPhase.RESULT)) {
            if (requested) stop()
            return
        }
        game = next
        if (!requested) {
            requested = true
            focused = manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        if (focused) update(next)
    }

    private fun update(g: GliderGame) {
        val next = when {
            g.phase == GliderPhase.RESULT -> R.raw.rail_end
            g.seconds <= 10 -> R.raw.rail_hurry
            else -> R.raw.rail_game
        }
        if (track != next) {
            music?.release()
            track = next
            music = MediaPlayer.create(app, next, attr, 0)?.apply {
                setVolume(.26f, .26f)
                if (next != R.raw.rail_end) setOnCompletionListener {
                    if (music === it && focused) {
                        it.seekTo(if (next == R.raw.rail_hurry) 2051L else 2376L, MediaPlayer.SEEK_CLOSEST)
                        it.start()
                    }
                }
                start()
            }
        }
        if (g.active && windStream == 0) windStream = pool.play(wind, .4f, .4f, 2, -1, 1f)
        if (!g.active) stopWind()
    }

    private fun stopWind() {
        if (windStream != 0) pool.stop(windStream)
        windStream = 0
    }

    private fun silence() {
        music?.release()
        music = null
        track = 0
        stopWind()
        pool.autoPause()
    }

    private fun stop() {
        requested = false
        focused = false
        game = null
        silence()
        manager.abandonAudioFocusRequest(request)
    }

    override fun close() {
        if (requested) stop()
        pool.release()
    }
}
