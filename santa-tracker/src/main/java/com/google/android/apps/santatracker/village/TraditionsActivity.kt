/* Apache-2.0. Native adaptation of Santa Tracker Web traditions.
 * Copyright 2015 Google Inc. All rights reserved. Copyright 2020 Google LLC.
 * Attribution and transformations are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.OnBackPressedCallback
import com.google.android.apps.santatracker.R

class TraditionsActivity : VillageScreen() {
    private lateinit var screen: TraditionsView
    private var sound: TraditionsSound? = null
    private var resumed = false
    private var lastKeyTime = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val countries = Tradition.read(assets.open("traditions/countries.txt"))
        val model = TraditionsModel(countries, savedInstanceState?.getString("country"),
            savedInstanceState?.getBoolean("reading") ?: false, savedInstanceState?.getInt("line") ?: 0)
        if (!intent.getBooleanExtra("muted", true)) sound = TraditionsSound(this)
        screen = TraditionsView(this, model)
        screen.isSoundEffectsEnabled = false
        screen.setOnClickListener { handle(TraditionKey.OK) }
        screen.setOnKeyListener { _, code, event ->
            val action = key(code) ?: return@setOnKeyListener false
            if (event.action == KeyEvent.ACTION_DOWN) {
                val repeat = action != TraditionKey.OK && action != TraditionKey.BACK &&
                    event.eventTime - lastKeyTime >= 160L
                if (event.repeatCount == 0 || repeat) {
                    lastKeyTime = event.eventTime
                    handle(action)
                }
            }
            true
        }
        setContentView(screen)
        screen.requestFocus()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = handle(TraditionKey.BACK)
        })
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("country", screen.model.current.id)
        outState.putBoolean("reading", screen.model.detail)
        outState.putInt("line", screen.model.scroll)
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        sound?.enable(hasWindowFocus())
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        sound?.enable(resumed && hasFocus)
    }

    override fun onPause() {
        resumed = false
        sound?.enable(false)
        super.onPause()
    }

    override fun onDestroy() {
        screen.close()
        sound?.close()
        super.onDestroy()
    }

    private fun handle(key: TraditionKey) {
        if (isFinishing) return
        if (!screen.press(key)) finish()
        else if (key == TraditionKey.OK || key == TraditionKey.BACK ||
            (screen.model.detail && (key == TraditionKey.LEFT || key == TraditionKey.RIGHT))) {
            sound?.click()
        }
    }

    private fun key(code: Int) = when (code) {
        KeyEvent.KEYCODE_DPAD_LEFT -> TraditionKey.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> TraditionKey.RIGHT
        KeyEvent.KEYCODE_DPAD_UP -> TraditionKey.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> TraditionKey.DOWN
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_A,
        KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> TraditionKey.OK
        KeyEvent.KEYCODE_BUTTON_B -> TraditionKey.BACK
        else -> null
    }

}

/** Reuse the two matching village resources. The scene music loops after its intro. */
private class TraditionsSound(context: Context) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attributes).setMaxStreams(2).build()
    private val tap = pool.load(app, R.raw.village_tap, 1)
    private var music: MediaPlayer? = null
    private var active = false
    private var focused = false
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes).setOnAudioFocusChangeListener {
            if (active) focus(it == AudioManager.AUDIOFOCUS_GAIN)
        }.build()

    private fun focus(play: Boolean) {
        focused = play
        if (play) {
            if (music == null) music = MediaPlayer.create(app, R.raw.maker_music, attributes, 0)?.apply {
                setVolume(.26f, .26f)
                setOnCompletionListener {
                    it.seekTo(2376L, MediaPlayer.SEEK_CLOSEST)
                    if (focused) it.start()
                }
            }
            music?.start()
        } else {
            music?.pause()
            pool.autoPause()
        }
    }

    fun enable(on: Boolean) {
        if (active == on) return
        active = on
        if (on) focus(manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        else {
            focus(false)
            manager.abandonAudioFocusRequest(request)
        }
    }

    fun click() {
        if (focused) pool.play(tap, .55f, .55f, 1, 0, 1f)
    }

    override fun close() {
        enable(false)
        music?.release()
        pool.release()
    }
}
