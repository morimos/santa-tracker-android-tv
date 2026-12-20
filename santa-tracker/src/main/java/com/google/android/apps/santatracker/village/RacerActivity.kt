/* Google Santa Tracker Racer, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.OnBackPressedCallback

class RacerActivity : VillageScreen() {
    private lateinit var screen: RacerView
    private lateinit var game: RacerGame
    private lateinit var sound: RacerSound
    private var resumed = false
    private var visible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = RacerSound(this)
        game = RacerGame(intent.getBooleanExtra("muted",true), play = sound::play)
        savedInstanceState?.getByteArray("race")?.let(game::restore)
        screen = RacerView(this, game) { sound.sync(game,visible) }
        screen.setOnKeyListener { _, code, event ->
            val key = when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT -> RacerKey.LEFT
                KeyEvent.KEYCODE_DPAD_RIGHT -> RacerKey.RIGHT
                KeyEvent.KEYCODE_DPAD_UP -> RacerKey.UP
                KeyEvent.KEYCODE_DPAD_DOWN -> RacerKey.DOWN
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_BUTTON_A -> RacerKey.OK
                KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_B -> RacerKey.BACK
                KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_BUTTON_START -> RacerKey.MENU
                else -> return@setOnKeyListener false
            }
            if (event.action == KeyEvent.ACTION_UP || event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                send(key,event.action == KeyEvent.ACTION_DOWN)
            }
            true
        }
        setContentView(screen)
        watchRecords(Stop.RACER) {
            when (game.phase) {
                RacerPhase.INTRO, RacerPhase.RACE -> playing()
                RacerPhase.RESULT -> finishRound(game.score)
                RacerPhase.PAUSE, RacerPhase.EXIT -> Unit
            }
        }
        screen.requestFocus()
        onBackPressedDispatcher.addCallback(this,object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = send(RacerKey.BACK,true)
        })
    }

    private fun send(key: RacerKey, down: Boolean) {
        if (!visible || isFinishing) return
        game.key(key,down)
        if (game.phase == RacerPhase.EXIT) finish() else screen.refresh(true)
    }

    private fun sync() {
        if (!::screen.isInitialized) return
        visible = resumed && hasWindowFocus() && !isFinishing
        if (!visible) game.pause()
        screen.refresh(visible)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putByteArray("race",game.save())
        super.onSaveInstanceState(outState)
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); sync() }
    override fun onResume() { super.onResume(); resumed = true; sync() }
    override fun onPause() { resumed = false; sync(); super.onPause() }
    override fun onDestroy() { sound.close(); super.onDestroy() }
}
