/* Google Santa Tracker Snowbox, Copyright 2020 Google LLC.
 * Native TV adaptation under Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import android.opengl.GLES20.*
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*
import kotlin.random.Random

internal data class SnowboxWorld(
    val camera: SnowboxCamera, val pieces: List<SnowboxPiece>, val draft: SnowboxPiece?,
    val selected: Int, val hidden: Int
) {
    constructor(g: SnowboxGame) : this(
        g.camera.copy(), g.pieces.map { it.copy() }, g.draft?.copy(), g.highlighted,
        if (g.draft != null && g.mode != SnowboxMode.PLACE) g.selected else -1
    )
}

/** Native ES 2.0 scene using the original triangle positions, normals, UVs and six sky faces. */
internal class SnowboxRenderer(private val assets: AssetManager, initial: SnowboxWorld) : GLSurfaceView.Renderer {
    @Volatile var world = initial
    @Volatile var capture: ((ByteBuffer?) -> Unit)? = null
    private var frame = 0
    private val pixels = ByteBuffer.allocateDirect(SnowboxGif.WIDTH * SnowboxGif.HEIGHT * 4)
    private var width = 0
    private var height = 0
    private var program = 0
    private var modelId = 0
    private var vpId = 0
    private var tintId = 0
    private var materialId = 0
    private var kindId = 0
    private val meshes = mutableMapOf<String,FloatBuffer>()
    private val textures = mutableMapOf<String,Int>()
    private val sky = listOf("zpos","xpos","zneg","xneg","ypos","yneg")
    private val model = FloatArray(16)
    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val vp = FloatArray(16)
    private val random = Random(2020)
    private class Detail(val mesh: String,val color: Int,val x: Float,val y: Float,val z: Float,
                         val size: Float,val yaw: Float)
    private val details = List(70) { i ->
        val tree = i < 10
        val angle = 2 * PI * (if (tree) i * .1 else random.nextDouble())
        val dist = if (tree) 24.5 + 4 * random.nextDouble() else 9 + 9 * random.nextDouble()
        val mesh = if (tree) "pine" else if (random.nextBoolean()) "rock_01" else "rock_02"
        Detail(mesh,if (tree) 0x03b4ca else 0xe2f8ff,(cos(angle)*dist).toFloat(),
            if (tree) -25.82f else 0f,(-sin(angle)*dist).toFloat(),
            if (tree) 1.9f + random.nextFloat() * .5f else .07f + random.nextFloat() * .13f,
            random.nextFloat() * 360f)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        fun shader(type: Int, source: String): Int {
            val id = glCreateShader(type)
            glShaderSource(id,source)
            glCompileShader(id)
            val ok = IntArray(1)
            glGetShaderiv(id,GL_COMPILE_STATUS,ok,0)
            check(ok[0] != 0) { glGetShaderInfoLog(id) }
            return id
        }
        program = glCreateProgram()
        val vertex = shader(GL_VERTEX_SHADER,"""
            uniform mat4 model, vp;
            attribute vec3 position, normal;
            attribute vec2 uv;
            attribute float rigid;
            varying vec2 tex;
            varying vec3 n;
            varying float fixedColor;
            void main() {
                tex = uv;
                n = normalize(mat3(model) * normal);
                fixedColor = rigid;
                gl_Position = vp * model * vec4(position,1.0);
            }
        """.trimIndent())
        val fragment = shader(GL_FRAGMENT_SHADER,"""
            precision mediump float;
            uniform sampler2D image;
            uniform vec3 tint, material;
            uniform int kind;
            varying vec2 tex;
            varying vec3 n;
            varying float fixedColor;
            void main() {
                if (kind == 2) {
                    gl_FragColor = texture2D(image,tex);
                    return;
                }
                if (kind >= 3) {
                    float d = length(2.0 * tex - 1.0);
                    float a = kind == 3 ? 0.32 * (1.0 - smoothstep(0.1,1.0,d))
                                         : smoothstep(0.83,0.87,d) * (1.0 - smoothstep(0.96,1.0,d));
                    gl_FragColor = vec4(tint,a);
                    return;
                }
                vec3 light = normalize(vec3(-0.45,0.85,0.38));
                float amount = dot(normalize(n),light);
                vec3 shade = mix(vec3(0.54,0.66,0.85),vec3(1.09,1.08,1.05),amount*0.5+0.5);
                vec3 color = mix(tint,material,fixedColor);
                if (kind == 1) color *= texture2D(image,tex).rgb;
                gl_FragColor = vec4(shade * color,1.0);
            }
        """.trimIndent())
        glAttachShader(program,vertex)
        glAttachShader(program,fragment)
        listOf("position","normal","uv","rigid").forEachIndexed { i,name -> glBindAttribLocation(program,i,name) }
        glLinkProgram(program)
        val ok = IntArray(1)
        glGetProgramiv(program,GL_LINK_STATUS,ok,0)
        check(ok[0] != 0) { glGetProgramInfoLog(program) }
        glDeleteShader(vertex)
        glDeleteShader(fragment)
        glUseProgram(program)
        modelId = glGetUniformLocation(program,"model")
        vpId = glGetUniformLocation(program,"vp")
        tintId = glGetUniformLocation(program,"tint")
        materialId = glGetUniformLocation(program,"material")
        kindId = glGetUniformLocation(program,"kind")
        glUniform1i(glGetUniformLocation(program,"image"),0)
        repeat(4) { glEnableVertexAttribArray(it) }
        if (meshes.isEmpty()) {
            for (file in assets.list("snowbox").orEmpty().filter { it.endsWith(".bin") }) {
                val data = assets.open("snowbox/$file").use { it.readBytes() }
                val bytes = ByteBuffer.allocateDirect(data.size).order(ByteOrder.LITTLE_ENDIAN)
                bytes.put(data)
                bytes.rewind()
                meshes[file.removeSuffix(".bin")] = bytes.asFloatBuffer()
            }
            val quad = ByteBuffer.allocateDirect(6 * 36).order(ByteOrder.nativeOrder()).asFloatBuffer()
            for (corner in intArrayOf(0,1,3,0,3,2)) {
                val u = (corner % 2).toFloat()
                val v = (corner / 2).toFloat()
                quad.put(floatArrayOf(2*u-1,1-2*v,0f,0f,0f,1f,u,v,0f))
            }
            meshes["quad"] = quad
        }
        for (name in sky + listOf("board","mount","snowman")) {
            val bmp = assets.open("snowbox/$name.jpg").use { BitmapFactory.decodeStream(it) } ?: error(name)
            glGenTextures(1,ok,0)
            textures[name] = ok[0]
            glBindTexture(GL_TEXTURE_2D,ok[0])
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR)
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR)
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE)
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE)
            GLUtils.texImage2D(GL_TEXTURE_2D,0,bmp,0)
            bmp.recycle()
        }
        glClearColor(.17f,.59f,1f,1f)
        glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA)
        glEnable(GL_DEPTH_TEST)
        glDepthFunc(GL_LEQUAL)
    }

    private fun color(id: Int, value: Int) = glUniform3f(id,
        (value shr 16 and 255) / 255f,(value shr 8 and 255) / 255f,(value and 255) / 255f)

    private fun draw(mesh: String, tint: Int = 0xffffff, kind: Int = 0, texture: String = mesh) {
        glUniformMatrix4fv(modelId,1,false,model,0)
        glUniform1i(kindId,kind)
        color(tintId,tint)
        color(materialId,if (mesh == "gift") 0xf9d231 else 0x5b4438)
        if (kind == 1 || kind == 2) glBindTexture(GL_TEXTURE_2D,textures.getValue(texture))
        val buffer = meshes.getValue(mesh)
        buffer.position(0)
        glVertexAttribPointer(0,3,GL_FLOAT,false,36,buffer)
        buffer.position(3)
        glVertexAttribPointer(1,3,GL_FLOAT,false,36,buffer)
        buffer.position(6)
        glVertexAttribPointer(2,2,GL_FLOAT,false,36,buffer)
        buffer.position(8)
        glVertexAttribPointer(3,1,GL_FLOAT,false,36,buffer)
        glDrawArrays(GL_TRIANGLES,0,buffer.capacity()/9)
    }

    private fun pose(x: Float,y: Float,z: Float,size: Float,yaw: Float = 0f,pitch: Float = 0f) {
        Matrix.setIdentityM(model,0)
        Matrix.translateM(model,0,x,y,z)
        if (yaw != 0f) Matrix.rotateM(model,0,yaw,0f,1f,0f)
        if (pitch != 0f) Matrix.rotateM(model,0,pitch,1f,0f,0f)
        Matrix.scaleM(model,0,size,size,size)
    }

    private fun scene(scene: SnowboxWorld, spin: Float? = null) {
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        val c = scene.camera
        val yaw = Math.toRadians((c.yaw + (spin ?: 0f)).toDouble())
        val pitch = Math.toRadians(c.pitch.toDouble())
        val top = max(scene.pieces.maxOfOrNull { it.y + it.halfHeight } ?: 0f, scene.draft?.y ?: 0f)
        val target = max(0f,(top - 10f) * .5f)
        val distance = 111.8f * 100f / c.zoom + target * 6f
        val radius = distance * cos(pitch)
        Matrix.setLookAtM(view,0,(radius * sin(yaw)).toFloat(),(distance * sin(pitch)).toFloat() + target,
            (radius * cos(yaw)).toFloat(),0f,target,0f,0f,1f,0f)
        Matrix.perspectiveM(projection,0,16.6f,16f/9f,10f,distance + 160f)
        Matrix.multiplyMM(vp,0,projection,0,view,0)
        glUniformMatrix4fv(vpId,1,false,vp,0)
        // The camera is outside the sky cube. Draw only the inward-facing sides.
        glDisable(GL_DEPTH_TEST)
        glEnable(GL_CULL_FACE)
        sky.forEachIndexed { i, face ->
            pose(0f,-30f,0f,52.7f,25f + if (i < 4) i*90f else 0f,
                when (i) { 4 -> -90f; 5 -> 90f; else -> 0f })
            Matrix.translateM(model,0,0f,0f,1f)
            draw("quad",kind=2,texture=face)
        }
        glDisable(GL_CULL_FACE)
        glEnable(GL_DEPTH_TEST)
        pose(0f,0f,0f,1f)
        draw("mount",kind=1)
        for (d in details) {
            pose(d.x,d.y,d.z,d.size,d.yaw)
            draw(d.mesh,d.color)
        }
        pose(-10.3f,2f,10.3f,.8f,25f)
        draw("board",kind=1)
        pose(-11.1f,0f,10.5f,.5f)
        draw("rock_01",0xe2f8ff)
        pose(-10f,0f,9f,.4f)
        draw("rock_02",0xe2f8ff)
        fun piece(p: SnowboxPiece, ring: Boolean) {
            glEnable(GL_BLEND)
            glDepthMask(false)
            pose(p.x,.035f,p.z,p.radius * 1.75f,pitch = -90f)
            draw("quad",0x005888,3)
            if (ring) {
                val y = max(.06f,p.y - p.halfHeight + .06f)
                pose(p.x,y,p.z,p.radius * 1.58f,pitch = -90f)
                draw("quad",0xff4471,4)
                pose(p.x,y+.01f,p.z,p.radius * 1.38f,pitch = -90f)
                draw("quad",0xffcf51,4)
            }
            glDepthMask(true)
            glDisable(GL_BLEND)
            pose(p.x,p.y,p.z,p.scale,p.yaw,p.pitch)
            draw(p.shape.name.lowercase(),p.tint,if (p.shape == SnowboxShape.SNOWMAN) 1 else 0)
        }
        scene.pieces.forEachIndexed { i, p -> if (i != scene.hidden) piece(p,i == scene.selected && spin == null) }
        scene.draft?.let { piece(it,true) }
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) { width = w; height = h }

    override fun onDrawFrame(gl: GL10?) {
        val snapshot = world
        val write = capture
        if (write != null) {
            val w = SnowboxGif.WIDTH
            val h = SnowboxGif.HEIGHT
            if (width >= w && height >= h) {
                glViewport(0,0,w,h)
                scene(snapshot,frame * 360f / SnowboxGif.COUNT)
                pixels.rewind()
                glReadPixels(0,0,w,h,GL_RGBA,GL_UNSIGNED_BYTE,pixels)
                write(if (glGetError() == GL_NO_ERROR) pixels else null)
            } else write(null)
            frame++
            if (frame == SnowboxGif.COUNT || capture == null) {
                frame = 0
                capture = null
            }
        }
        glViewport(0,0,width,height)
        scene(snapshot)
    }
}
