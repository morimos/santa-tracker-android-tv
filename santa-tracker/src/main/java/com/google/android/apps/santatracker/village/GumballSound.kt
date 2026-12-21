/* Google Santa Tracker Gumball, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2019, 2020 Google LLC. Native Android TV adaptation under Apache-2.0.
 * See assets/legal for original sources, licenses and modifications. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.media.*
import com.google.android.apps.santatracker.R
import kotlin.random.Random

/** Scene-specific effects and matching shared tracks already packaged for Railroad. */
internal class GumballSound(context: Context) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attributes).setMaxStreams(9).build()
    private fun sample(id: Int) = pool.load(app,id,1)
    private val roll = sample(R.raw.gum_roll)
    private val factory = sample(R.raw.gum_factory)
    private val samples = mapOf(
        GumCue.TURN to intArrayOf(sample(R.raw.gum_turn1),sample(R.raw.gum_turn2),sample(R.raw.gum_turn3)),
        GumCue.BOUNCE to intArrayOf(sample(R.raw.gum_bounce1),sample(R.raw.gum_bounce2),sample(R.raw.gum_bounce3)),
        GumCue.FALL to intArrayOf(sample(R.raw.gum_fall)),
        GumCue.DROP to intArrayOf(sample(R.raw.gum_drop)),
        GumCue.GOAL to intArrayOf(sample(R.raw.gum_goal)),
        GumCue.CLOSE to intArrayOf(sample(R.raw.gum_close)),
        GumCue.LEVEL to intArrayOf(sample(R.raw.gum_level)),
        GumCue.OPEN to intArrayOf(sample(R.raw.gum_open))
    )
    private var music: MediaPlayer? = null
    private var track = 0
    private var rolling = 0
    private var ambience = 0
    private var requested = false
    private var focused = false
    private var closed = false
    private var playing = false
    private var last: GumballGame? = null
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes).setOnAudioFocusChangeListener { change ->
            if (requested && !closed) {
                focused = change == AudioManager.AUDIOFOCUS_GAIN
                if (!focused) silence() else last?.let(::update)
            }
        }.build()

    fun play(cue: GumCue) {
        if (!focused || !playing || closed) return
        val ids = samples.getValue(cue)
        val volume = when (cue) {
            GumCue.BOUNCE, GumCue.TURN -> .25f
            GumCue.LEVEL -> TvSoundLevels.LEVEL
            else -> .48f
        }
        pool.play(ids[Random.nextInt(ids.size)],volume,volume,1,0,1f)
    }

    fun sync(game: GumballGame,visible: Boolean) {
        if (closed) return
        last = game
        if (!visible || game.muted || game.mode == GumMode.PAUSED) {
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

    private fun update(game: GumballGame) {
        val next = when {
            game.mode == GumMode.OVER -> R.raw.rail_end
            game.seconds <= 10 -> R.raw.rail_hurry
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
        if (game.mode == GumMode.OVER) { stopLoops(); return }
        if (ambience == 0) ambience = pool.play(factory,.13f,.13f,2,-1,1f)
        if (rolling == 0) rolling = pool.play(roll,0f,0f,2,-1,1f)
        val v = game.world.rolling * .28f
        if (rolling != 0) pool.setVolume(rolling,v,v)
    }
    private fun stopLoops() {
        if (rolling != 0) pool.stop(rolling)
        if (ambience != 0) pool.stop(ambience)
        rolling = 0
        ambience = 0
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
