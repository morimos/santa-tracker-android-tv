/* Licensed under Apache-2.0.
 * Native TV adaptation of Google Santa Tracker Web, Copyright 2020 Google LLC.
 * Original sources, modifications and credits are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.graphics.Color
import android.opengl.GLES20.*
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.KeyEvent
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import com.google.android.apps.santatracker.R
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

/** Synthetic GPU and input probe. Counts triangles, not draw calls or original scene speed. */
class GraphicsActivity:ComponentActivity(),GLSurfaceView.Renderer {
    private lateinit var screen:GLSurfaceView
    private lateinit var status:TextView
    private var shader=0
    private var uniform=0
    private var start=0L
    private var frames=0
    private var tick=0f
    private var previous=0L
    private var mode=0
    private var selected=41
    private var received=0L
    private var input=0L
    private val sides=46
    private val count=sides*sides*6

    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        screen=GLSurfaceView(this).apply {setEGLContextClientVersion(2);setRenderer(this@GraphicsActivity)}
        status=TextView(this).apply {
            setTextColor(Color.WHITE);textSize=18f;gravity=Gravity.CENTER
            setPadding(32,28,32,28)
            setText(R.string.graphics_start)
        }
        setContentView(FrameLayout(this).apply {
            addView(screen)
            addView(status,FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM))
        })
    }
    override fun onResume(){super.onResume();screen.onResume()}
    override fun onPause(){screen.onPause();super.onPause()}
    override fun onKeyDown(k:Int,e:KeyEvent):Boolean {
        val delta=when(k) {
            KeyEvent.KEYCODE_DPAD_LEFT -> -1
            KeyEvent.KEYCODE_DPAD_RIGHT -> 1
            KeyEvent.KEYCODE_DPAD_UP -> -12
            KeyEvent.KEYCODE_DPAD_DOWN -> 12
            KeyEvent.KEYCODE_DPAD_CENTER,KeyEvent.KEYCODE_ENTER,KeyEvent.KEYCODE_BUTTON_A -> 0
            else -> return super.onKeyDown(k,e)
        }
        val stamp=e.eventTime
        screen.queueEvent {
            if(delta==0)mode=1-mode else selected=Math.floorMod(selected+delta,84)
            received=stamp
        }
        return true
    }
    private fun compile(type:Int,code:String):Int {
        val id=glCreateShader(type)
        glShaderSource(id,code)
        glCompileShader(id)
        return id
    }
    override fun onSurfaceCreated(gl:GL10,config:EGLConfig) {
        shader=glCreateProgram()
        glAttachShader(shader,compile(GL_VERTEX_SHADER,"""
            attribute vec3 p;
            uniform vec4 orb;
            varying vec3 n;
            varying vec3 color;
            void main() {
              n=p;
              color=orb.z<0. ? vec3(1.,.75,.12) :
                  (orb.z<1. ? vec3(.96,.04,.18) : (orb.z<2. ? vec3(.01,.73,.60) : vec3(.55,.29,.98)));
              gl_Position=vec4(orb.xy+vec2(.055,.09778)*p.xy*orb.w,-.09*p.z,1.);
            }
        """.trimIndent()))
        glAttachShader(shader,compile(GL_FRAGMENT_SHADER,"""
            precision mediump float;
            varying vec3 n;
            varying vec3 color;
            void main() {
              vec3 a=normalize(n);
              float diffuse=.45+.55*max(dot(a,normalize(vec3(-.6,.6,.75))),0.);
              float shine=pow(max(0.,dot(a,normalize(vec3(-.38,.42,1.)))),40.);
              gl_FragColor=vec4(color*diffuse+vec3(shine*.8),1.);
            }
        """.trimIndent()))
        glBindAttribLocation(shader,0,"p")
        glLinkProgram(shader)
        glUseProgram(shader)
        val ok=IntArray(1)
        glGetProgramiv(shader,GL_LINK_STATUS,ok,0)
        if(ok[0]!=GL_TRUE) {
            android.util.Log.e("Dorf3D",glGetProgramInfoLog(shader))
            runOnUiThread {status.setText(R.string.graphics_failure)}
            shader=0
            return
        }
        uniform=glGetUniformLocation(shader,"orb")
        val coords=ByteBuffer.allocateDirect(count*12).order(ByteOrder.nativeOrder()).asFloatBuffer()
        fun vertex(i:Int,j:Int) {
            val a=i*PI*2/sides
            val b=j*PI/sides
            coords.put((sin(b)*cos(a)).toFloat()).put(cos(b).toFloat()).put((sin(b)*sin(a)).toFloat())
        }
        for(y in 0 until sides) for(x in 0 until sides) {
            vertex(x,y); vertex(x+1,y); vertex(x,y+1)
            vertex(x+1,y); vertex(x+1,y+1); vertex(x,y+1)
        }
        coords.flip()
        glGenBuffers(1,ok,0)
        glBindBuffer(GL_ARRAY_BUFFER,ok[0])
        glBufferData(GL_ARRAY_BUFFER,count*12,coords,GL_STATIC_DRAW)
        glEnableVertexAttribArray(0)
        glVertexAttribPointer(0,3,GL_FLOAT,false,0,0)
        glEnable(GL_DEPTH_TEST)
        glClearColor(.02f,.13f,.23f,1f)
        previous=SystemClock.uptimeMillis()
        start=previous
        frames=0
    }
    override fun onSurfaceChanged(gl:GL10,w:Int,h:Int) {glViewport(0,0,w,h)}
    override fun onDrawFrame(gl:GL10) {
        if(shader==0)return
        val now=SystemClock.uptimeMillis()
        tick+=(now-previous).coerceIn(0,100)/1000f
        previous=now
        if(received>0){input=now-received;received=0}
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        for(i in 0..83) {
            val x=(i%12-5.5f)*.154f
            val y=.8f-(i/12)*.233f+sin(tick*2+i*.5f)*.022f
            glUniform4f(uniform,x,y,if(i==selected)-1f else (i%3).toFloat(),if(i==selected)1.22f+mode*.16f else .93f)
            glDrawArrays(GL_TRIANGLES,0,count)
        }
        frames++
        if(now-start>=1200) {
            val fps=(1000f*frames/(now-start)).roundToInt()
            val result="3D-Test    •    "+count/3*84+" Dreiecke    •    "+fps+" Bilder/s    •    Pfeiltasten + OK    •    Eingabe bis Renderbeginn "+input+" ms"
            android.util.Log.i("Dorf3D",result)
            runOnUiThread {status.text=result}
            frames=0;start=now
        }
    }
}
