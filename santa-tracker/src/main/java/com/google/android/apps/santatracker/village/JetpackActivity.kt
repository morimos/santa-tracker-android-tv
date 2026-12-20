/* Google Santa Tracker Wichtel-Jetpack, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.OnBackPressedCallback

class JetpackActivity : VillageScreen() {
    private lateinit var screen: JetpackView
    private lateinit var game: JetpackGame
    private lateinit var sound: JetpackSound
    private var resumed = false
    private var visible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = JetpackSound(this)
        game = JetpackGame(intent.getBooleanExtra("muted",true), play = sound::play)
        savedInstanceState?.getByteArray("flight")?.let(game::restore)
        screen = JetpackView(this, game) { sound.sync(game,visible) }
        screen.setOnKeyListener { _, code, event ->
            val key = when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT -> JetpackKey.LEFT
                KeyEvent.KEYCODE_DPAD_RIGHT -> JetpackKey.RIGHT
                KeyEvent.KEYCODE_DPAD_UP -> JetpackKey.UP
                KeyEvent.KEYCODE_DPAD_DOWN -> JetpackKey.DOWN
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_BUTTON_A -> JetpackKey.OK
                KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_B -> JetpackKey.BACK
                KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_BUTTON_START -> JetpackKey.MENU
                else -> return@setOnKeyListener false
            }
            if (event.action == KeyEvent.ACTION_UP || event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                send(key,event.action == KeyEvent.ACTION_DOWN)
            }
            true
        }
        setContentView(screen)
        watchRecords(Stop.JETPACK) {
            when (game.phase) {
                JetpackPhase.INTRO, JetpackPhase.FLIGHT, JetpackPhase.FINISH -> playing()
                JetpackPhase.RESULT -> finishRound(game.score)
                JetpackPhase.PAUSE, JetpackPhase.EXIT -> Unit
            }
        }
        screen.requestFocus()
        onBackPressedDispatcher.addCallback(this,object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = send(JetpackKey.BACK,true)
        })
    }

    private fun send(key: JetpackKey, down: Boolean) {
        if (!visible || isFinishing) return
        game.key(key,down)
        if (game.phase == JetpackPhase.EXIT) finish() else screen.refresh(true)
    }

    private fun sync() {
        if (!::screen.isInitialized) return
        visible = resumed && hasWindowFocus() && !isFinishing
        if (!visible) game.pause()
        screen.refresh(visible)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putByteArray("flight",game.save())
        super.onSaveInstanceState(outState)
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); sync() }
    override fun onResume() { super.onResume(); resumed = true; sync() }
    override fun onPause() { resumed = false; sync(); super.onPause() }
    override fun onDestroy() { sound.close(); super.onDestroy() }
}
