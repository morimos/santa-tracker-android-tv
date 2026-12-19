/* Apache-2.0. Native adaptation of Santa Tracker Web santaselfie, © Google LLC.
 * Attribution and transformations are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.view.Gravity
import android.view.KeyEvent
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import kotlin.concurrent.thread

class SelfieActivity:ComponentActivity() {
    private val game get()=screen.game
    private lateinit var screen:SelfieView
    private lateinit var audio:SelfieSound
    private val prefs by lazy { getSharedPreferences("santaselfie",Context.MODE_PRIVATE) }
    private var foreground=false
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        screen=SelfieView(this)
        game.beard.restore(prefs.getString("beard",null))
        audio=SelfieSound(this)
        screen.muted=savedInstanceState?.getBoolean("muted") ?: intent.getBooleanExtra("muted",true)
        screen.syncSound={audio.sync(game)}
        val bounds=windowManager.currentWindowMetrics.bounds
        val w=minOf(bounds.width(),bounds.height()*16/9)
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(screen,FrameLayout.LayoutParams(w,w*9/16,Gravity.CENTER))
        })
        onBackPressedDispatcher.addCallback(this,object:OnBackPressedCallback(true) {
            override fun handleOnBackPressed()=handle(SelfieKey.BACK)
        })
    }
    private fun refresh() {
        if(!::screen.isInitialized) return
        val active=foreground && hasWindowFocus()
        screen.playing=active
        audio.enable(active && !screen.muted)
    }
    override fun onSaveInstanceState(outState:Bundle) {
        outState.putBoolean("muted",screen.muted)
        super.onSaveInstanceState(outState)
    }
    override fun onWindowFocusChanged(hasFocus:Boolean) {super.onWindowFocusChanged(hasFocus);refresh()}
    override fun onResume() {super.onResume();foreground=true;refresh()}
    override fun onPause() {
        foreground=false; refresh()
        prefs.edit().putString("beard",game.beard.encode()).apply()
        super.onPause()
    }
    override fun onDestroy() {audio.close();super.onDestroy()}

    private fun map(code:Int)=when(code) {
        KeyEvent.KEYCODE_DPAD_LEFT -> SelfieKey.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> SelfieKey.RIGHT
        KeyEvent.KEYCODE_DPAD_UP -> SelfieKey.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> SelfieKey.DOWN
        KeyEvent.KEYCODE_DPAD_CENTER,KeyEvent.KEYCODE_ENTER,KeyEvent.KEYCODE_BUTTON_A,
        KeyEvent.KEYCODE_NUMPAD_ENTER,KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> SelfieKey.OK
        KeyEvent.KEYCODE_BUTTON_B -> SelfieKey.BACK
        KeyEvent.KEYCODE_MENU,KeyEvent.KEYCODE_BUTTON_START -> SelfieKey.MENU
        else -> null
    }
    override fun onKeyDown(code:Int,event:KeyEvent):Boolean {
        val key=map(code) ?: return super.onKeyDown(code,event)
        if(screen.saving) return true
        val arrow=key.dx!=0 || key.dy!=0
        if(arrow && game.onFace) {
            if(event.repeatCount==0) { handle(key); screen.hold(key) }
        } else if(event.repeatCount==0 || (arrow && event.repeatCount%3==0)) handle(key)
        return true
    }
    override fun onKeyUp(code:Int,event:KeyEvent):Boolean {
        val key=map(code) ?: return super.onKeyUp(code,event)
        screen.release(key)
        return true
    }
    private fun handle(key:SelfieKey) {
        if(screen.saving) return
        screen.release()
        val action=game.press(key)
        when(action) {
            SelfieAction.SAVE -> screen.photo?.let { save(it) }
            SelfieAction.SOUND -> {screen.muted=!screen.muted;refresh()}
            SelfieAction.EXIT -> {finish();return}
            else -> Unit
        }
        audio.cue(action,game)
        screen.update(action)
    }
    /** Only an explicit confirmation publishes a local PNG. No camera or storage permission. */
    private fun save(photo:Bitmap) {
        screen.saving=true
        val resolver=applicationContext.contentResolver
        thread(name="Selfiefoto") {
            val result=runCatching {
                val values=ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME,"Weihnachtsmann-"+System.currentTimeMillis()+".png")
                    put(MediaStore.Images.Media.MIME_TYPE,"image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH,Environment.DIRECTORY_PICTURES+"/Weihnachtsdorf")
                    put(MediaStore.Images.Media.IS_PENDING,1)
                }
                val uri=checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values))
                try {
                    checkNotNull(resolver.openOutputStream(uri)).use { check(photo.compress(Bitmap.CompressFormat.PNG,100,it)) }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING,0)
                    check(resolver.update(uri,values,null,null)>0)
                } catch(e:Exception) {
                    resolver.delete(uri,null,null)
                    throw e
                }
            }
            runOnUiThread {
                if(isDestroyed || isFinishing) return@runOnUiThread
                screen.saving=false
                if(result.isSuccess) {
                    game.closeDialog()
                    screen.update(SelfieAction.CLOSE)
                }
                val text=if(result.isSuccess) "Foto in Bilder/Weihnachtsdorf gespeichert."
                    else "Speichern fehlgeschlagen. Prüfe den freien Speicher und versuche es erneut."
                Toast.makeText(this,text,Toast.LENGTH_LONG).show()
            }
        }
    }
}
