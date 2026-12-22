/* SPDX-License-Identifier: Apache-2.0
 * Native TV adaptation of Google Santa Tracker Web, Copyright 2020 Google LLC.
 * The local export uses the TV photo workflow. See assets/legal/postcard-sources.json. */
package com.google.android.apps.santatracker.village

import android.graphics.Bitmap
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.OnBackPressedCallback
import kotlin.concurrent.thread

class PostcardStudioActivity : VillageScreen() {
    private lateinit var studio: PostcardStudio
    private lateinit var screen: PostcardStudioView
    private lateinit var sound: PostcardStudioSound
    private var resumed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        studio = PostcardStudio(
            savedInstanceState?.getBoolean("muted") ?: intent.getBooleanExtra("muted", true),
            savedInstanceState?.getInt("background") ?: 0,
            savedInstanceState?.getInt("character") ?: 0,
            savedInstanceState?.getBoolean("preview") ?: false
        )
        sound = PostcardStudioSound(this)
        screen = PostcardStudioView(this, studio)
        screen.setOnClickListener { handle(StudioKey.OK) }
        screen.setOnKeyListener { _, code, event ->
            val key = when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT -> StudioKey.LEFT
                KeyEvent.KEYCODE_DPAD_RIGHT -> StudioKey.RIGHT
                KeyEvent.KEYCODE_DPAD_UP -> StudioKey.UP
                KeyEvent.KEYCODE_DPAD_DOWN -> StudioKey.DOWN
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_A,
                KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> StudioKey.OK
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> StudioKey.BACK
                KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_BUTTON_START -> StudioKey.MENU
                else -> return@setOnKeyListener false
            }
            if (event.action == KeyEvent.ACTION_DOWN) handle(key, event.repeatCount != 0)
            true
        }
        setContentView(screen)
        screen.requestFocus()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = handle(StudioKey.BACK)
        })
    }

    private fun handle(key: StudioKey, repeated: Boolean = false) {
        if (!resumed || !hasWindowFocus() || isFinishing) return
        val now = SystemClock.uptimeMillis()
        when (studio.press(key, now, repeated)) {
            StudioAction.NONE -> return
            StudioAction.EXIT -> { finish(); return }
            StudioAction.MOVE -> {
                screen.move(key, now)
                sound.move(key, studio.character)
            }
            StudioAction.UPDATE -> if (studio.preview) sound.cancelVoice()
            StudioAction.AUDIO -> sync()
            StudioAction.SAVE -> save(screen.snapshot())
        }
        screen.refresh()
    }

    private fun save(card: Bitmap) {
        thread(name = "Postcard PNG") {
            val result = PictureStore.save(applicationContext, PicturePolicy.Export.SANTA_POSTCARD) {
                check(card.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            card.recycle()
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                studio.saved(result.stored)
                screen.refresh()
                pictureFeedback(result)
            }
        }
    }

    private fun sync() {
        if (!::screen.isInitialized) return
        val visible = resumed && hasWindowFocus() && !isFinishing
        if (!visible) screen.settle()
        sound.enable(visible && !studio.muted)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("background", studio.background)
        outState.putInt("character", studio.character)
        outState.putBoolean("preview", studio.preview)
        outState.putBoolean("muted", studio.muted)
        super.onSaveInstanceState(outState)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); sync() }
    override fun onResume() { super.onResume(); resumed = true; sync() }
    override fun onPause() { resumed = false; sync(); super.onPause() }
    override fun onDestroy() { sound.close(); super.onDestroy() }
}
