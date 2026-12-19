/* Google Santa Tracker Runner, Copyright 2015 Google Inc. All rights reserved.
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

/** Runner has three dedicated sounds. Klang routes collisions to Jetpack's hit group. */
internal class RunnerSound(context: VillageScreen) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attr = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attr).setMaxStreams(8).build()
    private val jump = pool.load(app, R.raw.runner_jump1, 1)
    private val doubleJump = pool.load(app, R.raw.runner_jump2, 1)
    private val pickup = pool.load(app, R.raw.runner_present, 1)
    private val hits = listOf(R.raw.jetpack_hit1, R.raw.jetpack_hit2, R.raw.jetpack_hit3).map {
        pool.load(app, it, 1)
    }
    private var music: MediaPlayer? = null
    private var track = 0
    private var requested = false
    private var focused = false
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attr).setOnAudioFocusChangeListener { change ->
            if (requested) {
                focused = change == AudioManager.AUDIOFOCUS_GAIN
                if (focused) update() else silence()
            }
        }.build()

    fun play(cue: RunnerCue) {
        if (!focused) return
        val id = when (cue) {
            RunnerCue.JUMP -> jump
            RunnerCue.DOUBLE -> doubleJump
            RunnerCue.HIT -> hits.random()
            RunnerCue.PRESENT -> pickup
        }
        val gain = if (cue == RunnerCue.PRESENT) .27f else .57f
        pool.play(id, gain, gain, 1, 0, 1f)
    }

    fun sync(game: RunnerGame, visible: Boolean) {
        val next = when {
            !visible || game.muted -> 0
            game.phase == RunnerPhase.RESULT -> R.raw.rail_end
            !game.active -> 0
            game.seconds <= 10 -> R.raw.rail_hurry
            else -> R.raw.rail_game
        }
        if (track == next) return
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

    private fun update() {
        music?.release()
        music = MediaPlayer.create(app, track, attr, 0)?.apply {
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
