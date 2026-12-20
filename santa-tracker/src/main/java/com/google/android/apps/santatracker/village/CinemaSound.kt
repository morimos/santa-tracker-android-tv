// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import com.google.android.apps.santatracker.R

/** Sound is local to this showing. Never touch the village preference or system volume. */
internal class CinemaSound(context: Context, program: CinemaProgram) {
    private val app = context.applicationContext
    private val audio = app.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val music = when (program) {
        CinemaProgram.PREMIERE -> R.raw.ollie_music
        CinemaProgram.HEARTH -> R.raw.snowbox_music
        CinemaProgram.ELVES -> R.raw.village_music
    }
    private val fireplace = program == CinemaProgram.HEARTH
    private val players = mutableListOf<MediaPlayer>()
    private var requested = false
    private var focused = false
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener { change ->
            if (requested) {
                focused = change == AudioManager.AUDIOFOCUS_GAIN
                update()
            }
        }.build()

    fun play(enabled: Boolean) {
        if (enabled == requested) return
        requested = enabled
        if (enabled) {
            focused = audio.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            focused = false
            audio.abandonAudioFocusRequest(request)
        }
        update()
    }

    private fun update() {
        if (focused && requested) {
            if (players.isEmpty()) {
                loop(music, if (fireplace) .14f else .24f)
                if (fireplace) loop(R.raw.cinema_fireplace, .31f)
            }
            players.forEach { it.start() }
        } else players.forEach { if (it.isPlaying) it.pause() }
    }

    private fun loop(id: Int, volume: Float) {
        val player = MediaPlayer.create(app, id, attributes, 0) ?: return
        player.isLooping = true
        player.setVolume(volume, volume)
        player.setOnErrorListener { failed, _, _ ->
            if (players.remove(failed)) failed.release()
            true
        }
        players += player
    }

    fun release() {
        play(false)
        players.forEach { it.release() }
        players.clear()
    }
}
