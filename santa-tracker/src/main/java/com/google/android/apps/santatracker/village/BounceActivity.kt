/* Google Santa Tracker Present Bounce, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC. Native Android TV adaptation under Apache-2.0.
 * See assets/legal for original sources, licenses and modifications. */
package com.google.android.apps.santatracker.village

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import kotlin.math.min

class BounceActivity : VillageScreen() {
    private lateinit var game: BounceGame
    private lateinit var sound: BounceSound
    private lateinit var screen: BounceView
    private var resumed = false
    private var visible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val levels = assets.open("presentbounce/levels.txt").bufferedReader().use { BounceLevel.read(it) }
        game = BounceGame(levels,intent.getBooleanExtra("muted",true))
        savedInstanceState?.getByteArray("round")?.let(game::restore)
        sound = BounceSound(this)
        game.sound = sound::play
        screen = BounceView(this,game) { sound.sync(game,visible) }
        val area = windowManager.currentWindowMetrics.bounds
        val w = min(area.width(), area.height()*16/9)
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(screen,FrameLayout.LayoutParams(w,w*9/16,Gravity.CENTER))
        })
        watchRecords(Stop.PRESENT) {
            if (game.exit) return@watchRecords
            when (game.mode) {
                BounceMode.SELECT, BounceMode.MOVE, BounceMode.ROTATE -> playing()
                BounceMode.FINISHED -> finishRound(game.score)
                BounceMode.PAUSE, BounceMode.ACTIONS, BounceMode.NEXT -> Unit
            }
        }
        onBackPressedDispatcher.addCallback(this,object: OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = press(BounceKey.BACK,0)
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

    private fun map(code: Int): BounceKey? = when (code) {
        KeyEvent.KEYCODE_DPAD_LEFT -> BounceKey.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> BounceKey.RIGHT
        KeyEvent.KEYCODE_DPAD_UP -> BounceKey.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> BounceKey.DOWN
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
        KeyEvent.KEYCODE_BUTTON_A -> BounceKey.OK
        KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_BUTTON_START -> BounceKey.MENU
        KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> BounceKey.MENU
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> BounceKey.BACK
        else -> null
    }

    override fun onKeyDown(code: Int,event: KeyEvent): Boolean {
        val key = map(code) ?: return super.onKeyDown(code,event)
        if (code == KeyEvent.KEYCODE_MEDIA_PLAY && game.mode != BounceMode.PAUSE) return true
        if (code == KeyEvent.KEYCODE_MEDIA_PAUSE && game.mode == BounceMode.PAUSE) return true
        press(key,event.repeatCount)
        return true
    }

    override fun onKeyUp(code: Int,event: KeyEvent): Boolean =
        map(code) != null || super.onKeyUp(code,event)

    private fun press(key: BounceKey,repeat: Int) {
        if (!visible) return
        game.key(key,repeat)
        if (game.exit) finish() else sync()
    }
}
