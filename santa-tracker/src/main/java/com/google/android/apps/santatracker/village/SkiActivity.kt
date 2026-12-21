/* Google Santa Tracker Elf Ski, Copyright 2017 Google Inc. All rights reserved.
 * Native TV adaptation under Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.graphics.Color
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.Choreographer
import android.view.Gravity
import android.view.KeyEvent
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

internal class SkiState : ViewModel() {
    var game: SkiGame? = null
}

class SkiActivity : VillageScreen(), Choreographer.FrameCallback {
    private lateinit var game: SkiGame
    private lateinit var sound: SkiSound
    private lateinit var renderer: SkiRenderer
    private lateinit var surface: GLSurfaceView
    private lateinit var hud: SkiHud
    private val clock by lazy { Choreographer.getInstance() }
    private var resumed = false
    private var active = false
    private var last = 0L
    private var carry = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val state = ViewModelProvider(this)[SkiState::class.java]
        game = state.game ?: run {
            val noise = SkiNoise(assets.open("ski/noise.bin").use { it.readBytes() })
            SkiGame.restore(savedInstanceState?.getByteArray("ski"), noise)
                ?: SkiGame(noise,intent.getBooleanExtra("muted",true))
        }.also { state.game = it }
        sound = SkiSound(this)
        game.sound = sound::play
        renderer = SkiRenderer(assets,SkiFrame(game))
        surface = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setEGLConfigChooser(8,8,8,0,16,0)
            preserveEGLContextOnPause = true
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
        }
        hud = SkiHud(this,game)
        val bounds = windowManager.currentWindowMetrics.bounds
        val w = minOf(bounds.width(),bounds.height()*16/9)
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(surface,FrameLayout.LayoutParams(w,w*9/16,Gravity.CENTER))
            addView(hud,FrameLayout.LayoutParams(w,w*9/16,Gravity.CENTER))
        })
        watchRecords(Stop.SKI) {
            if (game.exit) return@watchRecords
            when (game.phase) {
                SkiPhase.READY, SkiPhase.RUN -> playing()
                SkiPhase.RESULT -> finishRound(game.score)
                SkiPhase.PAUSE, SkiPhase.CRASH -> Unit
            }
        }
        hud.requestFocus()
        onBackPressedDispatcher.addCallback(this,object: OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = key(SkiKey.BACK,true,0)
        })
    }

    private fun refresh() {
        clock.removeFrameCallback(this)
        sound.sync(game,active)
        hud.refresh()
        if (active && (game.phase == SkiPhase.RUN || game.phase == SkiPhase.CRASH)) {
            renderer.scene = SkiFrame(game)
            surface.requestRender()
            clock.postFrameCallback(this)
        } else last = 0L
    }
    override fun doFrame(time: Long) {
        if (!active) return
        if (last != 0L) carry += (time-last).coerceIn(0L,100_000_000L)*60
        last = time
        while (carry >= 1_000_000_000L) {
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
        surface.onResume()
        resumed = true
        visibilityChanged()
    }
    override fun onPause() {
        resumed = false
        visibilityChanged()
        surface.onPause()
        super.onPause()
    }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putByteArray("ski", game.save())
        super.onSaveInstanceState(outState)
    }
    override fun onDestroy() {
        game.sound = null
        sound.close()
        super.onDestroy()
    }

    private fun map(code: Int): SkiKey? = when (code) {
        KeyEvent.KEYCODE_DPAD_LEFT -> SkiKey.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> SkiKey.RIGHT
        KeyEvent.KEYCODE_DPAD_UP -> SkiKey.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> SkiKey.DOWN
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
        KeyEvent.KEYCODE_BUTTON_A -> SkiKey.OK
        KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_BUTTON_START,
        KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> SkiKey.MENU
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> SkiKey.BACK
        else -> null
    }
    override fun onKeyDown(code: Int,event: KeyEvent): Boolean {
        val key = map(code) ?: return super.onKeyDown(code,event)
        if (code == KeyEvent.KEYCODE_MEDIA_PLAY && game.phase != SkiPhase.PAUSE) return true
        if (code == KeyEvent.KEYCODE_MEDIA_PAUSE && game.phase == SkiPhase.PAUSE) return true
        key(key,true,event.repeatCount)
        return true
    }
    override fun onKeyUp(code: Int,event: KeyEvent): Boolean {
        val key = map(code) ?: return super.onKeyUp(code,event)
        key(key,false,0)
        return true
    }

    private fun key(key: SkiKey,down: Boolean,repeat: Int) {
        if (!active) return
        game.key(key,down,repeat)
        if (game.exit) finish() else if (down && repeat == 0) refresh()
    }
}
