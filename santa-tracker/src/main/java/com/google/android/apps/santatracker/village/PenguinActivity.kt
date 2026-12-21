/* Google Santa Tracker Penguin Dash, Copyright 2015 Google Inc. All rights reserved.
 * Native TV adaptation under Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.graphics.Color
import android.os.Bundle
import android.view.Choreographer
import android.view.Gravity
import android.view.KeyEvent
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

internal class PenguinState : ViewModel() {
    var game: PenguinGame? = null
}

class PenguinActivity : VillageScreen(), Choreographer.FrameCallback {
    private lateinit var game: PenguinGame
    private lateinit var sound: PenguinSound
    private lateinit var screen: PenguinView
    private val clock by lazy { Choreographer.getInstance() }
    private var resumed = false
    private var active = false
    private var last = 0L
    private var carry = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val state = ViewModelProvider(this)[PenguinState::class.java]
        game = state.game ?: run {
            val levels = PenguinLevel.read(assets.open("penguin/levels.txt"))
            PenguinGame.restore(savedInstanceState?.getByteArray("penguin"), levels)
                ?: PenguinGame(levels, intent.getBooleanExtra("muted",true))
        }.also { state.game = it }
        sound = PenguinSound(this)
        game.sound = sound::play
        screen = PenguinView(this,game)
        screen.tick = savedInstanceState?.getInt("animationTick") ?: 0
        val bounds = windowManager.currentWindowMetrics.bounds
        val w = minOf(bounds.width(),bounds.height()*16/9)
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(screen,FrameLayout.LayoutParams(w,w*9/16,Gravity.CENTER))
        })
        onBackPressedDispatcher.addCallback(this,object: OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = key(PenguinKey.BACK,true,0)
        })
        watchRecords(Stop.DASH) {
            when (game.phase) {
                PenguinPhase.PLAY, PenguinPhase.FALL, PenguinPhase.NEXT -> playing()
                PenguinPhase.RESULT -> if (!game.exit) finishRound(game.score, timeMs = game.timeMs)
                else -> Unit
            }
        }
    }

    private fun refresh() {
        clock.removeFrameCallback(this)
        sound.sync(game,active)
        screen.invalidate()
        if (active && game.phase != PenguinPhase.PAUSE) clock.postFrameCallback(this)
        else last = 0L
    }

    override fun doFrame(time: Long) {
        if (!active) return
        if (last != 0L) carry += (time-last).coerceIn(0L,100_000_000L)*60
        last = time
        while (carry >= 1_000_000_000L) {
            screen.tick++
            game.step()
            carry -= 1_000_000_000L
        }
        refresh()
    }

    private fun visibilityChanged() {
        if (!::game.isInitialized) return
        val now = resumed && hasWindowFocus() && !isFinishing
        if (active && !now) game.pause()
        active = now
        last = 0L
        refresh()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        visibilityChanged()
    }
    override fun onResume() {
        super.onResume()
        resumed = true
        visibilityChanged()
    }
    override fun onPause() {
        resumed = false
        visibilityChanged()
        super.onPause()
    }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putByteArray("penguin", game.save())
        outState.putInt("animationTick", screen.tick)
        super.onSaveInstanceState(outState)
    }
    override fun onDestroy() {
        game.sound = null
        sound.close()
        super.onDestroy()
    }

    private fun map(code: Int): PenguinKey? = when (code) {
        KeyEvent.KEYCODE_DPAD_LEFT -> PenguinKey.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> PenguinKey.RIGHT
        KeyEvent.KEYCODE_DPAD_UP -> PenguinKey.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> PenguinKey.DOWN
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
        KeyEvent.KEYCODE_BUTTON_A -> PenguinKey.OK
        KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_BUTTON_START,
        KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> PenguinKey.MENU
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> PenguinKey.BACK
        else -> null
    }
    override fun onKeyDown(code: Int,event: KeyEvent): Boolean {
        val key = map(code) ?: return super.onKeyDown(code,event)
        if (code == KeyEvent.KEYCODE_MEDIA_PLAY && game.phase != PenguinPhase.PAUSE) return true
        if (code == KeyEvent.KEYCODE_MEDIA_PAUSE && game.phase == PenguinPhase.PAUSE) return true
        key(key,true,event.repeatCount)
        return true
    }
    override fun onKeyUp(code: Int,event: KeyEvent): Boolean {
        val key = map(code) ?: return super.onKeyUp(code,event)
        key(key,false,0)
        return true
    }

    private fun key(key: PenguinKey,down: Boolean,repeat: Int) {
        if (!active) return
        game.key(key,down,repeat)
        if (game.exit) finish() else if (down && repeat == 0) refresh()
    }
}
