/* Google Santa Tracker Mercator, Copyright 2015 Google Inc. All rights reserved.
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

/** Klang event equivalents, played from local Ogg files. */
internal class MercatorSound(context: Context) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attributes).setMaxStreams(5).build()
    private val effects = mapOf(
        MercatorCue.PICKUP to R.raw.mercator_pickup,
        MercatorCue.PLACE to R.raw.mercator_place,
        MercatorCue.MATCH to R.raw.mercator_success,
        MercatorCue.LEVEL to R.raw.mercator_nextlevel,
        MercatorCue.CLOSE to R.raw.gum_close,
        MercatorCue.OPEN to R.raw.gum_open
    ).mapValues { pool.load(app,it.value,1) }
    private var requested = false
    private var focused = false
    private var track = 0
    private var music: MediaPlayer? = null
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes).setOnAudioFocusChangeListener { change ->
            if (requested) {
                focused = change == AudioManager.AUDIOFOCUS_GAIN
                if (focused) startMusic() else silence()
            }
        }.build()

    fun play(cue: MercatorCue) {
        if (focused) pool.play(effects.getValue(cue),.52f,.52f,1,0,1f)
    }

    fun sync(game: MercatorGame, visible: Boolean) {
        if (!visible || game.muted || game.phase == MercatorPhase.PAUSE || game.phase == MercatorPhase.EXIT) {
            if (requested) {
                requested = false
                focused = false
                silence()
                manager.abandonAudioFocusRequest(request)
            }
            return
        }
        val next = when {
            game.phase == MercatorPhase.RESULT -> R.raw.rail_end
            game.seconds <= 10 -> R.raw.rail_hurry
            game.level > 1 -> R.raw.rail_game
            else -> R.raw.maker_music
        }
        if (requested && track == next) return
        track = next
        if (!requested) {
            requested = true
            focused = manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        if (focused) startMusic()
    }

    private fun startMusic() {
        music?.release()
        music = MediaPlayer.create(app,track,attributes,0)?.apply {
            setVolume(.26f,.26f)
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
        focused = false
        requested = false
        silence()
        manager.abandonAudioFocusRequest(request)
        pool.release()
    }
}
