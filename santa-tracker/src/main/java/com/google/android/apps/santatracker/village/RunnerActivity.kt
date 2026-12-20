/* Google Santa Tracker Runner, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.OnBackPressedCallback

class RunnerActivity : VillageScreen() {
    private lateinit var screen: RunnerView
    private lateinit var game: RunnerGame
    private lateinit var sound: RunnerSound
    private var resumed = false
    private var visible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = RunnerSound(this)
        game = RunnerGame(intent.getBooleanExtra("muted", true), play = sound::play)
        savedInstanceState?.getByteArray("run")?.let(game::restore)
        screen = RunnerView(this, game) { sound.sync(game, visible) }
        screen.setOnKeyListener { _, code, event ->
            val key = when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT -> RunnerKey.LEFT
                KeyEvent.KEYCODE_DPAD_RIGHT -> RunnerKey.RIGHT
                KeyEvent.KEYCODE_DPAD_UP -> RunnerKey.UP
                KeyEvent.KEYCODE_DPAD_DOWN -> RunnerKey.DOWN
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_BUTTON_A -> RunnerKey.OK
                KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_B -> RunnerKey.BACK
                KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_BUTTON_START -> RunnerKey.MENU
                else -> return@setOnKeyListener false
            }
            // One jump per physical press. Repeats must not spend the second jump.
            if (event.action == KeyEvent.ACTION_UP || event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                send(key, event.action == KeyEvent.ACTION_DOWN)
            }
            true
        }
        setContentView(screen)
        watchRecords(Stop.RUNNER) {
            when (game.phase) {
                RunnerPhase.INTRO, RunnerPhase.RUN -> playing()
                RunnerPhase.RESULT -> finishRound(game.score)
                RunnerPhase.PAUSE, RunnerPhase.EXIT -> Unit
            }
        }
        screen.requestFocus()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = send(RunnerKey.BACK, true)
        })
    }

    private fun send(key: RunnerKey, down: Boolean) {
        if (!visible || isFinishing) return
        game.key(key, down)
        if (game.phase == RunnerPhase.EXIT) finish() else screen.refresh(true)
    }

    private fun sync() {
        if (!::screen.isInitialized) return
        visible = resumed && hasWindowFocus() && !isFinishing
        if (!visible) game.pause()
        screen.refresh(visible)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putByteArray("run", game.save())
        super.onSaveInstanceState(outState)
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); sync() }
    override fun onResume() { super.onResume(); resumed = true; sync() }
    override fun onPause() { resumed = false; sync(); super.onPause() }
    override fun onDestroy() { sound.close(); super.onDestroy() }
}
