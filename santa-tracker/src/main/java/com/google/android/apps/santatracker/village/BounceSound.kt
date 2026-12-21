/* Google Santa Tracker Present Bounce, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC. Native Android TV adaptation under Apache-2.0.
 * See assets/legal for original sources, licenses and modifications. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.media.*
import com.google.android.apps.santatracker.R
import kotlin.random.Random

/** Scene-specific effects and matching shared tracks already packaged for Railroad. */
internal class BounceSound(context: Context) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attributes).setMaxStreams(9).build()
    private fun sample(id: Int) = pool.load(app,id,1)
    private val motor = sample(R.raw.pb_belt)
    private val samples = mapOf(
        BounceCue.WALL to intArrayOf(sample(R.raw.pb_wall1),sample(R.raw.pb_wall2),
            sample(R.raw.pb_wall3),sample(R.raw.pb_wall4)),
        BounceCue.SPRING to intArrayOf(sample(R.raw.pb_spring1),sample(R.raw.pb_spring2)),
        BounceCue.GRAB to intArrayOf(sample(R.raw.code_pickup)),
        BounceCue.PLACE to intArrayOf(sample(R.raw.code_place)),
        BounceCue.LEVEL to intArrayOf(sample(R.raw.gum_level)),
        BounceCue.ERROR to intArrayOf(sample(R.raw.pb_error)),
        BounceCue.REVERSE to intArrayOf(sample(R.raw.pb_reverse)),
        BounceCue.DROP to intArrayOf(sample(R.raw.pb_button)),
        BounceCue.BOUNCE to intArrayOf(sample(R.raw.pb_bounce)),
        BounceCue.FALL to intArrayOf(sample(R.raw.pb_fall)),
        BounceCue.GOAL to intArrayOf(sample(R.raw.pb_goal))
    )
    private var music: MediaPlayer? = null
    private var track = 0
    private var rolling = 0
    private var requested = false
    private var focused = false
    private var closed = false
    private var playing = false
    private var last: BounceGame? = null
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes).setOnAudioFocusChangeListener { change ->
            if (requested && !closed) {
                focused = change == AudioManager.AUDIOFOCUS_GAIN
                if (!focused) silence() else last?.let(::update)
            }
        }.build()

    fun play(cue: BounceCue) {
        if (!focused || !playing || closed) return
        val ids = samples.getValue(cue)
        if (cue == BounceCue.GOAL) pool.play(samples.getValue(BounceCue.WALL)[0],.4f,.4f,1,0,1f)
        val volume = when (cue) {
            BounceCue.BOUNCE, BounceCue.WALL -> .25f
            BounceCue.LEVEL -> TvSoundLevels.LEVEL
            else -> .48f
        }
        pool.play(ids[Random.nextInt(ids.size)],volume,volume,1,0,1f)
    }

    fun sync(game: BounceGame,visible: Boolean) {
        if (closed) return
        last = game
        if (!visible || game.muted || game.mode == BounceMode.PAUSE) {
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
        if (focused) update(game)
    }

    private fun update(game: BounceGame) {
        val next = when {
            game.mode == BounceMode.FINISHED -> R.raw.rail_end
            else -> R.raw.rail_game
        }
        if (track != next) {
            music?.release()
            track = next
            music = MediaPlayer.create(app,track,attributes,0)?.apply {
                isLooping = next != R.raw.rail_end
                setVolume(.26f,.26f)
            }
            playing = false
        }
        if (!playing) { music?.start(); playing = true }
        val needsMotor = game.mode == BounceMode.SELECT && game.belts < game.level.belts
        if (needsMotor && rolling == 0) rolling = pool.play(motor,.15f,.15f,2,-1,1f)
        if (!needsMotor) stopLoops()
    }
    private fun stopLoops() {
        if (rolling != 0) pool.stop(rolling)
        rolling = 0
    }
    private fun silence() {
        if (playing) music?.pause()
        playing = false
        stopLoops()
        pool.autoPause()
    }
    override fun close() {
        closed = true
        if (requested) manager.abandonAudioFocusRequest(request)
        music?.release()
        pool.release()
    }
}
