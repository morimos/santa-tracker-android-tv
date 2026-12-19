/* Google Santa Tracker Build & Bolt, Copyright 2020 Google LLC.
 * Native TV adaptation under Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import com.google.android.apps.santatracker.R

/** Local Build & Bolt recordings. Loops stop on pause, focus loss and activity exit. */
internal class BoltSound(context: Context) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attr = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attr).setMaxStreams(8).build()
    private fun clips(vararg ids: Int) = ids.map { pool.load(app,it,1) }
    private val effects = mapOf(
        BoltCue.COUNT to clips(R.raw.bolt_count), BoltCue.GO to clips(R.raw.bolt_go),
        BoltCue.LEVEL to clips(R.raw.bolt_level), BoltCue.START to clips(R.raw.bolt_start),
        BoltCue.WIN to clips(R.raw.bolt_win), BoltCue.THUD to clips(R.raw.bolt_thud),
        BoltCue.PICK to clips(R.raw.bolt_pick), BoltCue.COMPLETE to clips(R.raw.bolt_complete),
        BoltCue.SPAWN to clips(R.raw.bolt_spawn), BoltCue.GIFT to clips(R.raw.bolt_gift),
        BoltCue.PENGUIN to clips(R.raw.bolt_penguin1,R.raw.bolt_penguin2,R.raw.bolt_penguin3,R.raw.bolt_penguin4),
        BoltCue.FALL to clips(R.raw.bolt_fall1,R.raw.bolt_fall2,R.raw.bolt_fall3,R.raw.bolt_fall4),
        BoltCue.BUMP to clips(R.raw.bolt_bump1,R.raw.bolt_bump2,R.raw.bolt_bump3,
            R.raw.bolt_bump4,R.raw.bolt_bump5)
    )
    private val make = pool.load(app,R.raw.bolt_make,1)
    private val run = pool.load(app,R.raw.bolt_run,1)
    private val ice = pool.load(app,R.raw.bolt_ice,1)
    private var stream = 0
    private var steps = 0
    private var player: MediaPlayer? = null
    private var track = 0
    private var requested = false
    private var focused = false
    private var game: BoltGame? = null
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attr).setOnAudioFocusChangeListener { change ->
            if (requested) {
                focused = change == AudioManager.AUDIOFOCUS_GAIN
                if (focused) game?.let(::update) else silence()
            }
        }.build()

    fun play(cue: BoltCue) {
        if (!focused) return
        pool.play(effects.getValue(cue).random(),.52f,.52f,1,0,1f)
        if (cue == BoltCue.GIFT) pool.play(make,.38f,.38f,1,0,1f)
    }

    fun sync(next: BoltGame, visible: Boolean) {
        game = next
        if (!visible || next.muted || next.phase == BoltPhase.PAUSE || next.phase == BoltPhase.EXIT) {
            if (requested) {
                silence()
                requested = false
                focused = false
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

    private fun update(g: BoltGame) {
        val playing = g.phase == BoltPhase.PLAY
        val next = when {
            playing && g.seconds <= g.level.hurry -> R.raw.bolt_hurry
            playing -> R.raw.bolt_music
            g.phase == BoltPhase.READY || g.phase == BoltPhase.RESULT -> 0
            else -> R.raw.bolt_tutorial
        }
        if (track != next) {
            player?.release()
            track = next
            player = if (next == 0) null else MediaPlayer.create(app,next,attr,0)?.apply {
                isLooping = true
                setVolume(.26f,.26f)
                start()
            }
        }
        val movement = when {
            !playing -> 0
            g.elves.any { it.walking && it.ice && it.falling == 0 } -> ice
            g.elves.any { it.walking && it.falling == 0 } -> run
            else -> 0
        }
        if (movement != steps) {
            if (stream != 0) pool.stop(stream)
            steps = movement
            stream = if (movement == 0) 0 else pool.play(movement,.18f,.18f,0,-1,1f)
        }
    }

    private fun silence() {
        player?.release()
        player = null
        track = 0
        steps = 0
        stream = 0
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
