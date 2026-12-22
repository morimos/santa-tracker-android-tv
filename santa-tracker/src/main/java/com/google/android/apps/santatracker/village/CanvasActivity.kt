/* Santa's Canvas, Copyright 2017 Google Inc. All rights reserved.
 * Native TV adaptation, Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlin.concurrent.thread

/** Keep artwork in memory across configuration changes. The model never retains a View. */
internal class CanvasSession : ViewModel() {
    lateinit var board: CanvasBoard
    var saving = false
    var onSave: ((PictureResult) -> Unit)? = null
    lateinit var draft: DrawingDraft
    fun open(activity: CanvasActivity, token: String?): CanvasBoard {
        if (!::board.isInitialized) {
            draft = DrawingDraft(activity.cacheDir.resolve("canvas-v1.draft"), PictureStore)
            val art = CanvasArt(activity.assets)
            val muted = activity.intent.getBooleanExtra("muted",true)
            fun newBoard() = CanvasBoard(art,CanvasGame(art.catalog,muted))
            board = draft.restore(token) { input ->
                newBoard().apply { restore(input) }
            } ?: newBoard()
        }
        return board
    }
    fun save(activity: CanvasActivity) {
        if (saving) return
        val image = Bitmap.createBitmap(1600,900,Bitmap.Config.ARGB_8888)
        board.render(Canvas(image),0f)
        val app = activity.applicationContext
        saving = true
        thread(name="CanvasExport") {
            val outcome = PictureStore.save(app, PicturePolicy.Export.SANTA_CANVAS) {
                check(image.compress(Bitmap.CompressFormat.JPEG, 93, it))
            }
            image.recycle()
            Handler(Looper.getMainLooper()).post {
                saving = false
                board.game.exportFinished(outcome)
                onSave?.invoke(outcome)
            }
        }
    }
}

class CanvasActivity : VillageScreen() {
    private lateinit var screen: CanvasView
    private lateinit var session: CanvasSession
    private lateinit var audio: CanvasSound
    private val board get() = session.board
    private val game get() = board.game
    private var foreground = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = ViewModelProvider(this)[CanvasSession::class.java]
        screen = CanvasView(this,session.open(this,savedInstanceState?.getString("drawing")))
        screen.saving = session.saving
        session.onSave = { result ->
            screen.saving = false
            pictureFeedback(result)
        }
        audio = CanvasSound(this)
        setContentView(screen)
        screen.requestFocus()
        onBackPressedDispatcher.addCallback(this,object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = handle(CanvasInput.BACK)
        })
    }

    private fun sync() {
        if (!::audio.isInitialized) return
        val active = foreground && hasWindowFocus() && !isFinishing
        if (!active && game.active) {
            game.stop()
            board.handle(CanvasEffect.STOP)
            screen.refresh()
        }
        screen.playing = active
        audio.enable(active && !game.muted)
    }
    override fun onResume() {
        super.onResume()
        session.draft.clear()
        foreground = true
        sync()
    }
    override fun onPause() {
        foreground = false
        sync()
        if (!isFinishing && !isChangingConfigurations) session.board.checkpoint(session.draft)
        super.onPause()
    }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("drawing", session.draft.token)
        super.onSaveInstanceState(outState)
    }
    override fun onWindowFocusChanged(focus: Boolean) { super.onWindowFocusChanged(focus); sync() }
    override fun onDestroy() {
        if (isFinishing) session.draft.clear()
        session.onSave = null
        audio.close()
        super.onDestroy()
    }
    private fun map(code: Int) = when (code) {
        KeyEvent.KEYCODE_DPAD_LEFT -> CanvasInput.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> CanvasInput.RIGHT
        KeyEvent.KEYCODE_DPAD_UP -> CanvasInput.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> CanvasInput.DOWN
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> CanvasInput.OK
        KeyEvent.KEYCODE_BUTTON_B -> CanvasInput.BACK
        KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_BUTTON_START -> CanvasInput.MENU
        else -> null
    }
    override fun onKeyDown(code: Int, event: KeyEvent): Boolean {
        val key = map(code) ?: return super.onKeyDown(code,event)
        if (!screen.playing || session.saving) return true
        val arrow = key.dx != 0 || key.dy != 0
        if (arrow && game.mode == CanvasMode.DRAW) {
            if (event.repeatCount == 0) {
                handle(key)
                screen.hold(key)
            }
        } else if (event.repeatCount == 0 || (arrow && event.repeatCount%3 == 0)) handle(key)
        return true
    }
    override fun onKeyUp(code: Int, event: KeyEvent): Boolean {
        val key = map(code) ?: return super.onKeyUp(code,event)
        screen.release(key)
        return true
    }
    private fun handle(key: CanvasInput) {
        if (!screen.playing || session.saving) return
        val effect = game.key(key)
        if (game.mode != CanvasMode.DRAW) screen.release()
        board.handle(effect)
        when (effect) {
            CanvasEffect.SAVE -> {
                screen.saving = true
                session.save(this)
            }
            CanvasEffect.SOUND -> sync()
            CanvasEffect.EXIT -> { finish(); return }
            else -> Unit
        }
        audio.cue(effect,board)
        screen.refresh()
    }
}
