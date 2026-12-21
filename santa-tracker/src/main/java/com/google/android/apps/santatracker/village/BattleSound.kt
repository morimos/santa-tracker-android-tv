/* Google Santa Tracker Wrap Battle, Copyright 2016 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC. Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import com.google.android.apps.santatracker.R
import kotlin.math.*

/** The Web sequencer plays three synchronized layers at each tempo. Main
 * tracks have a non-repeating intro. Mega and scratch loops start at zero. */
internal class BattleSound(context: VillageScreen) : AutoCloseable {
    private val app = context.applicationContext
    private val audio = app.getSystemService(AudioManager::class.java)
    private val attr = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attr).setMaxStreams(9).build()
    private fun load(vararg ids: Int) = ids.map { pool.load(app,it,1) }
    private val clips = mapOf(
        BattleCue.HIT to load(R.raw.battle_hit1,R.raw.battle_hit2,R.raw.battle_hit3,R.raw.battle_hit4,
            R.raw.battle_hit5,R.raw.battle_hit6,R.raw.battle_hit7,R.raw.battle_hit8,R.raw.battle_hit9,
            R.raw.battle_hit10,R.raw.battle_hit11,R.raw.battle_hit12,R.raw.battle_hit13,R.raw.battle_hit14,
            R.raw.battle_hit15,R.raw.battle_hit16,R.raw.battle_hit17,R.raw.battle_hit18),
        BattleCue.MISS to load(R.raw.battle_miss),
        BattleCue.WRAP to load(R.raw.battle_wrap1,R.raw.battle_wrap2,R.raw.battle_wrap3),
        BattleCue.FAIL to load(R.raw.battle_angry1,R.raw.battle_angry2,R.raw.battle_angry3),
        BattleCue.MEGA_IN to load(R.raw.battle_enter),
        BattleCue.MEGA_OUT to load(R.raw.battle_exit),
        BattleCue.END to load(R.raw.battle_spin)
    )
    private val mainIds = intArrayOf(R.raw.battle_main1,R.raw.battle_main2,R.raw.battle_main3,R.raw.battle_main4)
    private val megaIds = intArrayOf(R.raw.battle_mega1,R.raw.battle_mega2,R.raw.battle_mega3,R.raw.battle_mega4)
    private val holdIds = intArrayOf(R.raw.battle_hold1,R.raw.battle_hold2,R.raw.battle_hold3,R.raw.battle_hold4)
    // Klang's loop_start and loop_end in beats.
    private val intro = intArrayOf(20,20,36,32)
    private val end = intArrayOf(52,68,100,96)
    private var main: MediaPlayer? = null
    private var mega: MediaPlayer? = null
    private var scratch: MediaPlayer? = null
    private var transition: MediaPlayer? = null
    private var stage = -1
    private var megaVolume = 0f
    private var scratching = false
    private var requested = false
    private var focused = false
    private var nextSample = 0.0
    private var unwrapped = 0.0
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attr).setOnAudioFocusChangeListener { change ->
            if (requested) {
                focused = change == AudioManager.AUDIOFOCUS_GAIN
                if (!focused) silence()
            }
        }.build()

    fun play(cue: BattleCue) {
        if (!focused) return
        if (cue == BattleCue.TRANSITION) {
            transition?.release()
            transition = player(R.raw.battle_transition,.26f)?.apply { start() }
            return
        }
        val gain = TvSoundLevels.battleCue(cue)
        pool.play(clips.getValue(cue).random(),gain,gain,1,0,1f)
    }

    private fun player(id: Int,gain: Float) = MediaPlayer.create(app,id,attr,0)?.apply {
        setVolume(gain,gain)
        setOnErrorListener { _,_,_ -> true }
    }

    private fun open(g: BattleGame) {
        releaseTracks()
        stage = g.round
        val beat = g.song.beatMs
        val startMs = intro[stage]*beat
        val period = end[stage]*beat-startMs
        val offset = if (g.elapsed < end[stage]*beat) g.elapsed else
            startMs+(g.elapsed-startMs)%period
        unwrapped = g.elapsed-offset
        nextSample = g.elapsed+250
        main = player(mainIds[stage], TvSoundLevels.BATTLE_MAIN)?.apply {
            setOnCompletionListener {
                if (main === it && focused) {
                    unwrapped += period
                    it.seekTo(startMs.roundToLong(),MediaPlayer.SEEK_CLOSEST)
                    it.start()
                }
            }
        }
        mega = player(megaIds[stage],0f)
        scratch = player(holdIds[stage],0f)
        for (p in listOfNotNull(main,mega,scratch)) {
            p.isLooping = p !== main
            val seek = if (p === main) offset else g.elapsed%p.duration.coerceAtLeast(1)
            if (seek > 0) p.seekTo(seek.roundToLong(),MediaPlayer.SEEK_CLOSEST)
            p.start()
        }
    }

    // Sample the device playback clock, retaining sub-frame key precision and
    // monotonic motion across loop seeks. Muted sessions use uptime alone.
    fun clock(predicted: Double): Double {
        val p = main ?: return predicted
        if (!focused || predicted < nextSample) return predicted
        nextSample = predicted + 120
        val t = p.timestamp ?: return predicted
        if (t.mediaClockRate <= 0f) return predicted
        val ms = unwrapped + t.anchorMediaTimeUs/1000.0 +
            (System.nanoTime()-t.anchorSystemNanoTime)/1e6*t.mediaClockRate
        val delta = ms-predicted
        if (abs(delta) > 500) return predicted
        return predicted+delta.coerceIn(-12.0,12.0)
    }

    fun sync(g: BattleGame,visible: Boolean) {
        if (!visible || g.muted || (g.phase != BattlePhase.PLAY && g.phase != BattlePhase.RESULT)) {
            if (requested) abandon()
            return
        }
        if (!requested) {
            requested = true
            focused = audio.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        if (!focused) return
        if (g.phase == BattlePhase.RESULT) {
            if (stage != -1) releaseTracks()
            return
        }
        if (stage != g.round) open(g)
        val step = TvSoundLevels.BATTLE_FADE_STEP
        val gain = if (g.mega) min(TvSoundLevels.BATTLE_LAYER, megaVolume + step) else max(0f, megaVolume - step)
        if (gain != megaVolume) {
            megaVolume = gain
            mega?.setVolume(gain, gain)
        }
        if ((g.holding >= 0) != scratching) {
            scratching = !scratching
            val volume = if (scratching) TvSoundLevels.BATTLE_LAYER else 0f
            scratch?.setVolume(volume,volume)
        }
    }

    private fun releaseTracks() {
        main?.release()
        mega?.release()
        scratch?.release()
        transition?.release()
        main = null
        mega = null
        scratch = null
        transition = null
        stage = -1
        scratching = false
        megaVolume = 0f
    }

    private fun silence() {
        releaseTracks()
        pool.autoPause()
    }

    private fun abandon() {
        requested = false
        focused = false
        silence()
        audio.abandonAudioFocusRequest(request)
    }

    override fun close() {
        abandon()
        pool.release()
    }
}
