/* Copyright 2015 Google Inc. All rights reserved. Copyright 2020 Google LLC.
 * Apache-2.0. Native TV adaptation of Santa Search. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.media.*
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.OnBackPressedCallback
import com.google.android.apps.santatracker.R

class SearchActivity : VillageScreen() {
    private lateinit var screen: SearchView
    private lateinit var audio: SearchSound
    private lateinit var game: SearchGame
    private var resumed = false
    private var armed = false
    private val holdZoom = Runnable {
        if (armed && screen.active && game.mode == SearchMode.FIND) {
            armed = false
            send(SearchInput.LONG_OK)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val maps = SearchMap.read { assets.open("search/$it") }
        game = SearchGame(maps, intent.getBooleanExtra("muted",true),
            initialMap = intent.getIntExtra(RecordGallery.EXTRA_VARIANT, 0))
        savedInstanceState?.getIntArray("search")?.let(game::restore)
        audio = SearchSound(this)
        screen = SearchView(this,game)
        setContentView(screen)
        screen.requestFocus()
        onBackPressedDispatcher.addCallback(this,object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = send(SearchInput.BACK)
        })
        watchRecords(Stop.SEARCH) {
            if (game.mode == SearchMode.FIND) playing(game.choice)
            else if (game.mode == SearchMode.RESULT && game.elapsedMs > 0) {
                finishRound(game.elapsedMs, game.choice)
            }
        }
    }
    override fun onSaveInstanceState(outState: Bundle) {
        game.syncClock(SystemClock.uptimeMillis(), screen.active)
        outState.putIntArray("search",game.save())
        super.onSaveInstanceState(outState)
    }
    private fun cancelZoom() {
        armed = false
        screen.removeCallbacks(holdZoom)
    }
    private fun sync() {
        if (!::screen.isInitialized) return
        val visible = resumed && hasWindowFocus() && !isFinishing
        if (!visible) cancelZoom()
        screen.active = visible
        audio.enable(visible && !game.muted)
        game.syncClock(SystemClock.uptimeMillis(), visible)
    }
    override fun onResume() { super.onResume(); resumed = true; sync() }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); sync() }
    override fun onPause() { resumed = false; sync(); super.onPause() }
    override fun onDestroy() {
        cancelZoom()
        audio.close()
        screen.close()
        super.onDestroy()
    }

    private fun map(code: Int) = when (code) {
        KeyEvent.KEYCODE_DPAD_LEFT -> SearchInput.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> SearchInput.RIGHT
        KeyEvent.KEYCODE_DPAD_UP -> SearchInput.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> SearchInput.DOWN
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_A,
        KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> SearchInput.OK
        KeyEvent.KEYCODE_BUTTON_B -> SearchInput.BACK
        KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_BUTTON_START -> SearchInput.MENU
        else -> null
    }
    override fun onKeyDown(code: Int,event: KeyEvent): Boolean {
        val key = map(code) ?: return super.onKeyDown(code,event)
        if (!screen.active) return true
        val arrow = key.dx != 0 || key.dy != 0
        if (game.mode == SearchMode.FIND && key == SearchInput.OK) {
            if (event.repeatCount == 0) {
                armed = true
                screen.postDelayed(holdZoom,480L)
            }
        } else if (arrow && game.mode == SearchMode.FIND) {
            if (event.repeatCount == 0) {
                send(key)
                screen.hold(key)
            }
        } else if (event.repeatCount == 0 || (arrow && event.repeatCount%3 == 0)) send(key)
        return true
    }
    override fun onKeyUp(code: Int,event: KeyEvent): Boolean {
        val key = map(code) ?: return super.onKeyUp(code,event)
        screen.release(key)
        if (key == SearchInput.OK && armed) {
            cancelZoom()
            if (!event.isCanceled && game.mode == SearchMode.FIND)
                send(if (event.eventTime-event.downTime >= 480) SearchInput.LONG_OK else SearchInput.OK)
        }
        return true
    }
    private fun send(key: SearchInput) {
        if (!screen.active) return
        val inputAt = SystemClock.uptimeMillis()
        val effect = game.key(key)
        if (game.mode != SearchMode.FIND) {
            cancelZoom()
            screen.release()
        }
        when (effect) {
            SearchEffect.EXIT -> { finish(); return }
            SearchEffect.SOUND -> sync()
            SearchEffect.HINT -> audio.hint()
            SearchEffect.FOUND -> audio.found(game.lastFound)
            else -> Unit
        }
        screen.update(effect)
        // Exclude the initial map decode. Stop at the final key, before feedback and drawing.
        game.syncClock(if (effect == SearchEffect.OPEN) SystemClock.uptimeMillis() else inputAt, screen.active)
    }
}

private class SearchSound(context: Context) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attrs).setMaxStreams(4).build()
    private val voices = listOf(R.raw.search_santa,R.raw.search_penguin,R.raw.search_gingerbread,
        R.raw.search_reindeer,R.raw.search_pegman,R.raw.search_mrs).map { pool.load(app,it,1) }
    private val hintSound = pool.load(app,R.raw.search_hint,1)
    private var enabled = false
    private var focused = false
    private var music: MediaPlayer? = null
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
            if (music == null) music = MediaPlayer.create(app,R.raw.search_music,attrs,0)?.apply {
                setVolume(.26f,.26f)
                isLooping = true
            }
            music?.start()
        } else {
            music?.pause()
            pool.autoPause()
        }
    }
    fun found(index: Int) { if (focused) pool.play(voices[index],.62f,.62f,2,0,1f) }
    fun hint() { if (focused) pool.play(hintSound,.54f,.54f,1,0,1f) }
    override fun close() {
        enable(false)
        music?.release()
        pool.release()
    }
}
