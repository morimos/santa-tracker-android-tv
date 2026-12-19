/* Apache-2.0. Native adaptation of Santa Tracker Web elfmaker, © Google LLC.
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

class MakerActivity:ComponentActivity() {
    private lateinit var screen:MakerView
    private lateinit var audio:MakerSound
    private lateinit var model:MakerModel
    private var foreground=false
    private val prefs by lazy { getSharedPreferences("elfmaker",Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        screen=MakerView(this)
        model=screen.art.model
        model.restore(prefs.getString("elf",null))
        model.restoreFocus(savedInstanceState?.getInt("category")?:0,savedInstanceState?.getString("area"))
        audio=MakerSound(this)
        screen.muted=savedInstanceState?.getBoolean("muted") ?: intent.getBooleanExtra("muted",true)
        screen.selectionChanged()
        val bounds=windowManager.currentWindowMetrics.bounds
        val w=minOf(bounds.width(),bounds.height()*16/9)
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(screen,FrameLayout.LayoutParams(w,w*9/16,Gravity.CENTER))
        })
        onBackPressedDispatcher.addCallback(this,object:OnBackPressedCallback(true) {
            override fun handleOnBackPressed()=handle(MakerKey.BACK)
        })
    }

    override fun onSaveInstanceState(outState:Bundle) {
        outState.putInt("category",model.category)
        outState.putString("area",model.area.name)
        outState.putBoolean("muted",screen.muted)
        super.onSaveInstanceState(outState)
    }
    private fun refresh() {
        if(!::screen.isInitialized) return
        val active=foreground && hasWindowFocus()
        screen.playing=active
        audio.enable(active && !screen.muted)
    }
    override fun onWindowFocusChanged(hasFocus:Boolean) {super.onWindowFocusChanged(hasFocus);refresh()}
    override fun onResume() {super.onResume();foreground=true;refresh()}
    override fun onPause() {
        foreground=false
        refresh()
        prefs.edit().putString("elf",model.encode()).apply()
        super.onPause()
    }
    override fun onDestroy() {audio.close();super.onDestroy()}

    override fun onKeyDown(code:Int,event:KeyEvent):Boolean {
        val key=when(code) {
            KeyEvent.KEYCODE_DPAD_LEFT -> MakerKey.LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> MakerKey.RIGHT
            KeyEvent.KEYCODE_DPAD_UP -> MakerKey.UP
            KeyEvent.KEYCODE_DPAD_DOWN -> MakerKey.DOWN
            KeyEvent.KEYCODE_DPAD_CENTER,KeyEvent.KEYCODE_ENTER,KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_NUMPAD_ENTER,KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> MakerKey.OK
            KeyEvent.KEYCODE_BUTTON_B -> MakerKey.BACK
            KeyEvent.KEYCODE_MENU,KeyEvent.KEYCODE_BUTTON_START -> MakerKey.MENU
            else -> return super.onKeyDown(code,event)
        }
        if(event.repeatCount==0 || (key in MakerKey.LEFT..MakerKey.DOWN && event.repeatCount%3==0)) handle(key)
        return true
    }
    private fun handle(key:MakerKey) {
        if(screen.saving) return
        val action=model.press(key)
        when(action) {
            MakerAction.CAPTURE -> screen.capture()
            MakerAction.CLOSE -> screen.dismiss()
            MakerAction.SAVE -> screen.snapshot()?.let {save(it)}
            MakerAction.DANCE -> screen.art.moves.start()
            MakerAction.SOUND -> {screen.muted=!screen.muted;refresh()}
            MakerAction.EXIT -> {finish();return}
            else -> Unit
        }
        audio.cue(action)
        screen.selectionChanged()
    }

    /** Only an explicit confirmation publishes a local PNG. No camera or storage permission. */
    private fun save(photo:Bitmap) {
        screen.saving=true
        val resolver=applicationContext.contentResolver
        thread(name="Wichtelfoto") {
            val result=runCatching {
                val values=ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME,"Wichtel-"+System.currentTimeMillis()+".png")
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
                    screen.dismiss()
                    model.closePhoto()
                    screen.selectionChanged()
                }
                val text=if(result.isSuccess) "Foto in Bilder/Weihnachtsdorf gespeichert."
                    else "Speichern fehlgeschlagen. Prüfe den freien Speicher und versuche es erneut."
                Toast.makeText(this,text,Toast.LENGTH_LONG).show()
            }
        }
    }
}
