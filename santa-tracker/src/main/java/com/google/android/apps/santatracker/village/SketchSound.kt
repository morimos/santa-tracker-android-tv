/* Google Santa Tracker Speed Sketch, Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import com.google.android.apps.santatracker.R

/** Tensor speaks only through an installed offline voice. The bubble always works. */
internal class SketchSound(context: VillageScreen) : AutoCloseable {
    private val app = context.applicationContext
    private val locale = context.ui.locale
    private val manager = app.getSystemService(AudioManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val attr = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attr).setMaxStreams(5).build()
    private val cues = mapOf(
        SketchEffect.TAP to pool.load(app,R.raw.village_tap,1),
        SketchEffect.NEXT to pool.load(app,R.raw.gum_level,1),
        SketchEffect.CLEAR to pool.load(app,R.raw.code_trash,1),
        SketchEffect.SUCCESS to pool.load(app,R.raw.express_cheer,1)
    )
    private val pen = pool.load(app,R.raw.sketch_marker,1)
    private var stream = 0
    private var requested = false
    private var focused = false
    private var speech: TextToSpeech? = null
    private var voice: String? = null
    private var previous = ""
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attr).setOnAudioFocusChangeListener { change ->
            if (requested) {
                focused = change == AudioManager.AUDIOFOCUS_GAIN
                if (!focused) silence()
            }
        }.build()

    private fun initialize() {
        speech = TextToSpeech(app) { status ->
            main.post {
                val engine = speech ?: return@post
                if (status != TextToSpeech.SUCCESS) return@post
                val code = if (locale.language == "zh") locale.toLanguageTag() else locale.language
                val local = engine.voices.orEmpty().filter {
                    matchesLocalVoice(code,it.locale,it.isNetworkConnectionRequired,
                        TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED in it.features.orEmpty())
                }.maxByOrNull { it.quality + if (it.locale == locale) 1000 else 0 } ?: return@post
                engine.setAudioAttributes(attr)
                if (engine.setVoice(local) == TextToSpeech.SUCCESS) voice = local.name
            }
        }
    }

    fun play(cue: SketchEffect) {
        if (!focused) return
        val volume = if (cue == SketchEffect.NEXT) TvSoundLevels.LEVEL else .48f
        pool.play(cues.getValue(cue), volume, volume, 1, 0, 1f)
    }

    fun sync(game: SketchGame, visible: Boolean, sentence: String) {
        if (!visible || game.muted || game.phase == SketchPhase.PAUSE || game.phase == SketchPhase.EXIT) {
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
            if (speech == null) initialize()
        }
        if (!focused) return
        val writing = game.phase == SketchPhase.DRAW && game.drawing && game.moving
        if (writing && stream == 0) stream = pool.play(pen,.28f,.28f,1,-1,1f)
        if (!writing && stream != 0) { pool.stop(stream); stream = 0 }
        if (voice != null && previous != sentence) {
            previous = sentence
            val engine = speech ?: return
            if (sentence.isEmpty()) engine.stop()
            else if (engine.voice?.name == voice) engine.speak(sentence,TextToSpeech.QUEUE_FLUSH,null,"tensor")
        }
    }

    private fun silence() {
        if (stream != 0) pool.stop(stream)
        stream = 0
        pool.autoPause()
        if (voice != null) speech?.stop()
        previous = ""
    }

    override fun close() {
        requested = false
        focused = false
        silence()
        manager.abandonAudioFocusRequest(request)
        speech?.shutdown()
        speech = null
        main.removeCallbacksAndMessages(null)
        pool.release()
    }
}
