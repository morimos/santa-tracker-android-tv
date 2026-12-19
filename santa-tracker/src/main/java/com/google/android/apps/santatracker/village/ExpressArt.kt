/* Google Santa Tracker Elf Express, Copyright 2020 Google LLC.
 * Native Android TV adaptation under Apache-2.0.
 * See assets/legal for original sources, licenses and modifications. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.graphics.*
import kotlin.math.*

/** Positions use the Web scene's 900 × 700 coordinate system. Layers share a single bitmap cache. */
internal class ExpressArt(context: Context, private val game: ExpressGame) {
    private val ui = context.viewText()
    private val colors = arrayOf("orange","purple","red","green","blue","yellow")
    private val categories = arrayOf("sports","vehicles","treats","books","plush")
    private val names = arrayOf(ui["elfexpress_cat_sports"],ui["elfexpress_cat_vehicles"],
        ui["elfexpress_cat_treats"],ui["elfexpress_cat_books"],ui["elfexpress_cat_plush"])
        .map { it.uppercase(ui.locale) }
    private val swatches = intArrayOf(0xff03b4c9.toInt(),0xffffe14d.toInt(),0xffff3333.toInt(),
        0xff6f00ff.toInt(),0xff32a658.toInt())
    private val icons = arrayOf("sports-football","sports-skate","vehicles-car","vehicles-train",
        "treats-candy-cane","treats-candy","books-stack","books-storybook","plush-bear","plush-frenchie")
    private val heights = floatArrayOf(560.6f,404f,405.8f,558.8f,486.8f,427.4f)
    private val pictures = context.assets.list("elfexpress").orEmpty().filter { it.endsWith(".webp") }
        .associate { name -> name.removeSuffix(".webp") to context.assets.open("elfexpress/"+name).use {
            requireNotNull(BitmapFactory.decodeStream(it))
        } }
    private val dst = RectF()
    private val scarf = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val sky = RadialGradient(450f,196f,720f,0xffe3f4ff.toInt(),0xff2b7fd9.toInt(),Shader.TileMode.CLAMP)
    private val snow = floatArrayOf(0f,.22f,.45f,.72f,1f,1.36f,1.75f,2.2f)
    private val clock get() = game.elapsed
    val navy = 0xff173957.toInt()
    val blue = 0xff1b69c1.toInt()
    val yellow = 0xffffe14d.toInt()

    fun picture(c: Canvas, name: String, x: Float, y: Float, w: Float, h: Float) {
        dst.set(x,y,x+w,y+h)
        paint.alpha = 255
        c.drawBitmap(pictures.getValue(name),null,dst,paint)
    }

    fun box(c: Canvas, x: Float, y: Float, w: Float, h: Float, r: Float, color: Int, stroke: Float = 0f) {
        paint.color = color
        paint.strokeWidth = stroke
        paint.style = if (stroke > 0) Paint.Style.STROKE else Paint.Style.FILL
        c.drawRoundRect(x,y,x+w,y+h,r,r,paint)
        paint.style = Paint.Style.FILL
    }

    private fun dot(c: Canvas, x: Float, y: Float, r: Float, color: Int) {
        paint.color = color
        c.drawCircle(x,y,r,paint)
    }

    fun elf(c: Canvas, id: Int, x: Float, y: Float, scale: Float, side: Boolean = false) {
        val key = "elf-"+(id+1)+if (side) "-side" else "-front"
        val image = pictures.getValue(key)
        val h = heights[id]*scale
        val w = h*image.width/image.height
        c.save()
        c.translate(x,y)
        if (side && game.facing < 0) c.scale(-1f,1f)
        picture(c,key,-w/2,-h+15*scale,w,h)
        c.restore()
    }

    private fun snowman(c: Canvas, side: Boolean, height: Float) {
        val face = if (side) "side-" else "front-"
        val key = face+colors[game.elf]
        c.save()
        c.scale(if (side && game.facing < 0) -height/100 else height/100,height/100)
        c.translate(0f,-100f)
        val shake = max(0f,1-game.slow/.3f)
        c.rotate(shake*8*sin(game.slow*70),0f,88f)
        for (i in 0..1) {
            c.save()
            if (i == 0) c.scale(-1f,1f)
            c.translate(15f,48f)
            c.rotate(-28f+10*sin(clock*11+i))
            picture(c,"snowman-arm",-1.5f,-1.5f,23f,10f)
            c.restore()
        }
        picture(c,"elf-hat-"+key,-18f,-12f,36f,32f)
        picture(c,"snowman-"+key,-40f,0f,80f,100f)
        picture(c,"elf-hat-trim-"+key,-18f,2f,36f,18f)
        c.restore()
    }

    private fun player(c: Canvas) {
        val side = game.moving && !game.climbing
        val hop = if (game.moving) 3*abs(sin(clock*24)) else 0f
        c.save()
        c.translate(game.x,620f-game.height-hop)
        val scale = 94f/560.6f
        val h = heights[game.elf]*scale
        if (game.phase == ExpressMode.REST) c.scale(1f,1f+.036f*sin(clock*3.8f))
        when {
            game.snowHit > 0f -> {
                val k = 1-game.snowHit/.4f
                elf(c,game.elf,0f,0f,scale,side)
                val size = h*(.4f+.7f*k)
                picture(c,"snowball-plain",-size/2,-size,size,size)
            }
            game.slow > 0 -> snowman(c,side,h*1.08f)
            else -> elf(c,game.elf,0f,0f,scale,side)
        }
        for (i in game.bag.indices) {
            val t = game.bag[i]
            val dx = if (game.slow > 0) 31f else 18f
            val facing = if (game.x >= 398f && game.bag.size == 1) -1 else game.facing
            badge(c,t.cat,t.icon,facing*(if (i == 0) dx else -dx),-h*.57f+sin(clock*12)*2,1f)
        }
        c.restore()
    }

    fun badge(c: Canvas, cat: Int, icon: Int, x: Float, y: Float, scale: Float) {
        dot(c,x,y,22*scale,Color.WHITE)
        dot(c,x,y,20*scale,navy)
        dot(c,x,y,17*scale,swatches[cat])
        val candy = cat == 2 && icon == 1
        val w = scale*if (candy) 27f else 32f
        val h = if (candy) w*34f/56 else w
        picture(c,"icon-"+icons[cat*2+icon],x-w/2,y-h/2,w,h)
    }

    private fun toy(c: Canvas, t: ExpressToy) {
        if (t.x < -16f || t.stage == ExpressStage.BAG || t.stage == ExpressStage.DONE) return
        c.save()
        if (t.x < 52f) c.clipRect(18f,0f,900f,700f)
        c.translate(t.x,t.y)
        if (t.snow) {
            c.rotate(t.time*90)
            picture(c,"snowball",-31.5f,-31.5f,63f,63f)
        } else if (t.wrapped) {
            picture(c,if (t.cat%2 == 0) "present-a" else "present-b",-21f,-21f,42f,42f)
        } else {
            if (t.stage == ExpressStage.EDGE && game.phase != ExpressMode.PRACTICE)
                c.rotate(18*sin(t.time*18)*min(1f,t.time/game.wave.teeter))
            if (t.stage == ExpressStage.FADE) {
                val k = t.time/.34f
                val size = if (k < .38f) 1+.28f*sin(k*4) else 1.28f*(1-((k-.38f)/.62f).pow(2))
                c.scale(size,size)
            }
            if (t.stage == ExpressStage.PIPE) c.rotate(t.time*200f)
            badge(c,t.cat,t.icon,0f,0f,1f)
            if (game.index >= 4 && t.active) {
                val s = min(9f,t.time*2.7f)
                box(c,-15f,-21f,30f,s,6f,Color.WHITE)
            }
        }
        c.restore()
    }

    private fun belt(c: Canvas, y: Float) {
        box(c,18f,y,188f,20f,5f,0xff41474c.toInt())
        box(c,21f,y+3,182f,14f,3f,0xff565d63.toInt())
        c.save()
        c.clipRect(21f,y+3,203f,y+17)
        paint.color = 0xffb9bdc3.toInt()
        paint.strokeWidth = 3.5f
        for (i in 0..7) {
            val x = i*28f+clock*40%28
            c.drawLine(x,y+5,x+6,y+10,paint)
            c.drawLine(x+6,y+10,x,y+15,paint)
        }
        c.restore()
    }

    fun shop(c: Canvas, label: (String,Float,Float,Float,Int,Float) -> Unit) {
        paint.shader = sky
        c.drawPaint(paint)
        paint.shader = null
        for (i in 0..74) {
            val x = (i*251%1371)-186f
            val y = i*347%590f
            val r = 2+sin(i+clock*2)
            box(c,x-r*2,y,4*r,1.5f,1f,0x99ffffff.toInt())
            box(c,x,y-r*2,1.5f,4*r,1f,0x99ffffff.toInt())
        }
        paint.color = 0xffddf4ff.toInt()
        c.drawOval(-420f,510f,280f,795f,paint)
        c.drawOval(530f,466f,1510f,837f,paint)
        box(c,-240f,620f,1600f,130f,0f,0xfff6fcff.toInt())
        picture(c,"workshop-bg",0f,0f,900f,700f)
        for (f in 0..4) {
            val y = 620f-f*112
            if (f >= game.flow.floors) {
                box(c,46f,y-110,576f,108f,0f,0x94b9bdc3.toInt())
                picture(c,"chute-locked",404f,y-64,230f,63f)
                picture(c,"padlock",485f,y-45,30f,30f)
                continue
            }
            val live = game.toys.any { it.active && !it.snow && it.floor == f && it.x > 0 }
            val guided = game.phase == ExpressMode.PRACTICE
            if (game.bag.size < 2 && live) {
                if (guided) box(c,50f,y-106,278f,100f,10f,0x44fde047)
                box(c,50f,y-106,278f,100f,10f,if (guided) yellow else 0x992b7fd9.toInt(),3f)
            }
            belt(c,y-88)
            val matching = game.bag.any { it.cat == f }
            picture(c,"chute-"+categories[f],404f,y-64,230f,63f)
            if (matching || game.flash > 0 && game.floor == f)
                box(c,412f,y-60,174f,58f,8f,if (guided) yellow else Color.WHITE,4f)
            val dual = game.index >= 2
            badge(c,f,0,if (dual) 431f else 440f,y-29,if (dual) .78f else .9f)
            if (dual) badge(c,f,1,464f,y-29,.78f)
            val text = names[f]
            label(text,if (dual) 534f else 520f,y-29,15f,
                if (f == 3) Color.WHITE else 0xff1d1d1d.toInt(),if (dual) 98f else 114f)
            if (matching && guided) picture(c,"guide-arrow",495f,y-101+sin(clock*6)*4,36f,34f)
            if (game.toys.any { it.stage == ExpressStage.WRAP && it.floor == f })
                box(c,633f,y-50,62f,40f,7f,Color.WHITE,3f)
        }
        for (toy in game.toys) toy(c,toy)
        player(c)
        sleigh(c)
        val bin = if (game.phase == ExpressMode.REST) ceil(game.recycled*(1-game.time/3)).toInt() else game.recycled
        if (game.binPulse > 0) box(c,622f,642f,84f,50f,8f,yellow,4f)
        label("♻ "+bin+"/10",664f,668f,19f,Color.WHITE,78f)
        weather(c)
    }

    private fun weather(c: Canvas) {
        val fall = snow[game.index]
        for (i in 0 until (90*fall).toInt()) {
            val x = i*113%1381-191f+sin(clock*1.6f+i)*26
            val y = (i*149+clock*(53+i%48)*fall)%720f-12
            val r = if (game.index >= 4 && i%5 == 0) 4.5f else 2f
            dot(c,x,y,r,0xbdffffff.toInt())
        }
        val gust = game.flow.gust
        if (gust > 0) {
            paint.strokeWidth = if (gust > 2.4f) 2f else 4f
            paint.color = 0xcaffffff.toInt()
            for (i in 0..36) {
                val x = (i*187+(3.4f-gust)*(if (gust > 2.4f) 330f else 1540f))%1600-360
                val y = i*223%700f
                c.drawLine(x,y,x+51+i,y-9,paint)
            }
        }
    }

    private fun sleigh(c: Canvas) {
        c.save()
        val flying = game.phase == ExpressMode.REST
        if (flying) {
            val k = min(1f,game.time/1.8f)
            if (k < .55f) {
                c.translate(980*k,-440*k*k)
                c.rotate(-30*k,760f,596f)
            } else c.translate((1f-k)*1200f,-(1f-k)*215)
        }
        team(c, if (flying && game.time >= .99f) 0 else game.loaded)
        c.restore()
    }

    private fun team(c: Canvas, gifts: Int) {
        for (i in 0 until min(12,gifts))
            picture(c,if (i%2 == 0) "present-a" else "present-b",728f+i%4*20,574f-i/4*14,22f,22f)
        picture(c,"sleigh-empty",690.75f,518.7f,138.5f,113.3f)
        paint.color = 0xffc98a46.toInt()
        paint.strokeWidth = 2f
        c.drawLine(813f,579f,850f,592f,paint)
        c.save()
        c.translate(860f,632f+sin(clock*1.6f)*.6f)
        c.scale(-1f,1f)
        picture(c,"reindeer",-32f,-90f,64f,90f)
        val level = game.index
        picture(c,if (level >= 2) "reindeer-sneakers" else "reindeer-hooves",-32f,-90f,64f,91.6f)
        if (level >= 4) picture(c,"reindeer-blanket",-32f,-90f,64f,90f)
        c.save()
        c.translate(-32f,-90f)
        c.scale(64f/260.65f,90f/365.5f)
        val windy = game.flow.gust > 0
        val flap = if (windy) sin(clock*11)*16 else sin(clock*3)*5
        val red = 0xffff2d55.toInt()
        box(c,50f,140f,52f,22f,10f,red)
        scarf.rewind()
        scarf.moveTo(95f,144f)
        scarf.quadTo(125f,142+flap,150f,127+flap*2)
        scarf.quadTo(128f,160+flap,95f,160f)
        scarf.close()
        c.drawPath(scarf,paint)
        box(c,64f,140f,6f,22f,0f,Color.WHITE)
        box(c,84f,140f,6f,22f,0f,Color.WHITE)
        if (level >= 3) {
            val swing = sin(clock*if (windy) 9f else 2.4f)*3
            box(c,54f,172f,46f,8f,0f,red)
            dot(c,60+swing,191f,12f,yellow)
            dot(c,56+swing,187f,3.5f,Color.WHITE)
        }
        c.restore()
        if (level >= 1) picture(c,"reindeer-goggles",-32f,-90f,64f,90f)
        if (level >= 5) picture(c,"reindeer-lights",-32f,-97.4f,64f,97.4f)
        if (level >= 6) picture(c,"reindeer-hat",-32f,-90f,64f,90f)
        c.restore()
    }

    fun takeoff(c: Canvas) {
        c.drawColor(0xff102756.toInt())
        val k = if (game.phase == ExpressMode.WON) 1f else min(1f,game.time/4)
        val ease = 1-(1-k).pow(2.2f)
        c.save()
        c.translate(450f,350f)
        c.scale(1.45f+k*.08f,1.45f+k*.08f)
        picture(c,"takeoff-bg",-456f,-350f,912f,700f)
        c.restore()
        c.save()
        c.translate(-145f+ease*966,522f-ease*445)
        c.rotate(-19f)
        val scale = 1.65f-ease*.99f
        c.scale(scale,scale)
        c.translate(-690f,-542f)
        team(c,12)
        c.restore()
        weather(c)
    }
}
