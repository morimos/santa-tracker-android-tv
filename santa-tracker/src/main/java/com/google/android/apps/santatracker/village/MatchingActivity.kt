/* Google Santa Tracker Matching, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.OnBackPressedCallback

class MatchingActivity : VillageScreen() {
    private lateinit var screen: MatchingView
    private lateinit var game: MatchingGame
    private lateinit var sound: MatchingSound
    private var resumed = false
    private var visible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val levels = assets.open("matching/levels.tsv").bufferedReader().useLines { lines ->
            lines.map(::MatchingLevel).toList()
        }
        sound = MatchingSound(this)
        game = MatchingGame(levels, intent.getBooleanExtra("muted", true), play = sound::play)
        savedInstanceState?.getByteArray("matching")?.let(game::restore)
        screen = MatchingView(this, game) { sound.sync(game, visible) }
        screen.setOnKeyListener { _, code, event ->
            val key = when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT -> MatchingKey.LEFT
                KeyEvent.KEYCODE_DPAD_RIGHT -> MatchingKey.RIGHT
                KeyEvent.KEYCODE_DPAD_UP -> MatchingKey.UP
                KeyEvent.KEYCODE_DPAD_DOWN -> MatchingKey.DOWN
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_BUTTON_A -> MatchingKey.OK
                KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_B,
                KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_BUTTON_START -> MatchingKey.BACK
                else -> return@setOnKeyListener false
            }
            // Only arrow keys may repeat. Holding OK must never toggle the same door twice.
            if (event.action == KeyEvent.ACTION_DOWN &&
                (event.repeatCount == 0 || key != MatchingKey.OK && key != MatchingKey.BACK)) send(key)
            true
        }
        setContentView(screen)
        watchRecords(Stop.MATCHING) {
            when (game.phase) {
                MatchingPhase.INTRO, MatchingPhase.RUN -> playing()
                MatchingPhase.RESULT -> finishRound(game.score)
                MatchingPhase.PAUSE, MatchingPhase.EXIT -> Unit
            }
        }
        screen.requestFocus()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = send(MatchingKey.BACK)
        })
    }

    private fun send(key: MatchingKey) {
        if (!visible || isFinishing) return
        game.key(key)
        if (game.phase == MatchingPhase.EXIT) finish() else screen.refresh(true)
    }

    private fun sync() {
        if (!::screen.isInitialized) return
        visible = resumed && hasWindowFocus() && !isFinishing
        if (!visible) game.pause()
        screen.refresh(visible)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putByteArray("matching", game.save())
        super.onSaveInstanceState(outState)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        sync()
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        sync()
    }

    override fun onPause() {
        resumed = false
        sync()
        super.onPause()
    }

    override fun onDestroy() {
        sound.close()
        super.onDestroy()
    }
}
