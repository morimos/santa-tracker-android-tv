/* SPDX-License-Identifier: Apache-2.0
 * Adapted from Google Santa Tracker Android, Copyright 2019 Google LLC.
 * TrackerSoundPlayer and TrackerMapFragment cues gated by visibility, mute and audio focus.
 * The bells follow the current flight. Route transitions and manual orbits share one laugh.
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

private fun JourneyFrame.isRunning(elapsedMs: Long) =
    !finished && stopIndex > 0 && elapsedMs in 0L until JourneySchedule.DURATION_MS

/** Only the looping bells should resume when the window or the audio focus returns. */
internal class JourneySoundEvents(private val route: SantaRoute) {
    var cue = TrackerCue.QUIET
        private set
    private var latestBoundary = -1L
    private var lastAudible = -1L

    fun interrupt() {
        cue = TrackerCue.QUIET
        lastAudible = -1L
    }

    /** A manual request is a single tick. Consume route events even when a laugh is still playing. */
    fun update(visible: Boolean, muted: Boolean, focused: Boolean, frame: JourneyFrame?, elapsedMs: Long,
               manualGreeting: Boolean = false, greetingPlaying: Boolean = false): Boolean {
        if (frame == null || !frame.isRunning(elapsedMs)) {
            interrupt()
            return false
        }
        val previous = lastAudible
        cue = TrackerCue.forState(visible && !muted, focused, frame.visiting)
        lastAudible = if (cue == TrackerCue.QUIET) -1L else elapsedMs

        val start = if (frame.visiting) route.stops[frame.stopIndex].arrival
            else route.stops[frame.stopIndex - 1].departure
        // The tracker can be launched at takeoff before its window first receives focus.
        val takeoff = start == 0L && elapsedMs <= 3_000L
        if (takeoff && !visible && !muted) return false
        val fresh = start > latestBoundary
        if (fresh) latestBoundary = start
        // A normal frame takes 33 ms. Allow a brief stall, but don't announce a clock jump.
        val crossed = previous >= 0L && previous < start && elapsedMs - previous in 1L..1_500L
        return cue != TrackerCue.QUIET && !greetingPlaying &&
            (manualGreeting || (fresh && (takeoff || crossed)))
    }
}

/** Call sync on the UI thread, including when a dialog hides the map or the window loses focus. */
class TrackerSound(context: Context, route: SantaRoute) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private var audible = false
    private var focused = false
    private var closed = false
    private val events = JourneySoundEvents(route)
    private var bells: MediaPlayer? = null
    private var greeting: MediaPlayer? = null
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes)
        .setWillPauseWhenDucked(true)
        .setOnAudioFocusChangeListener { change ->
            if (!closed && audible) {
                focused = change == AudioManager.AUDIOFOCUS_GAIN
                if (!focused) {
                    events.interrupt()
                    releasePlayers()
                }
            }
        }.build()

    /** Pass manualGreeting once, on the first visible frame after choosing the orbit. */
    fun sync(visible: Boolean, muted: Boolean, frame: JourneyFrame?, elapsedMs: Long,
             manualGreeting: Boolean = false) {
        if (closed) return
        val active = visible && !muted && frame != null && frame.isRunning(elapsedMs)
        if (audible != active) {
            audible = active
            if (audible) {
                focused = manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            } else {
                focused = false
                manager.abandonAudioFocusRequest(request)
            }
        }
        val previous = events.cue
        val greet = events.update(visible, muted, focused, frame, elapsedMs, manualGreeting,
            greetingPlaying = greeting != null)
        if (previous != events.cue) {
            // A stop can start or end during the orbit. Let the greeting finish in either case.
            when (events.cue) {
                TrackerCue.QUIET -> releasePlayers()
                TrackerCue.FLIGHT -> bells = play(R.raw.tracker_sleighbells, true)
                TrackerCue.ARRIVAL -> releaseBells()
            }
        }
        if (greet) {
            greeting = play(R.raw.tracker_ho_ho_ho, false)
            greeting?.setOnCompletionListener { player ->
                if (greeting === player) {
                    greeting = null
                    player.release()
                }
            }
        }
    }

    private fun play(resource: Int, loop: Boolean): MediaPlayer? =
        MediaPlayer.create(app, resource, attributes, 0)?.apply {
            isLooping = loop
            setVolume(.25f, .25f)
            start()
        }

    private fun releaseBells() {
        bells?.release()
        bells = null
    }

    private fun releasePlayers() {
        releaseBells()
        greeting?.release()
        greeting = null
    }

    override fun close() {
        sync(visible = false, muted = true, frame = null, elapsedMs = 0L)
        closed = true
    }
}
