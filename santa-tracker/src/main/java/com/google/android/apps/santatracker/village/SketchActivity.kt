/* Google Santa Tracker Speed Sketch, Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.OnBackPressedCallback

class SketchActivity : VillageScreen() {
    private lateinit var screen: SketchView
    private lateinit var game: SketchGame
    private lateinit var sound: SketchSound
    private var resumed = false
    private var visible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = SketchSound(this)
        game = SketchGame(intent.getBooleanExtra("muted",true), play = sound::play)
        savedInstanceState?.getByteArray("rounds")?.let(game::restore)
        screen = SketchView(this, game) { text -> sound.sync(game,visible,text) }
        screen.setOnKeyListener { _, code, event ->
            val key = when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT -> SketchKey.LEFT
                KeyEvent.KEYCODE_DPAD_RIGHT -> SketchKey.RIGHT
                KeyEvent.KEYCODE_DPAD_UP -> SketchKey.UP
                KeyEvent.KEYCODE_DPAD_DOWN -> SketchKey.DOWN
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_BUTTON_A -> SketchKey.OK
                KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_B -> SketchKey.BACK
                KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_BUTTON_START -> SketchKey.MENU
                else -> return@setOnKeyListener false
            }
            if (event.action == KeyEvent.ACTION_UP || event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                send(key,event.action == KeyEvent.ACTION_DOWN)
            }
            true
        }
        setContentView(screen)
        watchRecords(Stop.SKETCH) {
            when (game.phase) {
                SketchPhase.INTRO, SketchPhase.TASK, SketchPhase.DRAW -> playing()
                SketchPhase.RESULTS -> finishRound(game.score)
                SketchPhase.PAUSE, SketchPhase.FEEDBACK, SketchPhase.DETAIL, SketchPhase.EXIT -> Unit
            }
        }
        screen.requestFocus()
        onBackPressedDispatcher.addCallback(this,object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = send(SketchKey.BACK,true)
        })
    }

    private fun send(key: SketchKey, down: Boolean) {
        if (!visible || isFinishing) return
        game.key(key,down)
        if (game.phase == SketchPhase.EXIT) finish() else screen.refresh(true)
    }

    private fun sync() {
        if (!::screen.isInitialized) return
        visible = resumed && hasWindowFocus() && !isFinishing
        if (!visible) game.pause()
        screen.refresh(visible)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putByteArray("rounds",game.save())
        super.onSaveInstanceState(outState)
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); sync() }
    override fun onResume() { super.onResume(); resumed = true; sync() }
    override fun onPause() { resumed = false; sync(); super.onPause() }
    override fun onDestroy() { sound.close(); super.onDestroy() }
}
