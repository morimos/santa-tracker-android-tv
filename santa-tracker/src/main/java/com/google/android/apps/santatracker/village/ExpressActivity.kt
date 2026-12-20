/* Google Santa Tracker Elf Express, Copyright 2020 Google LLC.
 * Native Android TV adaptation under Apache-2.0.
 * See assets/legal for original sources, licenses and modifications. */
package com.google.android.apps.santatracker.village

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import kotlin.math.min

class ExpressActivity : VillageScreen() {
    private lateinit var game: ExpressGame
    private lateinit var sound: ExpressSound
    private lateinit var screen: ExpressView
    private var resumed = false
    private var visible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val levels = assets.open("elfexpress/waves.txt").bufferedReader().use { ExpressWave.read(it) }
        game = ExpressGame(levels,intent.getBooleanExtra("muted",true))
        savedInstanceState?.getByteArray("round")?.let(game::restore)
        sound = ExpressSound(this)
        game.sound = sound::play
        screen = ExpressView(this,game) { sound.sync(game,visible) }
        val area = windowManager.currentWindowMetrics.bounds
        val w = min(area.width(), area.height()*16/9)
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(screen,FrameLayout.LayoutParams(w,w*9/16,Gravity.CENTER))
        })
        watchRecords(Stop.EXPRESS) {
            if (game.exit) return@watchRecords
            when (game.mode) {
                ExpressMode.SELECT, ExpressMode.PLAY -> playing()
                ExpressMode.WON, ExpressMode.LOST -> finishRound(game.score)
                else -> Unit
            }
        }
        onBackPressedDispatcher.addCallback(this,object: OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = press(ExpressKey.BACK,0)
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

    private fun map(code: Int): ExpressKey? = when (code) {
        KeyEvent.KEYCODE_DPAD_LEFT -> ExpressKey.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> ExpressKey.RIGHT
        KeyEvent.KEYCODE_DPAD_UP -> ExpressKey.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> ExpressKey.DOWN
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
        KeyEvent.KEYCODE_BUTTON_A -> ExpressKey.OK
        KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_BUTTON_START -> ExpressKey.MENU
        KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> ExpressKey.MENU
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> ExpressKey.BACK
        else -> null
    }

    override fun onKeyDown(code: Int,event: KeyEvent): Boolean {
        val key = map(code) ?: return super.onKeyDown(code,event)
        if (code == KeyEvent.KEYCODE_MEDIA_PLAY && game.mode != ExpressMode.PAUSE) return true
        if (code == KeyEvent.KEYCODE_MEDIA_PAUSE && game.mode == ExpressMode.PAUSE) return true
        press(key,event.repeatCount)
        return true
    }

    override fun onKeyUp(code: Int,event: KeyEvent): Boolean =
        map(code) != null || super.onKeyUp(code,event)

    private fun press(key: ExpressKey,repeat: Int) {
        if (!visible) return
        game.key(key,repeat)
        if (game.exit) finish() else sync()
    }
}
