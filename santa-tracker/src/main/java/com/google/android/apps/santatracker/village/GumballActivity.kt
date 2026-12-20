/* Google Santa Tracker Gumball, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2019, 2020 Google LLC. Native Android TV adaptation under Apache-2.0.
 * See assets/legal for original sources, licenses and modifications. */
package com.google.android.apps.santatracker.village

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import kotlin.math.min

class GumballActivity : VillageScreen() {
    private lateinit var game: GumballGame
    private lateinit var sound: GumballSound
    private lateinit var screen: GumballView
    private var resumed = false
    private var visible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val levels = assets.open("gumball/levels.txt").bufferedReader().use { GumLevel.read(it) }
        game = GumballGame(levels,intent.getBooleanExtra("muted",true))
        savedInstanceState?.getByteArray("round")?.let(game::restore)
        sound = GumballSound(this)
        game.sound = sound::play
        screen = GumballView(this,game) { sound.sync(game,visible) }
        val area = windowManager.currentWindowMetrics.bounds
        val w = min(area.width(), area.height()*16/9)
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(screen,FrameLayout.LayoutParams(w,w*9/16,Gravity.CENTER))
        })
        watchRecords(Stop.GUMBALL) {
            if (game.exit) return@watchRecords
            when (game.mode) {
                GumMode.PLAY -> playing()
                GumMode.OVER -> finishRound(game.score)
                GumMode.PAUSED -> Unit
            }
        }
        onBackPressedDispatcher.addCallback(this,object: OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = press(GumKey.BACK,true)
        })
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putByteArray("round",game.save())
        super.onSaveInstanceState(outState)
    }

    private fun sync() {
        if (!::screen.isInitialized) return
        val active = resumed && hasWindowFocus() && !isFinishing
        if (visible && !active) game.pause()
        visible = active
        screen.refresh(active)
        sound.sync(game,active)
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); sync() }
    override fun onResume() { super.onResume(); resumed = true; sync() }
    override fun onPause() { resumed = false; sync(); super.onPause() }
    override fun onDestroy() { game.sound = null; sound.close(); super.onDestroy() }

    private fun map(code: Int): GumKey? = when (code) {
        KeyEvent.KEYCODE_DPAD_LEFT -> GumKey.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> GumKey.RIGHT
        KeyEvent.KEYCODE_DPAD_UP -> GumKey.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> GumKey.DOWN
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
        KeyEvent.KEYCODE_BUTTON_A -> GumKey.OK
        KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_BUTTON_START -> GumKey.MENU
        KeyEvent.KEYCODE_MEDIA_PLAY -> GumKey.PLAY
        KeyEvent.KEYCODE_MEDIA_PAUSE -> GumKey.PAUSE
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> GumKey.BACK
        else -> null
    }

    override fun onKeyDown(code: Int,event: KeyEvent): Boolean {
        val key = map(code) ?: return super.onKeyDown(code,event)
        if (event.repeatCount == 0) press(key,true)
        return true
    }

    override fun onKeyUp(code: Int,event: KeyEvent): Boolean {
        val key = map(code) ?: return super.onKeyUp(code,event)
        press(key,false)
        return true
    }

    private fun press(key: GumKey,down: Boolean) {
        if (down && !visible) return
        game.key(key,down)
        if (game.exit) finish() else sync()
    }
}
