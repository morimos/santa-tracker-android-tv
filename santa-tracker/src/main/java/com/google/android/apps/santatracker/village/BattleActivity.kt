/* Google Santa Tracker Wrap Battle, Copyright 2016 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC. Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.OnBackPressedCallback

class BattleActivity : VillageScreen() {
    private lateinit var screen: BattleView
    private lateinit var game: BattleGame
    private lateinit var sound: BattleSound
    private var resumed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = BattleSound(this)
        game = BattleGame(BattleSong.read(assets.open("battle/levels.txt")),
            intent.getBooleanExtra("muted",true),sound::play)
        savedInstanceState?.getByteArray("battle")?.let(game::restore)
        screen = BattleView(this,game,sound)
        screen.setOnKeyListener { _,code,event ->
            val key = when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT -> BattleKey.LEFT
                KeyEvent.KEYCODE_DPAD_UP -> BattleKey.UP
                KeyEvent.KEYCODE_DPAD_DOWN -> BattleKey.DOWN
                KeyEvent.KEYCODE_DPAD_RIGHT -> BattleKey.RIGHT
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_BUTTON_A -> BattleKey.OK
                KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_B,
                KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_BUTTON_START -> BattleKey.BACK
                else -> return@setOnKeyListener false
            }
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 ||
                event.action == KeyEvent.ACTION_UP) {
                screen.press(key,event.action == KeyEvent.ACTION_DOWN,event.eventTime)
                if (game.phase == BattlePhase.EXIT) finish()
            }
            true
        }
        setContentView(screen)
        watchRecords(Stop.BATTLE) {
            when (game.phase) {
                BattlePhase.INTRO, BattlePhase.PLAY -> playing()
                BattlePhase.RESULT -> finishRound(game.score)
                BattlePhase.PAUSE, BattlePhase.EXIT -> Unit
            }
        }
        screen.requestFocus()
        onBackPressedDispatcher.addCallback(this,object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                screen.press(BattleKey.BACK,true)
                if (game.phase == BattlePhase.EXIT) finish()
            }
        })
    }

    private fun sync() {
        if (::screen.isInitialized) screen.activate(resumed && hasWindowFocus() && !isFinishing)
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); sync() }
    override fun onResume() { super.onResume(); resumed = true; sync() }
    override fun onPause() { resumed = false; sync(); super.onPause() }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putByteArray("battle",game.save())
        super.onSaveInstanceState(outState)
    }
    override fun onDestroy() {
        screen.close()
        sound.close()
        super.onDestroy()
    }
}
