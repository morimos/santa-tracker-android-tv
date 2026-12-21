/* Google Santa Tracker Elf Express, Copyright 2020 Google LLC.
 * Native Android TV adaptation under Apache-2.0.
 * See assets/legal for original sources, licenses and modifications. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.media.*
import com.google.android.apps.santatracker.R
import kotlin.random.Random

/** Scene-specific effects and matching shared tracks already packaged for Railroad. */
internal class ExpressSound(context: Context) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attributes).setMaxStreams(9).build()
    private fun sample(id: Int) = pool.load(app,id,1)
    private val samples = mapOf(
        ExpressCue.PICK to intArrayOf(sample(R.raw.express_pick1),sample(R.raw.express_pick2),
            sample(R.raw.express_pick3)),
        ExpressCue.MISS to intArrayOf(sample(R.raw.express_miss1),sample(R.raw.express_miss2)),
        ExpressCue.LEVEL to intArrayOf(sample(R.raw.gum_level)),
        ExpressCue.CHEER to intArrayOf(sample(R.raw.express_cheer))
    )
    private var music: MediaPlayer? = null
    private var track = 0
    private var requested = false
    private var focused = false
    private var closed = false
    private var playing = false
    private var last: ExpressGame? = null
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes).setOnAudioFocusChangeListener { change ->
            if (requested && !closed) {
                focused = change == AudioManager.AUDIOFOCUS_GAIN
                if (!focused) silence() else last?.let(::update)
            }
        }.build()

    fun play(cue: ExpressCue) {
        if (!focused || !playing || closed) return
        val ids = samples.getValue(cue)
        val volume = when (cue) {
            ExpressCue.LEVEL -> TvSoundLevels.LEVEL
            ExpressCue.PICK -> .30f
            else -> .48f
        }
        pool.play(ids[Random.nextInt(ids.size)],volume,volume,1,0,1f)
    }

    fun sync(game: ExpressGame,visible: Boolean) {
        if (closed) return
        last = game
        if (!visible || game.muted || game.mode == ExpressMode.PAUSE) {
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

    private fun update(game: ExpressGame) {
        val next = when {
            game.mode == ExpressMode.LOST || game.mode == ExpressMode.WON -> R.raw.rail_end
            game.mode == ExpressMode.SELECT -> R.raw.village_music
            game.index == 7 -> R.raw.rail_hurry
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
