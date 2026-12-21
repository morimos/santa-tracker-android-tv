/* Google Santa Tracker Racer, Copyright 2015 Google Inc. All rights reserved.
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

/** Local counterparts to the Racer Klang pickup, impact, sled speed and music events. */
internal class RacerSound(context: VillageScreen) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attr = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attr).setMaxStreams(8).build()
    private fun clips(vararg ids: Int) = ids.map { pool.load(app,it,1) }
    private val effects = mapOf(
        RacerCue.PICKUP to clips(R.raw.racer_pickup1,R.raw.racer_pickup2,R.raw.racer_pickup3),
        RacerCue.CRASH to clips(R.raw.racer_crash1,R.raw.racer_crash2,R.raw.racer_crash3),
        RacerCue.LEVEL to clips(R.raw.racer_voice1,R.raw.racer_voice2,R.raw.racer_voice3),
        RacerCue.BRAKE to clips(R.raw.racer_brake)
    )
    private val level = pool.load(app,R.raw.gum_level,1)
    private var ride: MediaPlayer? = null
    private var lastSpeed = -1f
    private var music: MediaPlayer? = null
    private var track = 0
    private var requested = false
    private var focused = false
    private var game: RacerGame? = null
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attr).setOnAudioFocusChangeListener { change ->
            if (requested) {
                focused = change == AudioManager.AUDIOFOCUS_GAIN
                if (focused) game?.let(::update) else silence()
            }
        }.build()

    fun play(cue: RacerCue) {
        if (!focused) return
        if (cue == RacerCue.LEVEL) pool.play(level, TvSoundLevels.LEVEL, TvSoundLevels.LEVEL, 1, 0, 1f)
        val volume = when (cue) {
            RacerCue.LEVEL -> .32f
            RacerCue.PICKUP -> .32f
            RacerCue.CRASH -> .45f
            RacerCue.BRAKE -> .5f
        }
        pool.play(effects.getValue(cue).random(),volume,volume,1,0,1f)
    }

    fun sync(next: RacerGame,visible: Boolean) {
        game = next
        if (!visible || next.muted || !(next.active || next.phase == RacerPhase.RESULT)) {
            if (requested) {
                requested = false
                focused = false
                silence()
                manager.abandonAudioFocusRequest(request)
            }
            return
        }
        if (!requested) {
            requested = true
            focused = manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        if (focused) update(next)
    }

    private fun update(g: RacerGame) {
        val next = when {
            g.phase == RacerPhase.RESULT -> R.raw.rail_end
            g.seconds <= 10 -> R.raw.rail_hurry
            else -> R.raw.rail_game
        }
        if (track != next) {
            music?.release()
            track = next
            music = MediaPlayer.create(app,next,attr,0)?.apply {
                setVolume(.26f,.26f)
                if (next != R.raw.rail_end) setOnCompletionListener {
                    if (music === it && focused) {
                        it.seekTo(if (next == R.raw.rail_hurry) 2051L else 2376L,MediaPlayer.SEEK_CLOSEST)
                        it.start()
                    }
                }
                start()
            }
        }
        if (!g.active) return stopRide()
        // The entire eight-second sleigh loop exceeds SoundPool's PCM limit.
        if (ride == null && lastSpeed < 0f) {
            ride = MediaPlayer.create(app,R.raw.racer_ride,attr,0)?.apply {
                setVolume(0f,0f)
                isLooping = true
                start()
            }
        }
        val speed = (g.targetSpeed/RacerGame.MAX_SPEED).toFloat()
        if (speed != lastSpeed) {
            lastSpeed = speed
            ride?.setVolume(speed*.55f,speed*.55f)
        }
    }

    private fun stopRide() {
        ride?.release()
        ride = null
        lastSpeed = -1f
    }

    private fun silence() {
        music?.release()
        music = null
        track = 0
        stopRide()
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
