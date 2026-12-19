/* Apache-2.0. Adapted from Google Santa Tracker Web, static/scenes/translations.
 * Copyright 2015 Google Inc. All rights reserved. Copyright 2020 Google LLC. */
package com.google.android.apps.santatracker.village

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.OnBackPressedCallback

class TranslationsActivity : VillageScreen() {
    private lateinit var screen: TranslationsView
    private lateinit var sound: TranslationsSound
    private var resumed = false
    private var lastKeyTime = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val saved = savedInstanceState?.let {
            TranslationState(it.getString("source") ?: "en", it.getString("target") ?: "elvish",
                it.getInt("phrase"), TranslationFocus.valueOf(it.getString("focus") ?: "PLAY"),
                it.getInt("cursor", -1))
        }
        val table = PhraseTable.read(assets.open("translations/phrases.tsv"))
        screen = TranslationsView(this, TranslationsModel(table, ui.tag, saved))
        sound = TranslationsSound(this, intent.getBooleanExtra("muted", true), screen::reading)
        screen.isSoundEffectsEnabled = false
        screen.setOnClickListener { handle(TranslationKey.OK) }
        screen.setOnKeyListener { _, code, event ->
            val key = when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT -> TranslationKey.LEFT
                KeyEvent.KEYCODE_DPAD_RIGHT -> TranslationKey.RIGHT
                KeyEvent.KEYCODE_DPAD_UP -> TranslationKey.UP
                KeyEvent.KEYCODE_DPAD_DOWN -> TranslationKey.DOWN
                KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> TranslationKey.OK
                KeyEvent.KEYCODE_BUTTON_B -> TranslationKey.BACK
                else -> return@setOnKeyListener false
            }
            if (event.action == KeyEvent.ACTION_DOWN) {
                val delay = if (screen.model.choosing) 125L else 500L
                val repeat = key != TranslationKey.OK && key != TranslationKey.BACK &&
                    event.eventTime - lastKeyTime >= delay
                if (event.repeatCount == 0 || repeat) {
                    lastKeyTime = event.eventTime
                    handle(key)
                }
            }
            true
        }
        setContentView(screen)
        screen.requestFocus()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = handle(TranslationKey.BACK)
        })
    }

    private fun handle(key: TranslationKey) {
        if (isFinishing) return
        sound.cancel()
        when (screen.press(key)) {
            TranslationAction.EXIT -> finish()
            TranslationAction.LISTEN -> with(screen.model) {
                sound.listen(phrase, target, table.text(phrase, target))
            }
            TranslationAction.UPDATE -> Unit
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        with(screen.model.state()) {
            outState.putString("source", source)
            outState.putString("target", target)
            outState.putInt("phrase", phrase)
            outState.putString("focus", focus.name)
            outState.putInt("cursor", cursor)
        }
        super.onSaveInstanceState(outState)
    }

    private fun sync() {
        if (!::sound.isInitialized) return
        val visible = resumed && hasWindowFocus()
        screen.visible(visible)
        sound.enable(visible)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        sync()
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        sync()
    }

    override fun onPause() {
        resumed = false
        sync()
        super.onPause()
    }

    override fun onDestroy() {
        sound.close()
        super.onDestroy()
    }
}
