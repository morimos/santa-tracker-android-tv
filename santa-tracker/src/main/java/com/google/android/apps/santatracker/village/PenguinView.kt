/* Google Santa Tracker Penguin Dash, Copyright 2015 Google Inc. All rights reserved.
 * Native TV adaptation under Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.annotation.SuppressLint
import android.graphics.*
import android.view.View
import com.google.android.apps.santatracker.R
import kotlin.math.*
import kotlin.random.Random

/** Game coordinates match the 4000 x 3000 Web world, viewed through a 16:9 camera. */
@SuppressLint("ViewConstructor")
internal class PenguinView(context: VillageScreen, private val game: PenguinGame) : View(context) {
    private val ui = context.ui
    private val images = context.assets.list("penguin").orEmpty().filter { it.endsWith(".png") }
        .associate { file ->
            val image = context.assets.open("penguin/$file").use { checkNotNull(BitmapFactory.decodeStream(it)) }
            file.removeSuffix(".png") to image
        }
    private val art = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val script = resources.getFont(R.font.lobster)
    private val bold = Typeface.create(resources.getFont(R.font.sans),700,false)
    private val src = Rect()
    private val dest = RectF()
    private val sky = 0xffc7f1ff.toInt()
    private val blue = 0xff087db4.toInt()
    private val deep = 0xff124675.toInt()
    private val red = 0xffee4051.toInt()
    private val gold = 0xffffce38.toInt()
    private val water = Paint().apply {
        shader = LinearGradient(0f,0f,300f,740f,0xff54d9ef.toInt(),0xff25a6e5.toInt(),Shader.TileMode.CLAMP)
    }
    private val sprites = mapOf(
        "duck" to intArrayOf(0,1,2,3,4,5,6,7,8,9,10,11,10,9,8,7,6,5,4,3,2,1,0),
        "walrus" to intArrayOf(0,1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,16,16,
            15,14,13,13,13,14,15,16,16,16,15,14,13,13,13,14,15,16,
            16,16,15,14,13,13,13,14,15,16,16,16,15,14,13,12,11,10,
            9,8,7,6,5,4,3,2,1,0),
        "green_elf" to IntArray(17) { it },
        "orange_elf" to IntArray(16) { it }
    )
    private val random = Random(2015)
    private val glints = FloatArray(240) { random.nextFloat() }
    private val scoreTitle = ui["score"]
    private val timeTitle = ui["time"]
    private val levelTitle = ui["level"]
    private val instructions = ui["penguin_controls"]
    private val pause = "OK  ·  " + ui["pause_label"]
    private val intro = ui["scene_dash"]
    private val menus = arrayOf(ui["resume"],ui["restart_game"],ui["sound_on"],ui["back_greenhouse"])
    private val finish = arrayOf(ui["playagain"],ui["back_greenhouse"])
    private var lastTime = -1
    private var time = ""
    var tick = 0

    private fun Canvas.image(name: String,x: Float,y: Float,w: Float,h: Float,frame: Int = 0,
                             fw: Int = 0,fh: Int = 0,alpha: Int = 255) {
        val image = images.getValue(name)
        if (fw == 0) src.set(0,0,image.width,image.height)
        else {
            val cols = image.width/fw
            val left = (frame%cols)*fw
            val top = (frame/cols)*fh
            src.set(left,top,left+fw,top+fh)
        }
        dest.set(x,y,x+w,y+h)
        art.alpha = alpha
        drawBitmap(image,src,dest,art)
    }

    private fun Canvas.box(x: Float,y: Float,w: Float,h: Float,r: Float,color: Int) {
        ink.color = color
        drawRoundRect(x-w*.5f,y-h*.5f,x+w*.5f,y+h*.5f,r,r,ink)
    }

    private fun Canvas.text(label: String,x: Float,y: Float,size: Float,maxWidth: Float,
                            color: Int = Color.WHITE,face: Typeface = bold) {
        ink.color = color
        ink.textSize = size
        ink.typeface = face
        ink.fitLabel(label,maxWidth)
        drawText(label,x,y-(ink.ascent()+ink.descent())*.5f,ink)
    }

    private fun Canvas.sea(cx: Float,cy: Float) {
        drawRect(0f,0f,1280f,720f,water)
        // Layer the original animated whitecaps over drifting native ripples, offline.
        for (i in 0 until glints.size step 3) {
            val x = ((glints[i]*1450f+4350f-cx*.65f)%1450f)-85f
            val y = ((glints[i+1]*800f+2400f-cy*.65f)%800f)-40f
            val size = 8f + 36f*glints[i+2]
            val wiggle = sin((tick+i*67)*.018f)
            box(x+wiggle*6f,y,size,4f,2f,0x33ffffff)
            if (size>23f) box(x+size*.4f,y+11f,size*.5f,3f,2f,0x33ffffff)
            if (size>32f) box(x-size*.6f,y+5f,size*1.1f,5f,2f,0x13006eb4)
        }
        for (i in 0..3) {
            val frames = if (i%2 == 0) 41 else 55
            val index = tick/6 + i*13
            val cycle = index/frames
            val x = ((i*439f+cycle*863f+5200f-cx)%1730f)-460f
            val y = ((i*291f+cycle*417f+3700f-cy)%920f)-160f
            image(if (i%2 == 0) "wave1" else "wave2",x,y,500f,200f,index%frames,250,100,206)
        }
    }

    private fun Canvas.player() {
        val g = game
        val falling = g.visiblePhase == PenguinPhase.FALL
        val celebrating = g.visiblePhase == PenguinPhase.NEXT || g.visiblePhase == PenguinPhase.RESULT
        val frame = when {
            falling -> 10 + min(9,g.elapsed/5)
            celebrating -> 20 + min(11,g.elapsed/5)
            g.accelerating -> 9-abs(tick/5%16-8)
            else -> 0
        }
        save()
        translate(g.x,g.y)
        if (!falling && !celebrating && g.motion > .1f) {
            rotate(g.angle)
            image("dust",-90f,-54f,150f,108f,tick/5%15,150,108,
                ((g.motion*2-.2f)*255).toInt().coerceIn(0,255))
            rotate(-g.angle)
        }
        if (!falling) image("shadow",-67f,-48f,153f,108f)
        if (!celebrating) rotate(g.angle)
        image("penguin",-61f,-54f,153f,108f,frame,153,108)
        restore()
    }

    private fun Canvas.item(p: PenguinItem) {
        val frames = sprites[p.sprite]
        if (frames != null) {
            image(p.sprite,p.x,p.y,169f,202f,frames[tick/6%frames.size],169,202)
            return
        }
        val bitmap = images.getValue(p.sprite)
        val factor = if (p.group == "character") 1f else .5f
        val w = factor*bitmap.width
        val h = factor*bitmap.height
        if (p.group == "scenery" || p.group == "finish") {
            save()
            translate(p.x,p.y)
            rotate(p.rotation)
            if (p.flip == "x") scale(-1f,1f)
            if (p.flip == "y") scale(1f,-1f)
            image(p.sprite,-w/2,-h/2,w,h)
            restore()
        } else image(p.sprite,p.x,p.y,w,h)
    }

    private fun Canvas.world() {
        val x = (game.x-640).coerceIn(0f,2720f)
        val y = (game.y-360).coerceIn(0f,2280f)
        sea(x,y)
        save()
        translate(-x,-y)
        val level = game.level
        level.details.forEach { item(it) }
        fun visible(p: PenguinItem) = p.x < x+1280 && p.y < y+720 && p.x+230 > x && p.y+230 > y
        for (p in level.ground) if (visible(p)) image(p.shadow,p.x-6,p.y+4,215f,215f)
        for (p in level.ground) if (visible(p)) image(p.sprite,p.x,p.y,215f,215f)
        item(level.goal)
        for (p in game.gifts) if (!p.collected) image(p.sprite,p.x,p.y,p.w,p.h)
        player()
        for (p in level.foreground) item(p)
        restore()
    }

    private fun Canvas.hud() {
        box(236f,72f,378f,80f,29f,0x33115388)
        box(236f,66f,378f,80f,29f,Color.WHITE)
        box(116f,66f,134f,78f,28f,red)
        text(levelTitle,116f,47f,18f,110f)
        text((game.page+1).toString()+" / 10",116f,78f,29f,108f)
        text(scoreTitle,240f,47f,18f,104f,blue)
        text(game.score.toString(),240f,78f,29f,104f,deep)
        box(298f,66f,2f,46f,1f,sky)
        text(timeTitle,358f,47f,18f,108f,blue)
        text(time,358f,78f,29f,110f,deep)
        box(1125f,62f,214f,56f,28f,0xdc104775.toInt())
        text(pause,1125f,62f,21f,185f)
        if (game.visiblePhase == PenguinPhase.FALL) {
            box(640f,206f,240f,78f,39f,red)
            text("+ 00:20",640f,206f,37f,200f)
        } else if (game.page == 0 && game.elapsed < 180) guidance()
    }

    private fun Canvas.guidance() {
        box(640f,650f,744f,58f,29f,0xe0124675.toInt())
        text(instructions,640f,650f,25f,690f)
    }

    private fun Canvas.button(x: Float,y: Float,width: Float,title: String,focused: Boolean) {
        if (focused) box(x,y+6,width,65f,32f,0xffe89019.toInt())
        box(x,y,width,65f,32f,if (focused) gold else 0xffe3f5ff.toInt())
        text(title,x,y,27f,width-42f,deep)
    }

    private fun Canvas.titleScene(result: Boolean) {
        sea(0f,0f)
        image("sm_iceberg",-210f,-125f,740f,494f)
        image("snow3-shadow",89f,179f,425f,425f)
        image("snow3",99f,168f,425f,425f)
        if (result) {
            image("celebrate",85f,78f,400f,400f)
            image("penguin",140f,316f,340f,240f,20+min(11,tick/5%29),153,108)
        } else {
            image("present3",342f,204f,80f,94f)
            image("present4",139f,455f,79f,75f)
            image("shadow",122f,279f,367f,259f)
            image("penguin",130f,251f+5f*sin(tick*.06f),367f,259f,9-abs(tick/5%16-8),153,108)
        }
        box(860f,367f,620f,420f,60f,0x3313538b)
        box(860f,356f,620f,420f,60f,Color.WHITE)
        box(860f,155f,498f,82f,41f,red)
        text(if (result) ui["success"] else intro,860f,150f,46f,444f,Color.WHITE,script)
        if (result) {
            text(scoreTitle,730f,254f,22f,217f,blue)
            text(timeTitle,990f,254f,22f,217f,blue)
            text(game.score.toString(),730f,310f,47f,217f,deep)
            text(time,990f,310f,47f,217f,deep)
            box(860f,280f,3f,82f,1f,sky)
            finish.forEachIndexed { i,label -> button(860f,394f+i*83f,500f,label,i == game.menu) }
        } else {
            image("present1",647f,247f,80f,71f)
            image("finish",790f,256f,140f,58f)
            image("penguin",952f,230f,153f,108f,15,153,108)
            text("+10",687f,357f,33f,145f,deep)
            text("+50",860f,357f,33f,145f,deep)
            text("+00:20",1032f,357f,33f,145f,red)
            button(860f,469f,398f,"OK   ·   "+ui["start"],true)
            guidance()
        }
        box(232f,60f,364f,50f,25f,0xd0124675.toInt())
        text("↩   "+ui["back_greenhouse"],232f,60f,21f,330f)
    }

    private fun Canvas.pauseMenu() {
        drawColor(0x88103355.toInt())
        box(640f,370f,572f,474f,48f,0x55124570)
        box(640f,360f,572f,474f,48f,Color.WHITE)
        text(ui["pause_label"],640f,182f,48f,470f,blue,script)
        menus[2] = ui[if (game.muted) "sound_on" else "sound_off"]
        menus.forEachIndexed { i,label -> button(640f,271f+i*83f,480f,label,i == game.menu) }
    }

    override fun onDraw(canvas: Canvas) {
        if (lastTime != game.seconds) {
            lastTime = game.seconds
            time = (lastTime/60).toString().padStart(2,'0')+":"+(lastTime%60).toString().padStart(2,'0')
        }
        canvas.scale(width/1280f,height/720f)
        when (game.phase) {
            PenguinPhase.READY -> canvas.titleScene(false)
            PenguinPhase.RESULT -> canvas.titleScene(true)
            else -> {
                canvas.world()
                if (game.visiblePhase == PenguinPhase.NEXT) {
                    canvas.drawColor(0x55134578)
                    canvas.box(640f,360f,490f,156f,68f,red)
                    canvas.text(levelTitle+" "+(game.page+2),640f,326f,54f,416f,Color.WHITE,script)
                    canvas.text("+50",640f,393f,35f,416f)
                } else canvas.hud()
                if (game.phase == PenguinPhase.PAUSE) canvas.pauseMenu()
            }
        }
    }
}
