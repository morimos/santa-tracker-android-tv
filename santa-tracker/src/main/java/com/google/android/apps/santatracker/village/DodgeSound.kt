/* Google Santa Tracker Snow Dodgeball, Copyright 2025 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import com.google.android.apps.santatracker.R

/** Snow Dodgeball uses Snowball Storm’s throw and impact groups. */
internal class DodgeSound(context: VillageScreen) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attr = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attr).setMaxStreams(8).build()
    private val tosses = listOf(R.raw.snow_toss1, R.raw.snow_toss2).map { pool.load(app, it, 1) }
    private val hits = listOf(R.raw.snow_hit1, R.raw.snow_hit2, R.raw.snow_hit3).map { pool.load(app, it, 1) }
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

    fun play(cue: DodgeCue) {
        if (!focused) return
        val id = when (cue) {
            DodgeCue.THROW -> tosses.random()
            DodgeCue.HIT -> hits.random()
        }
        pool.play(id, .57f, .57f, 1, 0, 1f)
    }

    fun sync(game: DodgeGame, visible: Boolean) {
        val next = when {
            !visible || game.muted -> 0
            game.phase == DodgePhase.RESULT -> R.raw.rail_end
            !game.active -> 0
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
                    it.seekTo(2376L, MediaPlayer.SEEK_CLOSEST)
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
