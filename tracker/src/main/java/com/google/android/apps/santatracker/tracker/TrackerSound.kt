/* SPDX-License-Identifier: Apache-2.0
 * Adapted from Google Santa Tracker Android, Copyright 2019 Google LLC.
 * TrackerSoundPlayer and TrackerMapFragment cues gated by visibility, mute and audio focus.
 * Audio CC BY 4.0. See assets/legal/tracker-art.json for original files. */
package com.google.android.apps.santatracker.tracker

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer

internal enum class TrackerCue {
    QUIET, FLIGHT, ARRIVAL;

    companion object {
        fun forState(audible: Boolean, focused: Boolean, visiting: Boolean): TrackerCue = when {
            !audible || !focused -> QUIET
            visiting -> ARRIVAL
            else -> FLIGHT
        }
    }
}

/** Call sync on the UI thread, including when a dialog hides the map or the window loses focus. */
class TrackerSound(context: Context) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private var audible = false
    private var focused = false
    private var visiting = false
    private var closed = false
    private var cue = TrackerCue.QUIET
    private var player: MediaPlayer? = null
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes)
        .setWillPauseWhenDucked(true)
        .setOnAudioFocusChangeListener { change ->
            if (!closed && audible) {
                focused = change == AudioManager.AUDIOFOCUS_GAIN
                update()
            }
        }.build()

    fun sync(visible: Boolean, muted: Boolean, visiting: Boolean) {
        if (closed) return
        this.visiting = visiting
        if (audible != (visible && !muted)) {
            audible = visible && !muted
            if (audible) {
                focused = manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            } else {
                focused = false
                manager.abandonAudioFocusRequest(request)
            }
        }
        update()
    }

    private fun update() {
        val next = TrackerCue.forState(audible, focused, visiting)
        if (next == cue) return
        cue = next
        player?.release()
        player = null
        val resource = when (cue) {
            TrackerCue.QUIET -> return
            TrackerCue.FLIGHT -> R.raw.tracker_sleighbells
            TrackerCue.ARRIVAL -> R.raw.tracker_ho_ho_ho
        }
        player = MediaPlayer.create(app, resource, attributes, 0)?.apply {
            isLooping = cue == TrackerCue.FLIGHT
            setVolume(.25f, .25f)
            start()
        }
    }

    override fun close() {
        sync(visible = false, muted = true, visiting = false)
        closed = true
    }
}
