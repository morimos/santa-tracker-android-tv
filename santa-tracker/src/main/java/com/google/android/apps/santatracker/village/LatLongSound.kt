/* Google Santa Tracker Present Delivery, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import com.google.android.apps.santatracker.R

/** The conveyor runs continuously. Its pitch follows the original Klang speed parameter. */
internal class LatLongSound(context: Context) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setMaxStreams(10).setAudioAttributes(attributes).build()
    private val effects = mapOf(
        LatLongCue.OVER to R.raw.latlong_over,
        LatLongCue.FAILURE to R.raw.battle_miss,
        LatLongCue.SUCCESS to R.raw.latlong_success,
        LatLongCue.JETPACK to R.raw.latlong_jetpack,
        LatLongCue.CLOSE to R.raw.gum_close,
        LatLongCue.OPEN to R.raw.gum_open
    ).mapValues { pool.load(app, it.value, 1) }
    private val conveyor = pool.load(app, R.raw.latlong_conveyor, 1)
    private var loop = 0
    private var speed = -1
    private var music: MediaPlayer? = null
    private var track = 0
    private var focused = false
    private var requested = false
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes).setOnAudioFocusChangeListener { change ->
            if (requested) {
                focused = change == AudioManager.AUDIOFOCUS_GAIN
                if (focused) update() else silence()
            }
        }.build()

    fun play(cue: LatLongCue) {
        if (!focused) return
        val volume = when (cue) {
            LatLongCue.OVER -> .24f
            LatLongCue.JETPACK -> .36f
            else -> .5f
        }
        val rate = if (cue == LatLongCue.JETPACK) .9f + Math.random().toFloat() * .3f else 1f
        pool.play(effects.getValue(cue), volume, volume, 1, 0, rate)
    }

    fun sync(game: LatLongGame, visible: Boolean) {
        val next = when {
            !visible || game.muted -> 0
            game.phase == LatLongPhase.RESULT -> R.raw.rail_end
            !game.active -> 0
            game.seconds <= 10 -> R.raw.rail_hurry
            else -> R.raw.rail_game
        }
        val newSpeed = if (game.active) game.speed else -1
        if (next == track) {
            if (focused && (speed != newSpeed || loop == 0 && newSpeed >= 0)) {
                speed = newSpeed
                belt()
            }
            return
        }
        speed = newSpeed
        track = next
        if (next == 0) {
            requested = false
            focused = false
            silence()
            manager.abandonAudioFocusRequest(request)
            return
        }
        if (!requested) {
            requested = true
            focused = manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        if (focused) update()
    }

    private fun belt() {
        val rate = 1f + .5f * speed / 96f
        when {
            speed < 0 -> stopBelt()
            loop == 0 -> loop = pool.play(conveyor, .14f, .14f, 2, -1, rate)
            else -> pool.setRate(loop, rate)
        }
    }

    private fun stopBelt() {
        if (loop != 0) pool.stop(loop)
        loop = 0
    }

    private fun update() {
        belt()
        music?.release()
        music = MediaPlayer.create(app, track, attributes, 0)?.apply {
            setVolume(.26f, .26f)
            if (track != R.raw.rail_end) setOnCompletionListener {
                if (music === it && focused) {
                    it.seekTo(if (track == R.raw.rail_hurry) 2051L else 2376L, MediaPlayer.SEEK_CLOSEST)
                    it.start()
                }
            }
            start()
        }
    }

    private fun silence() {
        music?.release()
        music = null
        stopBelt()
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
