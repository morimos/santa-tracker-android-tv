/* Google Santa Tracker Boatload, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.OnBackPressedCallback

class BoatloadActivity : VillageScreen() {
    private lateinit var screen: BoatloadView
    private lateinit var game: BoatloadGame
    private lateinit var sound: BoatloadSound
    private var resumed = false
    private var visible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = BoatloadSound(this)
        game = BoatloadGame(intent.getBooleanExtra("muted", true), play = sound::play)
        savedInstanceState?.getByteArray("boatload")?.let(game::restore)
        screen = BoatloadView(this, game) { sound.sync(game, visible) }
        screen.setOnKeyListener { _, code, event ->
            val key = when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT -> BoatloadKey.LEFT
                KeyEvent.KEYCODE_DPAD_RIGHT -> BoatloadKey.RIGHT
                KeyEvent.KEYCODE_DPAD_UP -> BoatloadKey.UP
                KeyEvent.KEYCODE_DPAD_DOWN -> BoatloadKey.DOWN
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_BUTTON_A -> BoatloadKey.OK
                KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_B -> BoatloadKey.BACK
                KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_BUTTON_START -> BoatloadKey.MENU
                else -> return@setOnKeyListener false
            }
            if (event.action == KeyEvent.ACTION_UP || event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                send(key, event)
            }
            true
        }
        setContentView(screen)
        watchRecords(Stop.BOATLOAD) {
            when (game.phase) {
                BoatloadPhase.INTRO, BoatloadPhase.RUN -> playing()
                BoatloadPhase.RESULT -> finishRound(game.score)
                BoatloadPhase.PAUSE, BoatloadPhase.EXIT -> Unit
            }
        }
        screen.requestFocus()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = send(BoatloadKey.BACK)
        })
    }

    private fun send(key: BoatloadKey, event: KeyEvent? = null) {
        if (!visible || isFinishing) return
        if (event == null) game.key(key)
        else game.key(key, event.action == KeyEvent.ACTION_DOWN, event.eventTime - event.downTime, event.isCanceled)
        if (game.phase == BoatloadPhase.EXIT) finish() else screen.refresh(true)
    }

    private fun sync() {
        if (!::screen.isInitialized) return
        visible = resumed && hasWindowFocus() && !isFinishing
        if (!visible) game.pause()
        screen.refresh(visible)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putByteArray("boatload", game.save())
        super.onSaveInstanceState(outState)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); sync() }
    override fun onResume() { super.onResume(); resumed = true; sync() }
    override fun onPause() { resumed = false; sync(); super.onPause() }
    override fun onDestroy() { sound.close(); super.onDestroy() }
}
