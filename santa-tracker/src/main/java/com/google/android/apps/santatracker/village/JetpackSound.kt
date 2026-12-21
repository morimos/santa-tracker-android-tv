/* Google Santa Tracker Wichtel-Jetpack, Copyright 2015 Google Inc. All rights reserved.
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
import kotlin.math.*

/** Local counterparts to the Jetpack Klang pickup, pan, thrust and music events. */
internal class JetpackSound(context: VillageScreen) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attr = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attr).setMaxStreams(8).build()
    private fun clips(vararg ids: Int) = ids.map { pool.load(app,it,1) }
    private val effects = mapOf(
        JetpackCue.PICKUP to clips(R.raw.snow_pick1,R.raw.pb_goal,R.raw.snow_pick2),
        JetpackCue.PRESENT to clips(R.raw.jetpack_present),
        JetpackCue.HIT to clips(R.raw.jetpack_hit1,R.raw.jetpack_hit2,R.raw.jetpack_hit3),
        JetpackCue.CLOCK to clips(R.raw.jetpack_clock),
        JetpackCue.IN to clips(R.raw.jetpack_in),
        JetpackCue.OUT to clips(R.raw.jetpack_out)
    )
    private val jet = pool.load(app,R.raw.jetpack_engine,1)
    private val wind = pool.load(app,R.raw.jetpack_wind,1)
    private var engineStream = 0
    private var windStream = 0
    private var music: MediaPlayer? = null
    private var track = 0
    private var requested = false
    private var focused = false
    private var game: JetpackGame? = null
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attr).setOnAudioFocusChangeListener { change ->
            if (requested) {
                focused = change == AudioManager.AUDIOFOCUS_GAIN
                if (focused) game?.let(::update) else silence()
            }
        }.build()

    fun play(cue: JetpackCue) {
        if (!focused) return
        val volume = when (cue) {
            JetpackCue.HIT, JetpackCue.CLOCK -> .64f
            JetpackCue.IN, JetpackCue.OUT, JetpackCue.PRESENT -> .22f
            JetpackCue.PICKUP -> .38f
        }
        pool.play(effects.getValue(cue).random(),volume,volume,1,0,1f)
    }

    fun sync(next: JetpackGame,visible: Boolean) {
        game = next
        if (!visible || next.muted || !(next.active || next.phase == JetpackPhase.RESULT)) {
            if (requested) {
                requested = false
                focused = false
                silence()
                manager.abandonAudioFocusRequest(request)
            }
            return
        }
        if (!requested) {
            requested = true
            focused = manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        if (focused) update(next)
    }

    private fun update(g: JetpackGame) {
        val next = when {
            g.phase == JetpackPhase.RESULT -> R.raw.rail_end
            g.seconds <= 10 -> R.raw.rail_hurry
            else -> R.raw.rail_game
        }
        if (track != next) {
            music?.release()
            track = next
            music = MediaPlayer.create(app,next,attr,0)?.apply {
                setVolume(.26f,.26f)
                if (next != R.raw.rail_end) setOnCompletionListener {
                    if (music === it && focused) {
                        it.seekTo(if (next == R.raw.rail_hurry) 2051L else 2376L,MediaPlayer.SEEK_CLOSEST)
                        it.start()
                    }
                }
                start()
            }
        }
        if (!g.active) return stopLoops()
        val pan = ((g.x/JetpackGame.WIDTH-.5)*1.7).toFloat().coerceIn(-.75f,.75f)
        val volume = hypot(g.vx,g.vy).toFloat().coerceIn(.5f,1f)
        val left = volume*min(1f,1f-pan)
        val right = volume*min(1f,1f+pan)
        if (engineStream == 0) engineStream = pool.play(jet,.1f,.1f,2,-1,1f)
        if (windStream == 0) windStream = pool.play(wind,.1f,.1f,2,-1,1f)
        if (engineStream != 0) pool.setVolume(engineStream,.24f*left,.24f*right)
        if (windStream != 0) pool.setVolume(windStream,.38f*left,.38f*right)
    }

    private fun stopLoops() {
        if (engineStream != 0) pool.stop(engineStream)
        if (windStream != 0) pool.stop(windStream)
        engineStream = 0
        windStream = 0
    }

    private fun silence() {
        music?.release()
        music = null
        track = 0
        stopLoops()
        pool.autoPause()
    }

    override fun close() {
        requested = false
        focused = false
        silence()
        manager.abandonAudioFocusRequest(request)
        pool.release()
    }
}
