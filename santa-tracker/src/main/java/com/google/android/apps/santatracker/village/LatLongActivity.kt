/* Google Santa Tracker Present Delivery, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.OnBackPressedCallback

class LatLongActivity : VillageScreen() {
    private lateinit var screen: LatLongView
    private lateinit var game: LatLongGame
    private lateinit var sound: LatLongSound
    private var resumed = false
    private var visible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = LatLongSound(this)
        game = LatLongGame(intent.getBooleanExtra("muted", true), play = sound::play)
        savedInstanceState?.getByteArray("latlong")?.let(game::restore)
        screen = LatLongView(this, game) { sound.sync(game, visible) }
        screen.setOnKeyListener { _, code, event ->
            val key = when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT -> LatLongKey.LEFT
                KeyEvent.KEYCODE_DPAD_RIGHT -> LatLongKey.RIGHT
                KeyEvent.KEYCODE_DPAD_UP -> LatLongKey.UP
                KeyEvent.KEYCODE_DPAD_DOWN -> LatLongKey.DOWN
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_BUTTON_A -> LatLongKey.OK
                KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_B -> LatLongKey.BACK
                KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_BUTTON_START -> LatLongKey.MENU
                else -> return@setOnKeyListener false
            }
            // Only direction keys may repeat. Holding OK must never confirm another package.
            val direction = key.dx != 0 || key.dy != 0
            if (event.action == KeyEvent.ACTION_DOWN && (event.repeatCount == 0 || direction && game.active)) {
                send(key)
            }
            true
        }
        setContentView(screen)
        watchRecords(Stop.LATLONG) {
            when (game.phase) {
                LatLongPhase.INTRO, LatLongPhase.PLAY -> playing()
                LatLongPhase.RESULT -> finishRound(game.score)
                LatLongPhase.PAUSE, LatLongPhase.EXIT -> Unit
            }
        }
        screen.requestFocus()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = send(LatLongKey.BACK)
        })
    }

    private fun send(key: LatLongKey) {
        if (!visible || isFinishing) return
        game.key(key)
        if (game.phase == LatLongPhase.EXIT) finish() else screen.refresh(true)
    }

    private fun sync() {
        if (!::screen.isInitialized) return
        visible = resumed && hasWindowFocus() && !isFinishing
        if (!visible) game.pause()
        screen.refresh(visible)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putByteArray("latlong", game.save())
        super.onSaveInstanceState(outState)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); sync() }
    override fun onResume() { super.onResume(); resumed = true; sync() }
    override fun onPause() { resumed = false; sync(); super.onPause() }
    override fun onDestroy() { sound.close(); super.onDestroy() }
}
