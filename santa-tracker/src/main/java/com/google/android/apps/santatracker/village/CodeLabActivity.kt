/* Google Santa Tracker Code Lab, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC. Native Android TV adaptation under Apache-2.0.
 * See assets/legal for the upstream files and changes. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.graphics.Color
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.SoundPool
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import com.google.android.apps.santatracker.R

class CodeLabActivity : ComponentActivity() {
    private lateinit var screen:CodeLabView
    private lateinit var game:CodeLabGame
    private lateinit var audio:CodeLabAudio
    private var resumed=false

    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        val levels=assets.open("codelab/levels.txt").bufferedReader().use { CodeMaze.read(it) }
        game=CodeLabGame(levels,savedInstanceState?.getBoolean("mute") ?: intent.getBooleanExtra("muted",true))
        savedInstanceState?.let {
            game.restore(it.getInt("level"),it.getIntArray("parts")!!,it.getString("program")!!,
                it.getInt("row"),it.getChar("facing"),it.getBoolean("result"))
        }
        audio=CodeLabAudio(this)
        game.sound=audio::play
        screen=CodeLabView(this,game)
        val area=windowManager.currentWindowMetrics.bounds
        val w=minOf(area.width(),area.height()*16/9)
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(screen,FrameLayout.LayoutParams(w,w*9/16,Gravity.CENTER))
        })
        onBackPressedDispatcher.addCallback(this,object:OnBackPressedCallback(true) {
            override fun handleOnBackPressed()=press(LabKey.BACK)
        })
    }

    override fun onSaveInstanceState(outState:Bundle) {
        outState.putInt("level",game.level)
        outState.putIntArray("parts",game.pieces)
        outState.putString("program",game.savedProgram())
        outState.putInt("row",game.row)
        outState.putChar("facing",game.initialFacing)
        outState.putBoolean("result",game.mode==LabMode.RESULT)
        outState.putBoolean("mute",game.muted)
        super.onSaveInstanceState(outState)
    }
    private fun sync() {
        if(!::screen.isInitialized) return
        val visible=resumed && hasWindowFocus() && !isFinishing
        screen.playing(visible)
        audio.enable(visible && !game.muted)
    }
    override fun onWindowFocusChanged(hasFocus:Boolean) { super.onWindowFocusChanged(hasFocus); sync() }
    override fun onResume() { super.onResume(); resumed=true; sync() }
    override fun onPause() { resumed=false; sync(); super.onPause() }
    override fun onDestroy() { game.sound=null; audio.close(); super.onDestroy() }

    private fun map(code:Int)=when(code) {
        KeyEvent.KEYCODE_DPAD_LEFT -> LabKey.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> LabKey.RIGHT
        KeyEvent.KEYCODE_DPAD_UP -> LabKey.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> LabKey.DOWN
        KeyEvent.KEYCODE_DPAD_CENTER,KeyEvent.KEYCODE_ENTER,KeyEvent.KEYCODE_NUMPAD_ENTER,
        KeyEvent.KEYCODE_BUTTON_A -> LabKey.OK
        KeyEvent.KEYCODE_MENU,KeyEvent.KEYCODE_BUTTON_START -> LabKey.MENU
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,KeyEvent.KEYCODE_MEDIA_PLAY -> LabKey.PLAY
        KeyEvent.KEYCODE_BUTTON_B,KeyEvent.KEYCODE_ESCAPE -> LabKey.BACK
        else -> null
    }
    override fun onKeyDown(code:Int,event:KeyEvent):Boolean {
        val key=map(code) ?: return super.onKeyDown(code,event)
        if(event.repeatCount==0 || ((key.dx!=0 || key.dy!=0) && event.repeatCount%4==0)) press(key)
        return true
    }
    override fun onKeyUp(code:Int,event:KeyEvent):Boolean =
        map(code)!=null || super.onKeyUp(code,event)

    private fun press(key:LabKey) {
        val running=game.mode==LabMode.RUN
        val wasMuted=game.muted
        game.key(key)
        if(running && game.mode==LabMode.RUN) return
        if(running && game.mode!=LabMode.RUN) audio.stopWalk()
        if(game.exit) { finish(); return }
        sync()
        if(wasMuted && !game.muted) audio.play(LabSound.CONNECT)
        screen.changed()
    }
}

private class CodeLabAudio(context:Context):AutoCloseable {
    private val manager=context.getSystemService(AudioManager::class.java)
    private val attrs=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    private val pool=SoundPool.Builder().setAudioAttributes(attrs).setMaxStreams(5).build()
    private val samples=mapOf(
        LabSound.START to R.raw.village_tap, LabSound.PICKUP to R.raw.code_pickup,
        LabSound.PLACE to R.raw.code_place, LabSound.CONNECT to R.raw.code_connect,
        LabSound.TRASH to R.raw.code_trash, LabSound.WALK to R.raw.code_walk,
        LabSound.HUH to R.raw.code_huh, LabSound.SUCCESS to R.raw.code_success,
        LabSound.FAIL to R.raw.code_fail
    ).mapValues { pool.load(context,it.value,1) }
    private var enabled=false
    private var focused=false
    private var walk=0
    private val request=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attrs).setOnAudioFocusChangeListener { change ->
            if(enabled) {
                focused=change==AudioManager.AUDIOFOCUS_GAIN
                if(!focused) { stopWalk(); pool.autoPause() }
            }
        }.build()

    fun enable(value:Boolean) {
        if(value==enabled) return
        enabled=value
        if(value) focused=manager.requestAudioFocus(request)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        else {
            focused=false
            stopWalk()
            pool.autoPause()
            manager.abandonAudioFocusRequest(request)
        }
    }
    fun play(cue:LabSound) {
        if(cue==LabSound.STOP_WALK) { stopWalk(); return }
        if(!enabled || !focused) return
        if(cue!=LabSound.WALK) stopWalk() else if(walk!=0) return
        val sample=samples.getValue(if(cue==LabSound.JUMP) LabSound.SUCCESS else cue)
        val stream=pool.play(sample,.48f,.48f,1,if(cue==LabSound.WALK) -1 else 0,1f)
        if(cue==LabSound.WALK) walk=stream
    }
    fun stopWalk() {
        if(walk!=0) pool.stop(walk)
        walk=0
    }
    override fun close() { enable(false); pool.release() }
}
