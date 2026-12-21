/* Google Santa Tracker Penguin Dash, Copyright 2015 Google Inc. All rights reserved.
 * Native TV adaptation under Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import com.google.android.apps.santatracker.R

/** Original local recordings, including the shared music, level bell, pickup and cheer cues. */
internal class PenguinSound(context: Context) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attributes).setMaxStreams(7).build()
    private fun clips(vararg ids: Int) = ids.map { pool.load(app,it,1) }
    private val cheer = clips(R.raw.express_cheer)
    private val glide = pool.load(app,R.raw.penguin_glide,1)
    private val effects = mapOf(
        PenguinCue.FAST to clips(R.raw.penguin_fast1,R.raw.penguin_fast2,R.raw.penguin_fast3),
        PenguinCue.BUMP to clips(R.raw.penguin_hit1,R.raw.penguin_hit2,R.raw.penguin_hit3),
        PenguinCue.FREEZE to clips(R.raw.penguin_freeze),
        PenguinCue.FALL to clips(R.raw.penguin_fall),
        PenguinCue.GIFT to clips(R.raw.snow_pick1,R.raw.pb_goal,R.raw.snow_pick2),
        PenguinCue.NEXT to clips(R.raw.gum_level),
        PenguinCue.RESTART to clips(R.raw.penguin_restart),
        PenguinCue.WIN to cheer
    )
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

    fun play(cue: PenguinCue) {
        if (!focused) return
        val volume = if (cue == PenguinCue.NEXT) TvSoundLevels.LEVEL else .48f
        pool.play(effects.getValue(cue).random(), volume, volume, 1, 0, 1f)
        if (cue == PenguinCue.NEXT) play(PenguinCue.WIN)
    }

    fun sync(game: PenguinGame, active: Boolean) {
        if (!active || game.muted || game.phase == PenguinPhase.PAUSE || game.phase == PenguinPhase.READY) {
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
        val end = game.phase == PenguinPhase.RESULT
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
        if (game.phase == PenguinPhase.PLAY) {
            val gain = game.motion*.52f
            if (stream == 0) stream = pool.play(glide,gain,gain,2,-1,1f)
            else pool.setVolume(stream,gain,gain)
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
