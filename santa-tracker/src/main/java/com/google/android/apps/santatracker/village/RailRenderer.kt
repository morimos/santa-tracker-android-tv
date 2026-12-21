/* Apache-2.0. Native adaptation of Santa Tracker Web railroad, © Google LLC.
 * Attribution and transformations are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import android.opengl.GLES30.*
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.SystemClock
import android.util.Log
import java.nio.ByteBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

/** OpenGL ES 3 renders the original meshes directly. The train moves on the
 * source timeline, independently of display refresh rate or controller input. */
internal class RailRenderer(
    private val files:AssetManager, muted:Boolean, saved:ByteArray?, private val publish:(RailHudState)->Unit,
    private val finished:()->Unit, private val failure:()->Unit
):GLSurfaceView.Renderer {
    private val game=saved?.let { RailGame.restore(it) } ?: RailGame(muted)
    // PAUSE is queued before GLSurfaceView.onPause(). No UI access to mutable
    // game objects and no per-frame serialization or wait for a save callback.
    @Volatile var checkpoint:ByteArray?=saved
        private set
    private lateinit var scene:RailScene
    private var failed=false
    private var previous=0L
    private var sampleStart=0L
    private var frameCount=0
    private val projection=FloatArray(16)
    private val identity=FloatArray(16).apply { Matrix.setIdentityM(this,0) }
    private val buffers=IntArray(2)
    private val textures=IntArray(12)
    private val aspect=FloatArray(12)
    private var shader=0
    private var sprite=0
    private var modelLoc=0
    private var viewLoc=0
    private var wrapLoc=0
    private var spriteView=0
    private var spriteData=0
    private var shapeLoc=0

    private fun program(vertex:String,fragment:String):Int {
        val program=glCreateProgram()
        fun compile(kind:Int, src:String) {
            val stage=glCreateShader(kind)
            glShaderSource(stage,"#version 300 es\n"+src)
            glCompileShader(stage)
            val ok=IntArray(1)
            glGetShaderiv(stage,GL_COMPILE_STATUS,ok,0)
            check(ok[0]!=0) {glGetShaderInfoLog(stage)}
            glAttachShader(program,stage)
            glDeleteShader(stage)
        }
        compile(GL_VERTEX_SHADER,vertex)
        compile(GL_FRAGMENT_SHADER,fragment)
        glLinkProgram(program)
        val ok=IntArray(1)
        glGetProgramiv(program,GL_LINK_STATUS,ok,0)
        check(ok[0]!=0) { glGetProgramInfoLog(program) }
        glUseProgram(program)
        glUniformMatrix4fv(glGetUniformLocation(program,"projection"),1,false,projection,0)
        return program
    }

    override fun onSurfaceCreated(gl:GL10?,config:EGLConfig?) {
        try {
            Matrix.perspectiveM(projection,0,50f,16f/9,.1f,2000f)
            glClearColor(.443f,.655f,.859f,1f)
            glEnable(GL_DEPTH_TEST)
            glGenBuffers(2,buffers,0)
            shader=program(meshVertex,meshFragment)
            modelLoc=glGetUniformLocation(shader,"model")
            viewLoc=glGetUniformLocation(shader,"view")
            wrapLoc=glGetUniformLocation(shader,"wrapColor")
            sprite=program(spriteVertex,spriteFragment)
            spriteView=glGetUniformLocation(sprite,"view")
            spriteData=glGetUniformLocation(sprite,"billboard")
            shapeLoc=glGetUniformLocation(sprite,"shape")
            glGenTextures(12,textures,0)
            for(i in textures.indices) {
                val name=if(i>=10) (if(i==10)"Elf_Throw" else "Elf_Throw2")
                    else "Elf"+(i%5+1)+(if(i>=5)"_Holding" else "")
                val bitmap=files.open("railroad/"+name+"@2x.png").use {checkNotNull(BitmapFactory.decodeStream(it))}
                aspect[i]=bitmap.width.toFloat()/bitmap.height
                glBindTexture(GL_TEXTURE_2D,textures[i])
                glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR)
                glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR)
                glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE)
                glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE)
                GLUtils.texImage2D(GL_TEXTURE_2D,0,bitmap,0)
                glGenerateMipmap(GL_TEXTURE_2D)
                bitmap.recycle()
            }
            files.open("railroad/workshop.bin",AssetManager.ACCESS_STREAMING).use {
                scene=RailScene(it,::upload)
                scene.sample(game.seconds)
            }
            previous=0L
            check(glGetError()==GL_NO_ERROR) {"GPU upload failed"}
            Log.i(TAG,"Werkstatt bereit · OpenGL "+glGetString(GL_VERSION))
        } catch(e:Exception) {
            failed=true
            Log.e(TAG,"Werkstatt konnte nicht geladen werden",e)
            failure()
        }
    }
    private fun upload(vertices:ByteBuffer,indices:ByteBuffer) {
        glBindBuffer(GL_ARRAY_BUFFER,buffers[0])
        glBufferData(GL_ARRAY_BUFFER,vertices.remaining(),vertices,GL_STATIC_DRAW)
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,buffers[1])
        glBufferData(GL_ELEMENT_ARRAY_BUFFER,indices.remaining(),indices,GL_STATIC_DRAW)
        glEnableVertexAttribArray(0)
        glEnableVertexAttribArray(1)
        glEnableVertexAttribArray(2)
        glVertexAttribPointer(0,3,GL_FLOAT,false,20,0)
        glVertexAttribPointer(1,4,GL_BYTE,false,20,12)
        glVertexAttribPointer(2,3,GL_UNSIGNED_BYTE,true,20,16)
    }
    override fun onSurfaceChanged(gl:GL10?,w:Int,h:Int) { glViewport(0,0,w,h) }

    fun key(k:RailKey) {
        if(failed) return
        if(!::scene.isInitialized && k!=RailKey.PAUSE) return
        val before=game.mode
        if(::scene.isInitialized) game.key(k,scene.visible,scene.pose)
        else game.key(k, emptyList(), FloatArray(32))
        if(game.exit) {finished();return}
        if(k==RailKey.PAUSE) checkpoint=game.save()
        if(before!=game.mode) {
            previous=0L
            frameCount=0
        }
        Log.i(TAG,"Eingabe $k · ${game.mode} · Ziel ${if(::scene.isInitialized) game.aim(scene.visible)?.id else null} · Punkte ${game.score} · ${game.remaining} s")
    }

    override fun onDrawFrame(gl:GL10?) {
        if(failed || game.exit) return
        val now=SystemClock.elapsedRealtimeNanos()
        val dt=if(previous==0L) 0f else (now-previous)/1e9f
        previous=now
        val before=game.score
        val mode=game.mode
        game.step(dt,scene.visible)
        scene.sample(game.seconds)
        if(before!=game.score || game.mode!=mode)
            Log.i(TAG,"${game.mode} · Punkte ${game.score} · ${game.remaining} s")
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        glUseProgram(shader)
        glUniformMatrix4fv(viewLoc,1,false,scene.pose,0)
        var at=scene.firstDraw
        val count=scene.draws[at++]
        var tris=0
        for(i in 0 until count) {
            val group=scene.draws[at++]
            val offset=scene.draws[at++]*4
            val n=scene.draws[at++]
            tris+=n/3
            if(group==scene.groups) {
                for(parcel in game.parcels) {
                    glUniformMatrix4fv(modelLoc,1,false,parcel.transform,0)
                    glUniform3fv(wrapLoc,1,wraps,parcel.wrap*3)
                    glDrawElements(GL_TRIANGLES,n,GL_UNSIGNED_INT,offset)
                }
                glUniformMatrix4fv(modelLoc,1,false,scene.pose,16)
                glUniform3fv(wrapLoc,1,wraps,game.wrap*3)
            } else if(group==0) glUniformMatrix4fv(modelLoc,1,false,identity,0)
            else glUniformMatrix4fv(modelLoc,1,false,scene.pose,(group+1)*16)
            glDrawElements(GL_TRIANGLES,n,GL_UNSIGNED_INT,offset)
        }
        glUseProgram(sprite)
        glUniformMatrix4fv(spriteView,1,false,scene.pose,0)
        glEnable(GL_BLEND)
        glBlendFunc(GL_ONE,GL_ONE_MINUS_SRC_ALPHA)
        for(i in 0 until scene.sprites) {
            val actor=scene.actors[2*i].toInt()
            val tex=when {
                actor==0 -> if(game.elapsed<game.throwUntil) 11 else 10
                game.delivered and (1 shl i)!=0 -> actor+4
                else -> actor-1
            }
            glBindTexture(GL_TEXTURE_2D,textures[tex])
            glUniform4fv(spriteData,1,scene.pose,scene.elfOffset+4*i)
            glUniform2f(shapeLoc,aspect[tex],scene.actors[2*i+1])
            glDrawArrays(GL_TRIANGLE_STRIP,0,4)
        }
        glDisable(GL_BLEND)
        if(game.mode==RailMode.PLAY && game.delivered!=0) {
            if(frameCount++==0) sampleStart=now
            if(now-sampleStart>=3_000_000_000L) {
                val fps=(frameCount-1)*1.0e9/(now-sampleStart)
                Log.i(TAG,"Fahrt · ${game.remaining} s · ${(fps*10).roundToInt()/10f} Bilder/s · $tris Dreiecke")
                frameCount=0
            }
        }
        publish(RailHudState(game.mode,game.option,game.muted,game.score,game.remaining,
            game.elapsed,game.aim(scene.visible),game.awards.toList(),game.reserved==0,game.round))
    }

    companion object {
        const val TAG="Bimmelbahn"
        private val wraps=floatArrayOf(0f,.608f,1f, .5804f,.2706f,.7098f, .3882f,.7373f,.4431f, 1f,.1412f,0f)
        // The shop has dielectric materials, no image textures. Use the original
        // directional/ambient lights with a cheaper diffuse approximation on TV.
        private const val meshVertex="""
            layout(location=0) in vec3 position;
            layout(location=1) in vec4 normalType;
            layout(location=2) in vec3 rgb;
            uniform mat4 projection,view,model;
            uniform vec3 wrapColor;
            out lowp vec3 frontColor;
            out lowp vec3 backColor;
            void main(){
                gl_Position=projection*view*model*vec4(position,1.0);
                float nl=dot(normalize(mat3(model)*normalType.xyz),normalize(vec3(3,4,2)));
                vec2 light=vec2(nl,-nl);
                float kind=normalType.w;
                if(kind==1.0 || kind==3.0) light=mix(vec2(.7),vec2(1.),step(vec2(.4),light));
                else light=max(vec2(0.),light);
                vec2 factor=sqrt(.63662*(1.0+light));
                vec3 base=kind==3.0?wrapColor:rgb;
                frontColor=base*factor.x;
                backColor=base*factor.y;
            }
        """
        private const val meshFragment="""
            precision mediump float;
            in lowp vec3 frontColor;
            in lowp vec3 backColor;
            out vec4 color;
            void main(){color=vec4(gl_FrontFacing?frontColor:backColor,1.0);}
        """
        private const val spriteVertex="""
            uniform mat4 projection,view;
            uniform vec4 billboard;
            uniform vec2 shape;
            out vec2 uv;
            void main(){
                vec2 v=vec2(gl_VertexID&1,gl_VertexID>>1);
                uv=vec2(v.x,1.0-v.y);
                vec4 center=view*vec4(billboard.xyz,1.);
                float c=cos(shape.y),s=sin(shape.y);
                center.xy+=mat2(c,s,-s,c)*((v-.5)*vec2(shape.x,1.)*billboard.w);
                gl_Position=projection*center;
            }
        """
        private const val spriteFragment="""
            precision mediump float;
            in vec2 uv;
            uniform sampler2D imageTex;
            out vec4 color;
            void main(){
                color=texture(imageTex,uv);
                if(color.a<.02) discard;
            }
        """
    }
}
