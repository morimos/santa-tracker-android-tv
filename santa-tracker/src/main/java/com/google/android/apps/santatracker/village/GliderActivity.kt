/* Google Santa Tracker Glider, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.OnBackPressedCallback

class GliderActivity : VillageScreen() {
    private lateinit var screen: GliderView
    private lateinit var game: GliderGame
    private lateinit var sound: GliderSound
    private var resumed = false
    private var visible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = GliderSound(this)
        val catalog = assets.open("glider/buildings.tsv").bufferedReader().use {
            GliderBuilding.read(it.readLines())
        }
        game = GliderGame(catalog, intent.getBooleanExtra("muted", true), play = sound::play)
        savedInstanceState?.getByteArray("flight")?.let(game::restore)
        screen = GliderView(this, game, catalog) { sound.sync(game,visible) }
        screen.setOnKeyListener { _, code, event ->
            val key = when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT -> GliderKey.LEFT
                KeyEvent.KEYCODE_DPAD_RIGHT -> GliderKey.RIGHT
                KeyEvent.KEYCODE_DPAD_UP -> GliderKey.UP
                KeyEvent.KEYCODE_DPAD_DOWN -> GliderKey.DOWN
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_BUTTON_A -> GliderKey.OK
                KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_B -> GliderKey.BACK
                KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_BUTTON_START -> GliderKey.MENU
                else -> return@setOnKeyListener false
            }
            if (event.action == KeyEvent.ACTION_UP || event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                send(key,event.action == KeyEvent.ACTION_DOWN)
            }
            true
        }
        setContentView(screen)
        watchRecords(Stop.GLIDER) {
            when (game.phase) {
                GliderPhase.INTRO, GliderPhase.FLIGHT -> playing()
                GliderPhase.RESULT -> finishRound(game.score)
                GliderPhase.PAUSE, GliderPhase.EXIT -> Unit
            }
        }
        screen.requestFocus()
        onBackPressedDispatcher.addCallback(this,object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = send(GliderKey.BACK,true)
        })
    }

    private fun send(key: GliderKey, down: Boolean) {
        if (!visible || isFinishing) return
        game.key(key,down)
        if (game.phase == GliderPhase.EXIT) finish() else screen.refresh(true)
    }

    private fun sync() {
        if (!::screen.isInitialized) return
        visible = resumed && hasWindowFocus() && !isFinishing
        if (!visible) game.pause()
        screen.refresh(visible)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putByteArray("flight",game.save())
        super.onSaveInstanceState(outState)
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); sync() }
    override fun onResume() { super.onResume(); resumed = true; sync() }
    override fun onPause() { resumed = false; sync(); super.onPause() }
    override fun onDestroy() { sound.close(); super.onDestroy() }
}
