/* Google Santa Tracker Present Drop, Copyright 2015 Google Inc. All rights reserved.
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

/** pd_* events share score and miss groups with the Express. Keep the rope loop positional. */
internal class PresentDropSound(context: VillageScreen) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attr = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attr).setMaxStreams(8).build()
    private val drop = pool.load(app, R.raw.presentdrop_drop, 1)
    private val level = pool.load(app, R.raw.gum_level, 1)
    private val pull = pool.load(app, R.raw.presentdrop_pull, 1)
    private val misses = listOf(R.raw.express_miss1, R.raw.express_miss2).map { pool.load(app, it, 1) }
    private val points = listOf(R.raw.express_pick1, R.raw.express_pick2, R.raw.express_pick3).map {
        pool.load(app, it, 1)
    }
    private var rope = 0
    private var lastPan = -1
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

    fun play(cue: PresentDropCue) {
        if (!focused) return
        val id = when (cue) {
            PresentDropCue.DROP -> drop
            PresentDropCue.LEVEL -> level
            PresentDropCue.MISS -> misses.random()
            PresentDropCue.SCORE -> points.random()
        }
        val gain = when (cue) {
            PresentDropCue.LEVEL -> TvSoundLevels.LEVEL
            PresentDropCue.DROP -> .5f
            else -> .3f
        }
        pool.play(id, gain, gain, 1, 0, 1f)
    }

    private fun stopRope() {
        if (rope != 0) pool.stop(rope)
        rope = 0
        lastPan = -1
    }

    private fun pull(game: PresentDropGame) {
        if (!focused || !game.moving) {
            stopRope()
            return
        }
        if (rope != 0 && lastPan == game.tick / 6) return
        lastPan = game.tick / 6
        val pan = ((game.x.toFloat() - 225) / 455 * 2 - 1).coerceIn(-.5f,.5f)
        val left = .35f * (1 - pan)
        val right = .35f * (1 + pan)
        if (rope == 0) rope = pool.play(pull,left,right,1,-1,1f)
        else pool.setVolume(rope,left,right)
    }

    fun sync(game: PresentDropGame, visible: Boolean) {
        val next = when {
            !visible || game.muted -> 0
            game.phase == PresentDropPhase.RESULT -> R.raw.rail_end
            !game.active -> 0
            game.seconds <= 10 -> R.raw.rail_hurry
            else -> R.raw.rail_game
        }
        if (track == next) {
            if (track != 0) pull(game)
            return
        }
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
        pull(game)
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
        stopRope()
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
