/* Google Santa Tracker Snow Dodgeball, Copyright 2025 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.OnBackPressedCallback

class DodgeActivity : VillageScreen() {
    private lateinit var screen: DodgeView
    private lateinit var game: DodgeGame
    private lateinit var sound: DodgeSound
    private var resumed = false
    private var visible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = DodgeSound(this)
        game = DodgeGame(intent.getBooleanExtra("muted", true), play = sound::play)
        savedInstanceState?.getByteArray("dodge")?.let(game::restore)
        screen = DodgeView(this, game) { sound.sync(game, visible) }
        screen.setOnKeyListener { _, code, event ->
            val key = when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT -> DodgeKey.LEFT
                KeyEvent.KEYCODE_DPAD_RIGHT -> DodgeKey.RIGHT
                KeyEvent.KEYCODE_DPAD_UP -> DodgeKey.UP
                KeyEvent.KEYCODE_DPAD_DOWN -> DodgeKey.DOWN
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_BUTTON_A -> DodgeKey.OK
                KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_B -> DodgeKey.BACK
                KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_BUTTON_START -> DodgeKey.MENU
                else -> return@setOnKeyListener false
            }
            // One target or action per press. Holding OK may never confirm a new menu.
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) send(key)
            true
        }
        setContentView(screen)
        screen.requestFocus()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = send(DodgeKey.BACK)
        })
        watchRecords(Stop.DODGE) {
            if (game.active) playing(game.level)
            else if (game.phase == DodgePhase.RESULT && game.won && game.accuracy > 0) {
                finishRound(game.accuracy, game.level)
            }
        }
    }

    private fun send(key: DodgeKey) {
        if (!visible || isFinishing) return
        game.key(key)
        if (game.phase == DodgePhase.EXIT) finish() else screen.refresh(true)
    }

    private fun sync() {
        if (!::screen.isInitialized) return
        visible = resumed && hasWindowFocus() && !isFinishing
        if (!visible) game.pause()
        screen.refresh(visible)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putByteArray("dodge", game.save())
        super.onSaveInstanceState(outState)
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); sync() }
    override fun onResume() { super.onResume(); resumed = true; sync() }
    override fun onPause() { resumed = false; sync(); super.onPause() }
    override fun onDestroy() { sound.close(); super.onDestroy() }
}
