/* Apache-2.0. Native adaptation of Santa Tracker Web railroad, © Google LLC.
 * Attribution and transformations are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.graphics.*
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.*
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import com.google.android.apps.santatracker.R
import kotlin.math.*

/** Same launch and exit path for the village recommendation, menu and Play. */
class RailroadActivity:VillageScreen(),Choreographer.FrameCallback {
    private lateinit var screen:GLSurfaceView
    private lateinit var renderer:RailRenderer
    private lateinit var hud:RailHud
    private lateinit var sound:RailSound
    private var foreground=false
    private var previous=0L
    private var failed=false

    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        sound=RailSound(this)
        hud=RailHud(this)
        renderer=RailRenderer(assets,intent.getBooleanExtra("muted",true),
            savedInstanceState?.getByteArray("railroad"),{ state ->
            hud.post {
                if(!isFinishing && !isDestroyed) {
                    hud.display(state)
                    sound.sync(state,foreground && hasWindowFocus())
                    window.decorView.keepScreenOn=state.mode==RailMode.PLAY
                }
            }
        }, { hud.post { finish() } }, { hud.post { failed=true; hud.error() } })
        screen=GLSurfaceView(this).apply {
            setEGLContextClientVersion(3)
            setEGLConfigChooser(8,8,8,0,24,0)
            preserveEGLContextOnPause=true
            setRenderer(renderer)
            renderMode=GLSurfaceView.RENDERMODE_WHEN_DIRTY
            holder.setFixedSize(1280,720)
        }
        val bounds=windowManager.currentWindowMetrics.bounds
        val w=min(bounds.width(),bounds.height()*16/9)
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(screen,FrameLayout.LayoutParams(w,w*9/16,Gravity.CENTER))
            addView(hud,FrameLayout.LayoutParams(w,w*9/16,Gravity.CENTER))
        })
        watchRecords(Stop.RAILROAD) {
            // Only the immutable HUD snapshot crosses over from the GL thread.
            if (failed) return@watchRecords
            val state = hud.state ?: return@watchRecords
            when (state.mode) {
                RailMode.PLAY -> playing()
                RailMode.OVER -> finishRound(state.score)
                RailMode.PAUSED -> Unit
            }
        }
        onBackPressedDispatcher.addCallback(this,object:OnBackPressedCallback(true) {
            override fun handleOnBackPressed()=send(RailKey.BACK)
        })
    }

    private fun send(key:RailKey) {
        if(failed) {finish();return}
        screen.queueEvent { renderer.key(key) }
        screen.requestRender()
    }
    override fun onKeyDown(code:Int,event:KeyEvent):Boolean {
        val key=when(code) {
            KeyEvent.KEYCODE_DPAD_LEFT -> RailKey.LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> RailKey.RIGHT
            KeyEvent.KEYCODE_DPAD_UP -> RailKey.UP
            KeyEvent.KEYCODE_DPAD_DOWN -> RailKey.DOWN
            KeyEvent.KEYCODE_ENTER,KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER,KeyEvent.KEYCODE_BUTTON_A -> RailKey.OK
            KeyEvent.KEYCODE_MENU,KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,KeyEvent.KEYCODE_BUTTON_START -> RailKey.MENU
            KeyEvent.KEYCODE_MEDIA_PAUSE -> RailKey.PAUSE
            KeyEvent.KEYCODE_MEDIA_PLAY -> RailKey.RESUME
            KeyEvent.KEYCODE_BUTTON_B -> RailKey.BACK
            else -> return super.onKeyDown(code,event)
        }
        if(event.repeatCount==0 || (key in RailKey.LEFT..RailKey.DOWN && event.repeatCount%4==0)) send(key)
        return true
    }
    override fun doFrame(time:Long) {
        if(!foreground || failed) return
        if(time-previous>=30_000_000L && hud.state?.mode!=RailMode.PAUSED && hud.state?.mode!=RailMode.OVER) {
            screen.requestRender()
            previous=time
        }
        Choreographer.getInstance().postFrameCallback(this)
    }
    override fun onResume() {
        super.onResume()
        foreground=true
        screen.onResume()
        Choreographer.getInstance().postFrameCallback(this)
    }
    override fun onWindowFocusChanged(hasFocus:Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if(!::screen.isInitialized || !foreground) return
        if(!hasFocus && !failed) send(RailKey.PAUSE)
        if(!hasFocus) sound.silence()
    }
    override fun onPause() {
        foreground=false
        Choreographer.getInstance().removeFrameCallback(this)
        if(!failed && !isFinishing) send(RailKey.PAUSE)
        screen.onPause()
        sound.silence()
        super.onPause()
    }
    override fun onSaveInstanceState(outState:Bundle) {
        renderer.checkpoint?.let { outState.putByteArray("railroad",it) }
        super.onSaveInstanceState(outState)
    }
    override fun onDestroy() { sound.close();super.onDestroy() }
}

/** Full display resolution HUD over the independent 3D surface. */
private class RailHud(ctx: android.content.Context) : View(ctx) {
    private val ui = ctx.viewText()
    private fun image(name:String)=context.assets.open("railroad/$name.png").use {
        requireNotNull(BitmapFactory.decodeStream(it))
    }
    private val pause=image("pause")
    private val end=image("gameover")
    private val hand=image("tutorial-hand")
    private val bold=Typeface.create(resources.getFont(R.font.sans),720,false)
    private val script=resources.getFont(R.font.lobster)
    private val brush=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        textAlign=Paint.Align.CENTER
    }
    private val white=Color.WHITE
    private val purple=0xff6f00ff.toInt()
    private val ink=0xe4172950.toInt()
    private var loading=ui["loading"]
    var state:RailHudState?=null
        private set
    fun error() {
        loading=ui["rail_error"]
        invalidate()
    }
    fun display(s:RailHudState) {
        if(s.mode!=state?.mode || s.option!=state?.option || s.muted!=state?.muted) {
            contentDescription=if(s.mode==RailMode.PLAY) ui["rail_desc"]
                else options(s)[s.option]
        }
        state=s
        invalidate()
    }
    private fun options(s:RailHudState)=if(s.mode==RailMode.OVER) listOf(ui["again"],ui["back_lab"])
        else listOf(ui["resume"],ui["restart"],if(s.muted)ui["unmute_sound"] else ui["mute_sound"],ui["back_lab"])

    private fun Canvas.text(word:String,x:Float,y:Float,size:Float,type:Typeface=bold,color:Int=white,limit:Float=1400f) {
        brush.color=color
        brush.textSize=size
        brush.typeface=type
        brush.fitLabel(word,limit)
        drawText(word,x,y,brush)
    }
    private fun Canvas.panel(x:Float,y:Float,w:Float,h:Float,r:Float,color:Int) {
        brush.color=color
        drawRoundRect(x-w/2f,y-h/2f,x+w/2f,y+h/2f,r,r,brush)
    }
    override fun onDraw(canvas:Canvas)=with(canvas) {
        scale(width/1600f,height/900f)
        val s=state
        if(s==null) {
            drawColor(0xff47239f.toInt())
            text(ui["scene_railroad"],800f,430f,80f,script)
            text(loading,800f,505f,30f)
            return@with
        }
        if(s.mode!=RailMode.PLAY) {
            menu(s)
            return@with
        }
        panel(803f,84f,256f,82f,12f,0x39000000)
        panel(800f,76f,256f,82f,12f,purple)
        if(s.remaining<=10) panel(736f,76f,128f,82f,12f,0xffff3333.toInt())
        panel(800f,76f,2f,60f,1f,0x55000000)
        val time=if(s.remaining==60) "1:00" else "0:"+s.remaining.toString().padStart(2,'0')
        text(time,736f,78f,35f)
        text(ui["time"].uppercase(ui.locale),736f,102f,16f,limit=110f)
        text(s.score.toString(),864f,78f,35f)
        text(ui["points"].uppercase(ui.locale),864f,102f,16f,limit=110f)
        s.aim?.let { a ->
            val r=a.radius+4f+2.5f*sin(5*s.t)
            brush.style=Paint.Style.STROKE
            brush.strokeWidth=8f; brush.color=0x88064062.toInt()
            drawCircle(a.x,a.y,r,brush)
            brush.strokeWidth=4f; brush.color=white
            drawCircle(a.x,a.y,r,brush)
            brush.style=Paint.Style.FILL
            if(s.first) {
                val k=s.t%5f
                val dx=if(k<1.5f) 750f*(1-k/1.5f).pow(2) else 0f
                val w=if(k in 2.45f..2.7f) 71f else 84f
                val x=a.x+r*.65f+dx
                val y=a.y+r*.62f+dx*.6f
                drawBitmap(hand,null,RectF(x,y,x+w,y+w*hand.height/hand.width),brush)
            }
        }
        for(a in s.awards) {
            val t=(s.t-a.start).coerceIn(0f,1f).pow(2)
            brush.setShadowLayer(7f,0f,1f,0xfffc4848.toInt())
            text("+100",a.x+(800f-a.x)*t,(a.y-72f)*(1-t),62f-43f*t)
            brush.clearShadowLayer()
        }
        if(s.first) {
            panel(800f,825f,816f,65f,33f,ink)
            text(ui["rail_hint"],800f,834f,23f,limit=780f)
        }
    }

    private fun Canvas.menu(s:RailHudState) {
        val over=s.mode==RailMode.OVER
        drawColor(0xb90a173b.toInt())
        val top=if(over) 135f else 68f
        text(if(over) ui["end_game"] else ui["pause_label"],800f,top+36f,64f,script,limit=640f)
        drawBitmap(if(over)end else pause,null,RectF(593f,top+46f,1007f,top+361f),brush)
        panel(800f,top+384f,386f,68f,34f,purple)
        text(if(over) ui("rail_score",s.score) else ui("rail_time",s.score,s.remaining),800f,top+394f,30f,limit=363f)
        options(s).forEachIndexed { index, label ->
            val y=top+482f+index*81f
            val selected=index==s.option
            if(selected) panel(800f,y,415f,76f,38f,white)
            panel(800f,y,if(selected)405f else 385f,if(selected)66f else 61f,33f,
                if(selected)0xffff0160.toInt() else ink)
            text(label,800f,y+9f,26f,limit=373f)
        }
    }
}
