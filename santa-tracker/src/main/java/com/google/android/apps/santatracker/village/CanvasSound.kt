/* Santa's Canvas, Copyright 2017 Google Inc. All rights reserved.
 * Native TV adaptation, Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.media.*
import com.google.android.apps.santatracker.R

internal class CanvasSound(context: Context) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attrs).setMaxStreams(6).build()
    private val ids = listOf(
        R.raw.canvas_click, R.raw.canvas_color, R.raw.canvas_size, R.raw.canvas_rotate,
        R.raw.canvas_undo, R.raw.canvas_reset, R.raw.canvas_sticker, R.raw.canvas_stamp,
        R.raw.canvas_shape, R.raw.canvas_marker, R.raw.canvas_spray, R.raw.canvas_lights,
        R.raw.canvas_crayon, R.raw.canvas_neon, R.raw.canvas_bell, R.raw.canvas_string,
        R.raw.canvas_roller, R.raw.canvas_release, R.raw.canvas_rope, R.raw.canvas_tinsel,
        R.raw.canvas_brush, R.raw.canvas_snow, R.raw.canvas_livingroom, R.raw.canvas_gingerbread,
        R.raw.canvas_night, R.raw.canvas_winter, R.raw.canvas_air, R.raw.canvas_underwater,
        R.raw.canvas_beach, R.raw.canvas_iceberg, R.raw.canvas_dock, R.raw.canvas_airport
    ).associateWith { pool.load(app,it,1) }
    private var music: MediaPlayer? = null
    private var loop = 0
    private var enabled = false
    private var focused = false
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attrs).setOnAudioFocusChangeListener {
            if (enabled) play(it == AudioManager.AUDIOFOCUS_GAIN)
        }.build()
    fun enable(on: Boolean) {
        if (enabled == on) return
        enabled = on
        if (on) play(manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        else { play(false); manager.abandonAudioFocusRequest(request) }
    }
    private fun play(on: Boolean) {
        focused = on
        if (on) {
            if (music == null) music = MediaPlayer.create(app,R.raw.maker_music,attrs,0)?.apply {
                setVolume(.23f,.23f)
                isLooping = true
            }
            music?.start()
        } else {
            music?.pause()
            if (loop != 0) pool.stop(loop)
            loop = 0
            pool.autoPause()
        }
    }
    private fun effect(raw: Int, repeat: Boolean = false): Int {
        val volume = if (repeat) .27f else .51f
        return pool.play(ids.getValue(raw),volume,volume,1,if (repeat) -1 else 0,1f)
    }
    fun cue(action: CanvasEffect, board: CanvasBoard) {
        if (!focused) return
        val g = board.game
        if (loop != 0 && !g.active) {
            pool.stop(loop)
            loop = 0
            if (g.kind == CanvasGroup.ROLLERS) effect(R.raw.canvas_release)
        }
        when (action) {
            CanvasEffect.START -> {
                when (g.tool) {
                    "bell" -> effect(R.raw.canvas_bell)
                    "hanging-lights" -> effect(R.raw.canvas_lights)
                    "string-lights" -> effect(R.raw.canvas_string)
                }
                loop = effect(when (g.kind) {
                    CanvasGroup.SPRAYS -> R.raw.canvas_spray
                    CanvasGroup.ROLLERS -> R.raw.canvas_roller
                    else -> when (g.tool) {
                        "crayon", "eraser" -> R.raw.canvas_crayon
                        "neon" -> R.raw.canvas_neon
                        "tinsel" -> R.raw.canvas_tinsel
                        "paintbrush", "icing" -> R.raw.canvas_brush
                        "bell", "hanging-lights", "string-lights", "garland" -> R.raw.canvas_rope
                        else -> R.raw.canvas_marker
                    }
                },true)
            }
            CanvasEffect.STAMP -> effect(when (g.kind) {
                CanvasGroup.STAMPS -> R.raw.canvas_stamp
                CanvasGroup.SHAPES -> R.raw.canvas_shape
                else -> R.raw.canvas_sticker
            })
            CanvasEffect.SCENE -> effect(when (g.selected) {
                "scene-livingroom" -> R.raw.canvas_livingroom
                "scene-gingerbread" -> R.raw.canvas_gingerbread
                "scene-night" -> R.raw.canvas_night
                "scene-snow" -> R.raw.canvas_winter
                "scene-air" -> R.raw.canvas_air
                "scene-underwater" -> R.raw.canvas_underwater
                "scene-beach" -> R.raw.canvas_beach
                "scene-iceberg" -> R.raw.canvas_iceberg
                "scene-dock" -> R.raw.canvas_dock
                "scene-airport" -> R.raw.canvas_airport
                else -> R.raw.canvas_click
            })
            CanvasEffect.UNDO, CanvasEffect.REDO -> effect(R.raw.canvas_undo)
            CanvasEffect.CLEAR -> effect(R.raw.canvas_reset)
            CanvasEffect.COLOR -> effect(R.raw.canvas_color)
            CanvasEffect.SIZE -> effect(R.raw.canvas_size)
            CanvasEffect.TURN -> effect(R.raw.canvas_rotate)
            CanvasEffect.SNOW -> effect(if (board.snow) R.raw.canvas_snow else R.raw.canvas_click)
            else -> if (g.mode != CanvasMode.DRAW) effect(R.raw.canvas_click)
        }
    }
    override fun close() {
        enable(false)
        music?.release()
        pool.release()
    }
}
