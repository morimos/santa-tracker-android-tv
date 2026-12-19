/* Google Santa Tracker Snowball Storm, Copyright 2020 Google LLC.
 * Native Android TV adaptation under Apache-2.0.
 * See assets/legal for original sources, licenses and modifications. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.media.*
import com.google.android.apps.santatracker.R
import kotlin.random.Random

/** Scene-specific effects and matching shared tracks already packaged for Railroad. */
internal class SnowSound(context: Context) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attributes).setMaxStreams(9).build()
    private fun sample(id: Int) = pool.load(app,id,1)
    private val samples = mapOf(
        SnowCue.PICK to intArrayOf(sample(R.raw.snow_pick1),sample(R.raw.pb_goal),sample(R.raw.snow_pick2)),
        SnowCue.HIT to intArrayOf(sample(R.raw.snow_hit1),sample(R.raw.snow_hit2),sample(R.raw.snow_hit3)),
        SnowCue.FROZEN to intArrayOf(sample(R.raw.snow_frozen1),sample(R.raw.snow_frozen2),sample(R.raw.snow_frozen3)),
        SnowCue.TOSS to intArrayOf(sample(R.raw.snow_toss1),sample(R.raw.snow_toss2))
    )
    private var music: MediaPlayer? = null
    private var track = 0
    private var requested = false
    private var focused = false
    private var closed = false
    private var playing = false
    private var last: SnowGame? = null
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes).setOnAudioFocusChangeListener { change ->
            if (requested && !closed) {
                focused = change == AudioManager.AUDIOFOCUS_GAIN
                if (!focused) silence() else last?.let(::update)
            }
        }.build()

    fun play(cue: SnowCue) {
        if (!focused || !playing || closed) return
        val ids = samples.getValue(cue)
        val volume = .48f
        pool.play(ids[Random.nextInt(ids.size)],volume,volume,1,0,1f)
    }

    fun sync(game: SnowGame,visible: Boolean) {
        if (closed) return
        last = game
        if (!visible || game.muted || game.mode == SnowMode.PAUSE) {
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

    private fun update(game: SnowGame) {
        val next = when {
            game.mode == SnowMode.LOST || game.mode == SnowMode.WON -> R.raw.rail_end
            game.mode == SnowMode.SELECT -> R.raw.village_music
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
    }
    private fun silence() {
        if (playing) music?.pause()
        playing = false
        pool.autoPause()
    }
    override fun close() {
        closed = true
        if (requested) manager.abandonAudioFocusRequest(request)
        music?.release()
        pool.release()
    }
}
