/* Copyright 2015 Google Inc. All rights reserved. Copyright 2020 Google LLC.
 * Apache-2.0. Native TV adaptation of Season of Giving. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.*
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.google.android.apps.santatracker.R
import kotlin.concurrent.thread

/** Keep session drawings during configuration changes. Only an explicit save
 * creates a local file. No network, external apps or storage permissions. */
internal class GivingSession : ViewModel() {
    lateinit var board: GivingBoard
    var saving = false
        private set
    var result: ((Boolean) -> Unit)? = null
    fun open(activity: GivingActivity): GivingBoard {
        if (!::board.isInitialized) board = GivingBoard(activity.assets,activity.intent.getBooleanExtra("muted",true))
        return board
    }
    fun save(context: Context) {
        if (saving) return
        val image = board.capture()
        val resolver = context.applicationContext.contentResolver
        saving = true
        thread(name="GivingExport") {
            val success = runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME,"Ornament-"+System.currentTimeMillis()+".png")
                    put(MediaStore.Images.Media.MIME_TYPE,"image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH,Environment.DIRECTORY_PICTURES+"/Weihnachtsdorf")
                    put(MediaStore.Images.Media.IS_PENDING,1)
                }
                val uri = checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values))
                try {
                    checkNotNull(resolver.openOutputStream(uri)).use {
                        check(image.compress(Bitmap.CompressFormat.PNG,100,it))
                    }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING,0)
                    check(resolver.update(uri,values,null,null)>0)
                } catch (error: Exception) {
                    resolver.delete(uri,null,null)
                    throw error
                }
            }.isSuccess
            image.recycle()
            Handler(Looper.getMainLooper()).post {
                saving = false
                if (success) board.game.saved()
                result?.invoke(success)
            }
        }
    }
}

class GivingActivity : VillageScreen() {
    private lateinit var screen: GivingView
    private lateinit var session: GivingSession
    private lateinit var audio: GivingAudio
    private val game get() = session.board.game
    private var resumed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = ViewModelProvider(this)[GivingSession::class.java]
        screen = GivingView(this,session.open(this))
        screen.saving = session.saving
        session.result = { ok ->
            screen.saving = false
            Toast.makeText(this,ui[if (ok) "saved" else "save_error"],Toast.LENGTH_LONG).show()
        }
        audio = GivingAudio(this)
        setContentView(screen)
        screen.requestFocus()
        onBackPressedDispatcher.addCallback(this,object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = handle(GivingInput.BACK)
        })
    }

    private fun sync() {
        if (!::audio.isInitialized) return
        val on = resumed && hasWindowFocus() && !isFinishing
        if (!on) session.board.stop()
        screen.active = on
        audio.enable(on && !game.muted)
    }
    override fun onResume() { super.onResume(); resumed = true; sync() }
    override fun onPause() { resumed = false; sync(); super.onPause() }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); sync() }
    override fun onDestroy() {
        session.result = null
        audio.close()
        super.onDestroy()
    }
    private fun map(code: Int) = when (code) {
        KeyEvent.KEYCODE_DPAD_LEFT -> GivingInput.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> GivingInput.RIGHT
        KeyEvent.KEYCODE_DPAD_UP -> GivingInput.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> GivingInput.DOWN
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_A,
        KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> GivingInput.OK
        KeyEvent.KEYCODE_BUTTON_B -> GivingInput.BACK
        KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_BUTTON_START -> GivingInput.MENU
        else -> null
    }
    override fun onKeyDown(code: Int,event: KeyEvent): Boolean {
        val key = map(code) ?: return super.onKeyDown(code,event)
        if (!screen.active || session.saving) return true
        val arrow = key.dx != 0 || key.dy != 0
        if (arrow && game.mode == GivingMode.DRAW) {
            if (event.repeatCount == 0) { handle(key); screen.hold(key) }
        } else if (event.repeatCount == 0 || (arrow && event.repeatCount%3 == 0)) handle(key)
        return true
    }
    override fun onKeyUp(code: Int,event: KeyEvent): Boolean {
        val key = map(code) ?: return super.onKeyUp(code,event)
        screen.release(key)
        return true
    }
    private fun handle(key: GivingInput) {
        if (!screen.active || session.saving) return
        val effect = session.board.key(key)
        if (game.mode != GivingMode.DRAW) screen.release()
        when (effect) {
            GivingEffect.SAVE -> { screen.saving = true; session.save(this) }
            GivingEffect.SOUND -> sync()
            GivingEffect.EXIT -> { finish(); return }
            else -> Unit
        }
        audio.cue(effect,game)
        screen.update(effect,key)
    }
}

private class GivingAudio(context: Context) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attrs).setMaxStreams(4).build()
    private val crayon = pool.load(app,R.raw.giving_crayon,1)
    private val eraser = pool.load(app,R.raw.giving_eraser,1)
    private val size = pool.load(app,R.raw.giving_size,1)
    private val click = pool.load(app,R.raw.selfie_click,1)
    private var loop = 0
    private var enabled = false
    private var focused = false
    private var music: MediaPlayer? = null
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attrs).setOnAudioFocusChangeListener {
            if (enabled) play(it == AudioManager.AUDIOFOCUS_GAIN)
        }.build()
    fun enable(on: Boolean) {
        if (enabled == on) return
        enabled = on
        if (on) play(manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        else { play(false); manager.abandonAudioFocusRequest(request) }
    }
    private fun play(on: Boolean) {
        focused = on
        if (on) {
            if (music == null) music = MediaPlayer.create(app,R.raw.maker_music,attrs,0)?.apply {
                setVolume(.24f,.24f)
                isLooping = true
            }
            music?.start()
        } else {
            music?.pause()
            if (loop != 0) pool.stop(loop)
            loop = 0
            pool.autoPause()
        }
    }
    fun cue(effect: GivingEffect, game: GivingGame) {
        if (!focused) return
        if (loop != 0 && !game.drawing) {
            pool.stop(loop)
            loop = 0
        }
        if (game.drawing && loop == 0) {
            loop = pool.play(if (game.erasing) eraser else crayon,.38f,.38f,2,-1,1f)
        }
        when (effect) {
            GivingEffect.MOVE, GivingEffect.STOP, GivingEffect.START, GivingEffect.SCROLL -> Unit
            GivingEffect.SIZE -> pool.play(size,.52f,.52f,1,0,1f)
            else -> pool.play(click,.52f,.52f,1,0,1f)
        }
    }
    override fun close() {
        enable(false)
        music?.release()
        pool.release()
    }
}
