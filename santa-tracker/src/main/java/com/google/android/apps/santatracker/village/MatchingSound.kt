/* Google Santa Tracker Matching, Copyright 2015 Google Inc. All rights reserved.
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

/** The three opening recordings, close and match are scene-specific. */
internal class MatchingSound(context: Context) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attributes).setMaxStreams(8).build()
    private val opening = listOf(R.raw.matching_open1, R.raw.matching_open2, R.raw.matching_open3)
        .map { pool.load(app, it, 1) }
    private val effects = mapOf(
        MatchingCue.CLOSE to R.raw.matching_close,
        MatchingCue.MATCH to R.raw.matching_match,
        MatchingCue.MISS to R.raw.battle_miss,
        MatchingCue.LEVEL to R.raw.gum_level,
        MatchingCue.COVER to R.raw.gum_close,
        MatchingCue.REVEAL to R.raw.gum_open
    ).mapValues { pool.load(app, it.value, 1) }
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

    fun play(cue: MatchingCue) {
        if (!focused) return
        val id = if (cue == MatchingCue.OPEN) opening.random() else effects.getValue(cue)
        val volume = if (cue == MatchingCue.LEVEL) TvSoundLevels.LEVEL else .5f
        pool.play(id, volume, volume, 1, 0, 1f)
    }

    fun sync(game: MatchingGame, visible: Boolean) {
        val next = when {
            !visible || game.muted -> 0
            game.phase == MatchingPhase.RESULT -> R.raw.rail_end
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
        if (focused) startMusic()
    }

    private fun startMusic() {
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
