/* Google Santa Tracker Mercator, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.OnBackPressedCallback

class MercatorActivity : VillageScreen() {
    private lateinit var screen: MercatorView
    private lateinit var game: MercatorGame
    private lateinit var sound: MercatorSound
    private var resumed = false
    private var visible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val levels = MercatorLevel.read(assets.open("mercator/levels.bin"))
        sound = MercatorSound(this)
        game = MercatorGame(levels,intent.getBooleanExtra("muted",true),play = sound::play)
        savedInstanceState?.getByteArray("mercator")?.let(game::restore)
        if (game.phase == MercatorPhase.EXIT) {
            finish()
            return
        }
        screen = MercatorView(this,game) { sound.sync(game,visible) }
        screen.setOnKeyListener { _, code, event ->
            val key = when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT -> MercatorKey.LEFT
                KeyEvent.KEYCODE_DPAD_RIGHT -> MercatorKey.RIGHT
                KeyEvent.KEYCODE_DPAD_UP -> MercatorKey.UP
                KeyEvent.KEYCODE_DPAD_DOWN -> MercatorKey.DOWN
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_BUTTON_A -> MercatorKey.OK
                KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_B -> MercatorKey.BACK
                KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_BUTTON_START -> MercatorKey.MENU
                else -> return@setOnKeyListener false
            }
            if (event.action == KeyEvent.ACTION_UP || event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                send(key,event.action == KeyEvent.ACTION_DOWN)
            }
            true
        }
        setContentView(screen)
        watchRecords(Stop.MERCATOR) {
            when (game.phase) {
                MercatorPhase.INTRO, MercatorPhase.PLAY -> playing()
                MercatorPhase.RESULT -> finishRound(game.score)
                MercatorPhase.PAUSE, MercatorPhase.EXIT -> Unit
            }
        }
        screen.requestFocus()
        onBackPressedDispatcher.addCallback(this,object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = send(MercatorKey.BACK,true)
        })
    }

    private fun send(key: MercatorKey, down: Boolean) {
        if (!visible || isFinishing) return
        game.key(key,down)
        if (game.phase == MercatorPhase.EXIT) finish() else screen.refresh(true)
    }

    private fun sync() {
        if (!::screen.isInitialized) return
        visible = resumed && hasWindowFocus() && !isFinishing
        if (!visible) game.pause()
        screen.refresh(visible)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); sync() }
    override fun onResume() { super.onResume(); resumed = true; sync() }
    override fun onPause() { resumed = false; sync(); super.onPause() }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putByteArray("mercator",game.save())
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        if (::screen.isInitialized) screen.close()
        sound.close()
        super.onDestroy()
    }
}
