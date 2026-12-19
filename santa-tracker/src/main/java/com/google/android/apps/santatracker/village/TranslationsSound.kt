/* SPDX-License-Identifier: Apache-2.0
 * Original scene music and Elvish recordings credited in assets/legal. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.google.android.apps.santatracker.R

internal enum class Reading { IDLE, PREPARING, SPEAKING, UNAVAILABLE }

/** A cold TV voice can take several seconds to load. Give playback its own time budget. */
internal class ReadingTimer(
    private val post: (Runnable, Long) -> Unit,
    private val remove: (Runnable) -> Unit,
    private val expired: () -> Unit
) {
    private var alarm: Runnable? = null

    fun preparing() = arm(30_000L)
    fun speaking() = arm(20_000L)

    fun cancel() {
        alarm?.let(remove)
        alarm = null
    }

    private fun arm(delay: Long) {
        cancel()
        val next = object : Runnable {
            override fun run() {
                if (alarm !== this) return
                alarm = null
                expired()
            }
        }
        alarm = next
        post(next, delay)
    }
}

/** Music follows the village setting. Only an explicit Listen action starts a reading. */
internal class TranslationsSound(
    context: Context, private val muted: Boolean, private val status: (Reading) -> Unit
) : AutoCloseable {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val manager = app.getSystemService(AudioManager::class.java)
    private val speech = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    private val background = AudioAttributes.Builder(speech)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val clips = intArrayOf(R.raw.translation_elf_0, R.raw.translation_elf_1,
        R.raw.translation_elf_2, R.raw.translation_elf_3)
    private var music: MediaPlayer? = null
    private var elf: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var ready = false
    private var active = false
    private var focused = false
    private var closed = false
    private var sequence = 0L
    private var pending: Utterance? = null
    private data class Utterance(val id: String, val code: String, val text: String)
    private val timer = ReadingTimer({ task, delay -> main.postDelayed(task, delay) }, main::removeCallbacks) {
        // A stalled service says nothing about which voices are installed. Allow a fresh retry.
        val resetEngine = pending?.code != PhraseTable.ELVISH
        finish(Reading.IDLE)
        if (resetEngine) {
            ready = false
            tts?.shutdown()
            tts = null
        }
    }

    private val request = AudioFocusRequest.Builder(
        if (muted) AudioManager.AUDIOFOCUS_GAIN_TRANSIENT else AudioManager.AUDIOFOCUS_GAIN
    ).setAudioAttributes(if (muted) speech else background).setOnAudioFocusChangeListener { change ->
        if (active && !closed) {
            focused = change == AudioManager.AUDIOFOCUS_GAIN
            if (focused && !muted) startMusic()
            if (!focused) {
                music?.pause()
                cancel()
            }
        }
    }.build()

    private fun acquire(): Boolean {
        if (!focused) focused = manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return focused
    }

    private fun startMusic() {
        if (music == null) music = MediaPlayer.create(app, R.raw.maker_music, background, 0)?.apply {
            setVolume(.22f, .22f)
            setOnCompletionListener {
                it.seekTo(2376L, MediaPlayer.SEEK_CLOSEST)
                if (active && focused) it.start()
            }
        }
        music?.start()
    }

    fun enable(on: Boolean) {
        if (active == on || closed) return
        active = on
        if (on) {
            if (!muted && acquire()) startMusic()
        } else {
            cancel()
            music?.pause()
            manager.abandonAudioFocusRequest(request)
            focused = false
        }
    }

    fun listen(phrase: Int, code: String, text: String) {
        if (!active || closed) return
        cancel()
        val item = Utterance((++sequence).toString(), code, text)
        pending = item
        status(Reading.PREPARING)
        timer.preparing()
        if (!acquire()) return finish(Reading.UNAVAILABLE)
        music?.setVolume(.05f, .05f)
        if (code == PhraseTable.ELVISH) {
            val player = MediaPlayer.create(app, clips[phrase], speech, 0)
                ?: return finish(Reading.UNAVAILABLE)
            elf = player
            player.setOnCompletionListener { if (elf === it) finish(Reading.IDLE) }
            player.setOnErrorListener { failed, _, _ ->
                if (elf === failed) finish(Reading.UNAVAILABLE)
                true
            }
            player.start()
            started()
        } else if (ready) speak(item)
        else if (tts == null) {
            // Some TVs have no engine, or the engine has no voice data installed.
            lateinit var engine: TextToSpeech
            engine = TextToSpeech(app) { result ->
                // Initialization can return after a timeout and a retry with a different engine.
                main.post { if (tts === engine) initialized(result) }
            }
            tts = engine
        }
    }

    private fun started() {
        timer.speaking()
        status(Reading.SPEAKING)
    }

    private fun initialized(result: Int) {
        if (closed) return
        val engine = tts ?: return
        if (result != TextToSpeech.SUCCESS) {
            engine.shutdown()
            tts = null
            if (pending?.code != PhraseTable.ELVISH && pending != null) finish(Reading.UNAVAILABLE)
            return
        }
        ready = true
        engine.setAudioAttributes(speech)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String) = report(id, Reading.SPEAKING)
            override fun onDone(id: String) = report(id, Reading.IDLE)
            @Deprecated("Required for older TTS engines")
            override fun onError(id: String) = report(id, Reading.UNAVAILABLE)
            override fun onError(id: String, errorCode: Int) = report(id, Reading.UNAVAILABLE)
        })
        pending?.takeUnless { it.code == PhraseTable.ELVISH }?.let { speak(it) }
    }

    private fun report(id: String, state: Reading) {
        main.post {
            if (pending?.id != id || closed) return@post
            if (state == Reading.SPEAKING) started() else finish(state)
        }
    }

    private fun speak(item: Utterance, attempt: Int = 0) {
        val engine = tts ?: return finish(Reading.UNAVAILABLE)
        val voice = engine.voices.orEmpty().filter {
            matchesLocalVoice(item.code, it.locale, it.isNetworkConnectionRequired,
                TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED in it.features.orEmpty())
        }.maxByOrNull { it.quality }
        if (voice == null) {
            // Some engines publish bundled voices shortly after reporting successful initialization.
            // Retry only the local lookup. Never replay a submitted utterance or extend its deadline.
            if (attempt >= 3) return finish(Reading.UNAVAILABLE)
            main.postDelayed({
                if (pending === item) speak(item, attempt + 1)
            }, item, 500L shl attempt)
            return
        }
        // Never setLanguage() or use a default voice as a fallback. Both can select a network voice.
        if (engine.setVoice(voice) != TextToSpeech.SUCCESS || engine.voice?.name != voice.name ||
            engine.speak(item.text, TextToSpeech.QUEUE_FLUSH, null, item.id) != TextToSpeech.SUCCESS) {
            finish(Reading.UNAVAILABLE)
        }
    }

    fun cancel() {
        if (pending != null) finish(Reading.IDLE)
    }

    private fun finish(result: Reading) {
        val item = pending ?: return
        pending = null
        timer.cancel()
        main.removeCallbacksAndMessages(item)
        if (ready && item.code != PhraseTable.ELVISH) tts?.stop()
        elf?.release()
        elf = null
        music?.setVolume(.22f, .22f)
        if (muted) {
            manager.abandonAudioFocusRequest(request)
            focused = false
        }
        status(result)
    }

    override fun close() {
        enable(false)
        closed = true
        music?.release()
        tts?.shutdown()
        main.removeCallbacksAndMessages(null)
    }
}
