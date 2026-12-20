/* SPDX-License-Identifier: Apache-2.0
 * Native version of the Google Santa Tracker postcard scene cues.
 * Copyright 2015 Google Inc. All rights reserved. See assets/legal/postcard-sources.json. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import com.google.android.apps.santatracker.R

internal class PostcardStudioSound(context: Context) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attributes).setMaxStreams(5).build()
    private fun clips(vararg ids: Int) = ids.map { pool.load(app, it, 1) }
    private val backgrounds = clips(R.raw.postcard_bg0, R.raw.postcard_bg1, R.raw.postcard_bg2)
    private val characters = clips(R.raw.postcard_fg0, R.raw.postcard_fg1, R.raw.postcard_fg2)
    private val voices = clips(R.raw.postcard_voice0, R.raw.postcard_voice1, R.raw.postcard_voice2,
        R.raw.postcard_voice3, R.raw.postcard_voice4, R.raw.postcard_voice5, R.raw.postcard_voice6,
        R.raw.postcard_voice7)
    private var music: MediaPlayer? = null
    private var factory: MediaPlayer? = null
    private val main = Handler(Looper.getMainLooper())
    private var active = false
    private var focused = false
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes).setOnAudioFocusChangeListener {
            if (active) focus(it == AudioManager.AUDIOFOCUS_GAIN)
        }.build()

    fun enable(on: Boolean) {
        if (active == on) return
        active = on
        if (on) focus(manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        else {
            focus(false)
            manager.abandonAudioFocusRequest(request)
        }
    }

    private fun focus(play: Boolean) {
        focused = play
        if (!play) {
            cancelVoice()
            music?.pause()
            factory?.pause()
            pool.autoPause()
            return
        }
        if (music == null) music = MediaPlayer.create(app, R.raw.maker_music, attributes, 0)?.apply {
            setVolume(.23f, .23f)
            setOnCompletionListener {
                if (focused && music === it) {
                    it.seekTo(2376L, MediaPlayer.SEEK_CLOSEST)
                    it.start()
                }
            }
        }
        if (factory == null) factory = MediaPlayer.create(app, R.raw.postcard_factory, attributes, 0)?.apply {
            setVolume(.17f, .17f)
            isLooping = true
        }
        music?.start()
        factory?.start()
    }

    /** The voice follows the vertical belt by half a second. Drop stale requests on fast changes. */
    fun move(key: StudioKey, character: Int) {
        if (!focused) return
        val group = if (key.dx != 0) backgrounds else characters
        pool.play(group.random(), .48f, .48f, 1, 0, 1f)
        if (key.dy != 0) {
            cancelVoice()
            main.postDelayed({
                if (focused) pool.play(voices[character], .58f, .58f, 1, 0, 1f)
            }, PostcardStudio.SLIDE_MS)
        }
    }

    fun cancelVoice() = main.removeCallbacksAndMessages(null)

    override fun close() {
        enable(false)
        music?.release()
        factory?.release()
        pool.release()
    }
}
