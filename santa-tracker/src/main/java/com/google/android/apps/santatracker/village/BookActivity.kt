/* Apache-2.0. Native adaptation of Santa Tracker Web storybook, © 2020 Google LLC.
 * Attribution and transformations are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback

class BookActivity:VillageScreen() {
    private lateinit var screen:BookView
    private lateinit var audio:BookSound
    private var resumed=false
    private val readingPress by lazy {
        RemoteOkPress(screen, { resumed && !isFinishing && screen.canHoldForHelp },
            { handle(BookKey.OK) }, { handle(BookKey.MENU) })
    }

    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        screen=BookView(this)
        audio=BookSound(this)
        screen.open(savedInstanceState?.getInt("page") ?: 1,
            savedInstanceState?.getBoolean("muted") ?: intent.getBooleanExtra("muted",true),
            savedInstanceState?.getBoolean("lullaby") ?: false)
        val area=windowManager.currentWindowMetrics.bounds
        val w=minOf(area.width(),area.height()*16/9)
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(screen,FrameLayout.LayoutParams(w,w*9/16,Gravity.CENTER))
        })
        onBackPressedDispatcher.addCallback(this,object:OnBackPressedCallback(true) {
            override fun handleOnBackPressed()=handle(BookKey.BACK)
        })
    }
    override fun onSaveInstanceState(outState:Bundle) {
        outState.putInt("page",screen.model.page)
        outState.putBoolean("muted",screen.model.muted)
        outState.putBoolean("lullaby",screen.model.lullaby)
        super.onSaveInstanceState(outState)
    }
    private fun sync() {
        if(!::screen.isInitialized) return
        val play=resumed && hasWindowFocus()
        if(screen.playing!=play) screen.playing=play
        audio.sync(play && !screen.model.muted,screen.model.lullaby)
    }
    override fun onWindowFocusChanged(hasFocus:Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if(!hasFocus && ::screen.isInitialized) readingPress.cancel()
        sync()
    }
    override fun onResume() {super.onResume();resumed=true;sync()}
    override fun onPause() {readingPress.cancel();resumed=false;sync();super.onPause()}
    override fun onDestroy() {screen.close();audio.close();super.onDestroy()}

    private fun map(code:Int)=when(code) {
        KeyEvent.KEYCODE_DPAD_LEFT -> BookKey.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> BookKey.RIGHT
        KeyEvent.KEYCODE_DPAD_UP -> BookKey.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> BookKey.DOWN
        KeyEvent.KEYCODE_DPAD_CENTER,KeyEvent.KEYCODE_ENTER,KeyEvent.KEYCODE_BUTTON_A,
        KeyEvent.KEYCODE_NUMPAD_ENTER,KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> BookKey.OK
        KeyEvent.KEYCODE_BUTTON_B -> BookKey.BACK
        KeyEvent.KEYCODE_MENU,KeyEvent.KEYCODE_BUTTON_START -> BookKey.MENU
        else -> null
    }
    override fun onKeyDown(code:Int,event:KeyEvent):Boolean {
        if(readingPress.repeat(event)) return true
        readingPress.cancel()
        val key=map(code) ?: return super.onKeyDown(code,event)
        if(key==BookKey.OK && code!=KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE && screen.canHoldForHelp) {
            if(event.repeatCount==0) readingPress.begin(event)
            return true
        }
        if(event.repeatCount==0 || (screen.model.mode==BookMode.SEEK && key.dx!=0 && event.repeatCount%3==0)) {
            handle(key)
        }
        return true
    }
    override fun onKeyUp(code:Int,event:KeyEvent):Boolean {
        if(readingPress.release(event)) return true
        val key=map(code) ?: return super.onKeyUp(code,event)
        screen.release(key)
        return true
    }
    private fun handle(key:BookKey) {
        readingPress.cancel()
        when(screen.press(key)) {
            BookEvent.EXIT -> finish()
            BookEvent.MOVE -> screen.hold(key)
            BookEvent.SOUND,BookEvent.TURN -> sync()
            else -> Unit
        }
    }
}
