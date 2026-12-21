/* Google Santa Tracker Snowball Storm, Copyright 2020 Google LLC.
 * Native Android TV adaptation under Apache-2.0.
 * See assets/legal for original sources, licenses and modifications. */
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

/** The match survives a surface or activity recreation without keeping a Context. */
internal class SnowState : ViewModel() {
    var game: SnowGame? = null
}

class SnowActivity : VillageScreen(), Choreographer.FrameCallback {
    private lateinit var game: SnowGame
    private lateinit var sound: SnowSound
    private lateinit var hud: SnowHud
    private lateinit var surface: GLSurfaceView
    private val clock by lazy { Choreographer.getInstance() }
    private var resumed = false
    private var active = false
    private var last = 0L
    private var carry = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val state = ViewModelProvider(this)[SnowState::class.java]
        game = state.game ?: run {
            val rules = assets.open("snowball/modes.txt").bufferedReader().use { SnowRules.read(it.readLines()) }
            SnowGame.restore(savedInstanceState?.getByteArray("snow"), rules)
                ?: SnowGame(rules, intent.getBooleanExtra("muted",true),
                    initialMode = intent.getIntExtra(RecordGallery.EXTRA_VARIANT, 0))
        }.also { state.game = it }
        sound = SnowSound(this)
        game.sound = sound::play
        surface = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setEGLConfigChooser(8,8,8,0,16,0)
            preserveEGLContextOnPause = true
            setRenderer(SnowRenderer(assets,game))
            renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
        }
        hud = SnowHud(this,game)
        val bounds = windowManager.currentWindowMetrics.bounds
        val w = minOf(bounds.width(),bounds.height()*16/9)
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(surface,FrameLayout.LayoutParams(w,w*9/16,Gravity.CENTER))
            addView(hud,FrameLayout.LayoutParams(w,w*9/16,Gravity.CENTER))
        })
        onBackPressedDispatcher.addCallback(this,object: OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = key(SnowKey.BACK,true,0)
        })
        watchRecords(Stop.SNOWBALL) {
            when (game.mode) {
                SnowMode.INTRO, SnowMode.PLAY -> playing(game.index)
                SnowMode.WON, SnowMode.LOST -> if (!game.exit) {
                    game.match?.let { finishRound(it.score, game.index) }
                }
                else -> Unit
            }
        }
    }

    private fun refresh() {
        clock.removeFrameCallback(this)
        sound.sync(game,active)
        hud.invalidate()
        if (!active) return
        if (game.mode != SnowMode.SELECT && game.mode != SnowMode.INTRO) surface.requestRender()
        if (game.mode == SnowMode.PLAY || game.mode == SnowMode.SELECT || game.mode == SnowMode.INTRO)
            clock.postFrameCallback(this)
    }

    override fun doFrame(time: Long) {
        if (!active) return
        if (last != 0L) carry += (time-last).coerceIn(0L,100_000_000L)*60
        last = time
        val previous = game.mode
        synchronized(game) {
            while (carry >= 1_000_000_000L) {
                game.step()
                carry -= 1_000_000_000L
            }
        }
        if (previous != game.mode) sound.sync(game,active)
        hud.invalidate()
        if (previous == SnowMode.PLAY || game.mode == SnowMode.PLAY) surface.requestRender()
        if (game.mode != SnowMode.LOST && game.mode != SnowMode.WON) clock.postFrameCallback(this)
    }

    private fun visibilityChanged() {
        if (!::game.isInitialized) return
        val now = resumed && hasWindowFocus() && !isFinishing
        if (active && !now) synchronized(game) { game.pause() }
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
        outState.putByteArray("snow", synchronized(game) { game.save() })
        super.onSaveInstanceState(outState)
    }
    override fun onDestroy() {
        game.sound = null
        sound.close()
        super.onDestroy()
    }

    private fun map(code: Int): SnowKey? = when (code) {
        KeyEvent.KEYCODE_DPAD_LEFT -> SnowKey.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> SnowKey.RIGHT
        KeyEvent.KEYCODE_DPAD_UP -> SnowKey.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> SnowKey.DOWN
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
        KeyEvent.KEYCODE_BUTTON_A -> SnowKey.OK
        KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_BUTTON_START,
        KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> SnowKey.MENU
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> SnowKey.BACK
        else -> null
    }

    override fun onKeyDown(code: Int,event: KeyEvent): Boolean {
        val key = map(code) ?: return super.onKeyDown(code,event)
        if (code == KeyEvent.KEYCODE_MEDIA_PLAY && game.mode != SnowMode.PAUSE) return true
        if (code == KeyEvent.KEYCODE_MEDIA_PAUSE && game.mode == SnowMode.PAUSE) return true
        key(key,true,event.repeatCount)
        return true
    }

    override fun onKeyUp(code: Int,event: KeyEvent): Boolean {
        val key = map(code) ?: return super.onKeyUp(code,event)
        key(key,false,0)
        return true
    }

    private fun key(key: SnowKey, down: Boolean, repeat: Int) {
        if (!active) return
        val previous = game.mode
        synchronized(game) { game.key(key,down,repeat) }
        if (previous != game.mode) last = 0L
        if (game.exit) finish() else if (down && repeat == 0) refresh()
    }
}
