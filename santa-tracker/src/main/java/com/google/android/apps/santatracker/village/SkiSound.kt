/* Google Santa Tracker Elf Ski, Copyright 2017 Google Inc. All rights reserved.
 * Native TV adaptation under Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import com.google.android.apps.santatracker.R

/** Original skiing loop plus shared in-game music, generic pickups and Jetpack crash sounds. */
internal class SkiSound(context: Context) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attributes).setMaxStreams(5).build()
    private fun clips(vararg ids: Int) = ids.map { pool.load(app,it,1) }
    private val glide = pool.load(app,R.raw.ski_loop,1)
    private val pickup = clips(R.raw.snow_pick1,R.raw.pb_goal,R.raw.snow_pick2)
    private val crash = clips(R.raw.jetpack_hit1,R.raw.jetpack_hit2,R.raw.jetpack_hit3)
    private var stream = 0
    private var music: MediaPlayer? = null
    private var track = 0
    private var requested = false
    private var focused = false
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes).setOnAudioFocusChangeListener { change ->
            if (requested) {
                focused = change == AudioManager.AUDIOFOCUS_GAIN
                if (!focused) silence()
            }
        }.build()

    fun play(cue: SkiCue) {
        if (!focused) return
        val sounds = if (cue == SkiCue.PICKUP) pickup else crash
        pool.play(sounds.random(),.5f,.5f,1,0,1f)
    }

    fun sync(game: SkiGame,active: Boolean) {
        if (!active || game.muted || game.phase == SkiPhase.PAUSE || game.phase == SkiPhase.READY) {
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
        if (!focused) return
        val end = game.phase == SkiPhase.RESULT
        val next = if (end) R.raw.rail_end else R.raw.rail_game
        if (next != track) {
            music?.release()
            track = next
            music = MediaPlayer.create(app,next,attributes,0)?.apply {
                isLooping = !end
                setVolume(.26f,.26f)
                start()
            }
        }
        if (game.phase == SkiPhase.RUN && game.speed > 0) {
            if (stream == 0) stream = pool.play(glide,.38f,.38f,2,-1,1f)
        } else stopGlide()
    }

    private fun stopGlide() {
        if (stream != 0) pool.stop(stream)
        stream = 0
    }
    private fun silence() {
        music?.release()
        music = null
        track = 0
        stopGlide()
        pool.autoPause()
    }
    override fun close() {
        if (requested) manager.abandonAudioFocusRequest(request)
        requested = false
        focused = false
        silence()
        pool.release()
    }
}
