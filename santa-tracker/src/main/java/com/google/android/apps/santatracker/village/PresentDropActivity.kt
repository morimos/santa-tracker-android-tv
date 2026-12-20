/* Google Santa Tracker Present Drop, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.OnBackPressedCallback

class PresentDropActivity : VillageScreen() {
    private lateinit var screen: PresentDropView
    private lateinit var game: PresentDropGame
    private lateinit var sound: PresentDropSound
    private var resumed = false
    private var visible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = PresentDropSound(this)
        game = PresentDropGame(intent.getBooleanExtra("muted", true), play = sound::play)
        savedInstanceState?.getByteArray("presentdrop")?.let(game::restore)
        screen = PresentDropView(this, game) { sound.sync(game, visible) }
        screen.setOnKeyListener { _, code, event ->
            val key = when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT -> PresentDropKey.LEFT
                KeyEvent.KEYCODE_DPAD_RIGHT -> PresentDropKey.RIGHT
                KeyEvent.KEYCODE_DPAD_UP -> PresentDropKey.UP
                KeyEvent.KEYCODE_DPAD_DOWN -> PresentDropKey.DOWN
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_BUTTON_A -> PresentDropKey.OK
                KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_B -> PresentDropKey.BACK
                KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_BUTTON_START -> PresentDropKey.MENU
                else -> return@setOnKeyListener false
            }
            // One gift per physical press, even when held past the cooldown.
            if (event.action == KeyEvent.ACTION_UP || event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                send(key, event.action == KeyEvent.ACTION_DOWN)
            }
            true
        }
        setContentView(screen)
        watchRecords(Stop.DROP) {
            when (game.phase) {
                PresentDropPhase.INTRO, PresentDropPhase.RUN -> playing()
                PresentDropPhase.RESULT -> finishRound(game.score)
                PresentDropPhase.PAUSE, PresentDropPhase.EXIT -> Unit
            }
        }
        screen.requestFocus()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = send(PresentDropKey.BACK, true)
        })
    }

    private fun send(key: PresentDropKey, down: Boolean) {
        if (!visible || isFinishing) return
        game.key(key, down)
        if (game.phase == PresentDropPhase.EXIT) finish() else screen.refresh(true)
    }

    private fun sync() {
        if (!::screen.isInitialized) return
        visible = resumed && hasWindowFocus() && !isFinishing
        if (!visible) game.pause()
        screen.refresh(visible)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putByteArray("presentdrop", game.save())
        super.onSaveInstanceState(outState)
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); sync() }
    override fun onResume() { super.onResume(); resumed = true; sync() }
    override fun onPause() { resumed = false; sync(); super.onPause() }
    override fun onDestroy() { sound.close(); super.onDestroy() }
}
