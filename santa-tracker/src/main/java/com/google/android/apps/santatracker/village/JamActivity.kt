/* Google Santa Tracker Jam Band, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.OnBackPressedCallback

class JamActivity : VillageScreen() {
    private lateinit var screen: JamView
    private lateinit var game: JamGame
    private lateinit var sound: JamSound
    private var resumed = false
    private var visible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        game = JamGame(savedInstanceState?.getBoolean("mute") ?: intent.getBooleanExtra("muted",true))
        val data = savedInstanceState?.getString("band") ?: getPreferences(MODE_PRIVATE).getString("band",null)
        data?.let { game.restore(it) }
        sound = JamSound(this)
        screen = JamView(this,game)
        screen.setOnKeyListener { _, code, event ->
            val key = when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT -> JamKey.LEFT
                KeyEvent.KEYCODE_DPAD_RIGHT -> JamKey.RIGHT
                KeyEvent.KEYCODE_DPAD_UP -> JamKey.UP
                KeyEvent.KEYCODE_DPAD_DOWN -> JamKey.DOWN
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_BUTTON_A -> JamKey.OK
                KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_B -> JamKey.BACK
                KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_BUTTON_START -> JamKey.MENU
                else -> return@setOnKeyListener false
            }
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) send(key)
            true
        }
        setContentView(screen)
        screen.requestFocus()
        onBackPressedDispatcher.addCallback(this,object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = send(JamKey.BACK)
        })
    }

    private fun send(key: JamKey) {
        if (!visible || isFinishing) return
        val preview = game.key(key,screen.frame())
        if (game.phase == JamPhase.EXIT) finish()
        else refresh(preview)
    }

    private fun refresh(preview: Int = -1) {
        screen.refresh(visible)
        sound.sync(game.band,visible && game.phase == JamPhase.STAGE && !game.muted,screen.clockStart,preview)
    }

    private fun sync() {
        if (!::screen.isInitialized) return
        val active = resumed && hasWindowFocus() && !isFinishing
        if (!active && visible) game.pause()
        visible = active
        refresh()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("band",game.save())
        outState.putBoolean("mute",game.muted)
        super.onSaveInstanceState(outState)
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); sync() }
    override fun onResume() { super.onResume(); resumed = true; sync() }
    override fun onPause() {
        resumed = false
        sync()
        getPreferences(MODE_PRIVATE).edit().putString("band",game.save()).apply()
        super.onPause()
    }
    override fun onDestroy() { sound.close(); super.onDestroy() }
}
