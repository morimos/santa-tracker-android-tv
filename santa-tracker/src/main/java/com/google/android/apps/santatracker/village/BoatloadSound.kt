/* Google Santa Tracker Boatload, Copyright 2015 Google Inc. All rights reserved.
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

/** Boat ambience, two independent shooting samples, and the shared in-game music. */
internal class BoatloadSound(context: VillageScreen) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attributes).setMaxStreams(8).build()
    private fun clip(id: Int) = pool.load(app, id, 1)
    private val red = clip(R.raw.rail_score)
    private val yellow = clip(R.raw.boatload_yellow)
    private val ice = clip(R.raw.boatload_ice)
    private val water = clip(R.raw.boatload_water)
    private val shots = intArrayOf(clip(R.raw.boatload_shoot1), clip(R.raw.boatload_shoot2))
    private val rope = clip(R.raw.boatload_rope)
    private val river = clip(R.raw.rail_ambient)
    private var stretching = 0
    private var ambient = 0
    private var music: MediaPlayer? = null
    private var track = 0
    private var requested = false
    private var focused = false
    private var game: BoatloadGame? = null
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes).setOnAudioFocusChangeListener { change ->
            if (requested) {
                focused = change == AudioManager.AUDIOFOCUS_GAIN
                if (focused) game?.let(::update) else silence()
            }
        }.build()

    fun play(cue: BoatloadCue) {
        if (!focused) return
        val id = when (cue) {
            BoatloadCue.SHOT -> shots.random()
            BoatloadCue.ICE -> ice
            BoatloadCue.WATER -> water
            BoatloadCue.RED -> red
            BoatloadCue.YELLOW -> yellow
        }
        val gain = if (cue == BoatloadCue.ICE) .35f else .5f
        pool.play(id, gain, gain, 1, 0, 1f)
    }

    fun sync(next: BoatloadGame, visible: Boolean) {
        if (!visible || next.muted || !(next.active || next.phase == BoatloadPhase.RESULT)) {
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

    private fun update(state: BoatloadGame) {
        val wanted = when {
            state.phase == BoatloadPhase.RESULT -> R.raw.rail_end
            state.seconds <= 10 -> R.raw.rail_hurry
            else -> R.raw.rail_game
        }
        if (wanted != track) {
            music?.release()
            track = wanted
            music = MediaPlayer.create(app, wanted, attributes, 0)?.apply {
                setVolume(.26f, .26f)
                if (wanted != R.raw.rail_end) setOnCompletionListener {
                    if (music === it && focused) {
                        it.seekTo(if (wanted == R.raw.rail_hurry) 2051L else 2376L, MediaPlayer.SEEK_CLOSEST)
                        it.start()
                    }
                }
                start()
            }
        }
        ambient = loop(river, ambient, state.active, .2f)
        stretching = loop(rope, stretching, state.stretching, .34f)
    }

    private fun loop(id: Int, stream: Int, enabled: Boolean, volume: Float): Int {
        if (!enabled) {
            if (stream != 0) pool.stop(stream)
            return 0
        }
        return if (stream == 0) pool.play(id, volume, volume, 2, -1, 1f) else stream
    }

    private fun silence() {
        music?.release()
        music = null
        track = 0
        if (stretching != 0) pool.stop(stretching)
        if (ambient != 0) pool.stop(ambient)
        stretching = 0
        ambient = 0
        pool.autoPause()
    }

    private fun stop() {
        game = null
        focused = false
        requested = false
        silence()
        manager.abandonAudioFocusRequest(request)
    }

    override fun close() {
        if (requested) stop()
        pool.release()
    }
}
