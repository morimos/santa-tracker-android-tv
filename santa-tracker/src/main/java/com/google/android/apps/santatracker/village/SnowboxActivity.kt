/* Google Santa Tracker Snowbox, Copyright 2020 Google LLC.
 * Native TV adaptation under Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.content.ContentValues
import android.graphics.Color
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.view.Choreographer
import android.view.Gravity
import android.view.KeyEvent
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlin.concurrent.thread

internal class SnowboxState : ViewModel() {
    var game: SnowboxGame? = null
}

class SnowboxActivity : VillageScreen(), Choreographer.FrameCallback {
    private lateinit var game: SnowboxGame
    private lateinit var sound: SnowboxSound
    private lateinit var renderer: SnowboxRenderer
    private lateinit var surface: GLSurfaceView
    private lateinit var hud: SnowboxHud
    private val clock by lazy { Choreographer.getInstance() }
    private var resumed = false
    private var active = false
    private var last = 0L
    private var carry = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val state = ViewModelProvider(this)[SnowboxState::class.java]
        game = state.game ?: SnowboxGame(intent.getBooleanExtra("muted",true)).also { state.game = it }
        if (game.mode == SnowboxMode.GIF) game.mode = SnowboxMode.TOOLS
        sound = SnowboxSound(this)
        game.sound = sound::play
        renderer = SnowboxRenderer(assets,SnowboxWorld(game))
        surface = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setEGLConfigChooser(8,8,8,0,16,0)
            preserveEGLContextOnPause = true
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
        }
        hud = SnowboxHud(this,game)
        val bounds = windowManager.currentWindowMetrics.bounds
        val w = minOf(bounds.width(),bounds.height()*16/9)
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(surface,FrameLayout.LayoutParams(w,w*9/16,Gravity.CENTER))
            addView(hud,FrameLayout.LayoutParams(w,w*9/16,Gravity.CENTER))
        })
        onBackPressedDispatcher.addCallback(this,object: OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = key(SnowboxKey.BACK)
        })
    }

    private fun refresh() {
        clock.removeFrameCallback(this)
        sound.sync(active && !game.paused && !game.muted)
        hud.invalidate()
        if (!active) return
        renderer.world = SnowboxWorld(game)
        surface.requestRender()
        if (game.moving && game.draft == null && !game.paused && game.mode != SnowboxMode.GIF)
            clock.postFrameCallback(this)
        else last = 0L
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
    override fun onDestroy() {
        renderer.capture = null
        game.sound = null
        sound.close()
        super.onDestroy()
    }

    private fun map(code: Int): SnowboxKey? = when (code) {
        KeyEvent.KEYCODE_DPAD_LEFT -> SnowboxKey.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> SnowboxKey.RIGHT
        KeyEvent.KEYCODE_DPAD_UP -> SnowboxKey.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> SnowboxKey.DOWN
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
        KeyEvent.KEYCODE_BUTTON_A -> SnowboxKey.OK
        KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_BUTTON_START,
        KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> SnowboxKey.MENU
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> SnowboxKey.BACK
        else -> null
    }
    override fun onKeyDown(code: Int,event: KeyEvent): Boolean {
        val key = map(code) ?: return super.onKeyDown(code,event)
        if (code == KeyEvent.KEYCODE_MEDIA_PLAY && !game.paused) return true
        if (code == KeyEvent.KEYCODE_MEDIA_PAUSE && game.paused) return true
        if (event.repeatCount == 0 || key.ordinal < SnowboxKey.OK.ordinal) key(key)
        return true
    }
    override fun onKeyUp(code: Int,event: KeyEvent) = map(code) != null || super.onKeyUp(code,event)

    private fun key(key: SnowboxKey) {
        if (!active || game.mode == SnowboxMode.GIF) return
        game.key(key)
        if (game.exit) { finish(); return }
        if (game.mode == SnowboxMode.GIF) capture()
        refresh()
    }

    /** Capture only the 3D view, without the TV controls or other Android windows. */
    private fun capture() {
        val gif = SnowboxGif()
        renderer.capture = { buffer ->
            if (buffer == null) {
                renderer.capture = null
                saved(false)
            } else if (gif.append(buffer)) {
                thread(name = "Snowbox GIF") { saved(runCatching { write(gif) }.isSuccess) }
            } else surface.requestRender()
        }
    }

    private fun saved(success: Boolean) = runOnUiThread {
        if (!isDestroyed && !isFinishing && game.mode == SnowboxMode.GIF) {
            game.mode = SnowboxMode.TOOLS
            game.message = if (success) "box_saved" else "save_error"
            if (success) sound.play(SnowboxCue.SAVED)
            refresh()
        }
    }

    private fun write(gif: SnowboxGif) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME,"Snowbox-"+System.currentTimeMillis()+".gif")
            put(MediaStore.Images.Media.MIME_TYPE,"image/gif")
            put(MediaStore.Images.Media.RELATIVE_PATH,Environment.DIRECTORY_PICTURES+"/Weihnachtsdorf")
            put(MediaStore.Images.Media.IS_PENDING,1)
        }
        val uri = checkNotNull(contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values))
        try {
            checkNotNull(contentResolver.openOutputStream(uri)).buffered().use(gif::write)
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING,0)
            check(contentResolver.update(uri,values,null,null)>0)
        } catch (e: Exception) {
            contentResolver.delete(uri,null,null)
            throw e
        }
    }
}
