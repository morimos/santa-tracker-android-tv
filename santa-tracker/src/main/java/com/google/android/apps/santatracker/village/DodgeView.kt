/* Google Santa Tracker Snow Dodgeball, Copyright 2025 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.annotation.SuppressLint
import android.graphics.*
import android.view.View
import com.airbnb.lottie.LottieCompositionFactory
import com.airbnb.lottie.LottieDrawable
import com.google.android.apps.santatracker.R
import kotlin.math.*

@SuppressLint("ViewConstructor")
internal class DodgeView(context: VillageScreen, private val game: DodgeGame,
                         private val syncAudio: () -> Unit) : View(context) {
    private val ui = context.ui
    private val sans = Typeface.create(resources.getFont(R.font.sans),700,false)
    private val script = resources.getFont(R.font.lobster)
    private val ink = 0xff173950.toInt()
    private val green = 0xff216948.toInt()
    private val gold = 0xfff4d03f.toInt()
    private val red = 0xffad263a.toInt()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val rect = RectF()
    private val ball = bitmap("snowball.webp")
    private val gifts = arrayOf("red","blue").map { color ->
        arrayOf(bitmap("gift_${color}_false.png"),bitmap("gift_${color}_true.png"))
    }
    private val tint = Paint().apply { colorFilter = PorterDuffColorFilter(0x99ff2626.toInt(),PorterDuff.Mode.SRC_ATOP) }
    private val actors = arrayOfNulls<LottieDrawable>(6)
    private val stripes = intArrayOf(0xff165b33.toInt(),0xff187f42.toInt(),0xffe50000.toInt(),0xff38985e.toInt(),
        0xfff8b229.toInt(),0xff5db383.toInt(),0xff91060d.toInt(),0xff187f42.toInt(),0xff165b33.toInt())
    private var running = false
    private var lastTime = 0L
    private var demo = 0f
    private var level = ""

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        val paths = arrayOf("bolt/players/a","snowdodgeball/players/b")
        for (team in paths.indices) for (face in DodgeFace.entries) {
            val file = paths[team] + "/" + face.name.lowercase() + ".json"
            LottieCompositionFactory.fromAsset(context.applicationContext,file)
                .addFailureListener { android.util.Log.e("SnowDodgeball",file,it) }
                .addListener { composition ->
                    actors[team * 3 + face.ordinal] = LottieDrawable().apply {
                        enableMergePathsForKitKatAndAbove(true)
                        setComposition(composition)
                        setBounds(0,0,intrinsicWidth,intrinsicHeight)
                    }
                    invalidate()
                }
        }
    }

    private fun bitmap(name: String) = context.assets.open("snowdodgeball/$name").use {
        requireNotNull(BitmapFactory.decodeStream(it))
    }

    private fun options() = if (game.phase == DodgePhase.PAUSE) {
        listOf(ui["resume"],ui["restart_game"],ui[if (game.muted) "unmute_sound" else "mute_sound"],ui["back_footer"])
    } else listOf(ui[if (game.nextLevel) "next" else "playagain"],ui["back_footer"])

    private fun title() = ui[when {
        game.phase == DodgePhase.PAUSE -> "pause_label"
        game.won -> "snowdodgeball_match_won"
        else -> "snowdodgeball_match_lost"
    }]

    private fun describe() {
        level = ui["level"] + "  " + game.level + " / 3"
        val detail = when (game.phase) {
            DodgePhase.INTRO -> ui["dodge_controls"] + " · OK " + ui["start"]
            DodgePhase.PLAY -> level + " · " + (5 - game.taken).coerceAtLeast(0) + " – " +
                (5 - game.hits).coerceAtLeast(0) + " · " + ui[if (game.attacking) "dodge_throw" else "dodge_evade"] +
                " · " + (game.selected % 3 + 1) + " · " + game.ammo
            DodgePhase.PAUSE -> title() + " · " + options()[game.focus]
            DodgePhase.RESULT -> title() + " · " + level + " · " + ui["snowdodgeball_stats_hits"] + " " +
                game.taken + " · " + ui["snowdodgeball_stats_throws"] + " " + game.thrown + " · " +
                ui["snowdodgeball_stats_accuracy"] + " " + game.accuracy + "% · " + options()[game.focus]
            DodgePhase.EXIT -> ""
        }
        contentDescription = ui["scene_snowdodgeball"] + " · " + detail
    }

    fun refresh(visible: Boolean) {
        running = visible
        if (!visible || !game.active) lastTime = 0L
        describe()
        syncAudio()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val intro = game.phase == DodgePhase.INTRO
        if (running && (game.active || intro)) {
            val now = System.nanoTime()
            val dt = if (lastTime == 0L) 0.0 else ((now - lastTime) / 1e9).coerceIn(0.0,.25)
            lastTime = now
            if (intro) demo = (demo + dt.toFloat()) % 3f
            else {
                val hits = game.hits
                val damage = game.taken
                val ammo = game.ammo
                game.advance(dt)
                if (hits != game.hits || damage != game.taken || ammo != game.ammo) describe()
                if (!game.active) { lastTime = 0L; syncAudio() }
            }
        }
        val scale = min(width / 1920f,height / 1080f)
        canvas.drawColor(Color.BLACK)
        canvas.save()
        canvas.translate((width - scale * 1920) / 2,(height - scale * 1080) / 2)
        canvas.scale(scale,scale)
        canvas.clipRect(0,0,1920,1080)
        when (game.phase) {
            DodgePhase.INTRO -> tutorial(canvas)
            DodgePhase.RESULT -> menu(canvas)
            DodgePhase.PLAY, DodgePhase.PAUSE -> {
                arena(canvas)
                if (!game.active) menu(canvas)
            }
            DodgePhase.EXIT -> Unit
        }
        canvas.restore()
        if (running && (game.active || intro)) postInvalidateOnAnimation()
    }

    private fun label(c: Canvas, text: String, x: Float, y: Float, size: Float, width: Float,
                      color: Int = ink, font: Typeface = sans) {
        paint.color = color
        paint.typeface = font
        paint.textSize = size
        val length = paint.measureText(text)
        if (length > width) paint.textSize = size * width / length
        c.drawText(text,x,y - (paint.ascent() + paint.descent()) / 2,paint)
    }

    private fun box(c: Canvas, x: Float, y: Float, width: Float, height: Float, color: Int, r: Float = 28f) {
        paint.color = color
        c.drawRoundRect(x - width/2,y - height/2,x + width/2,y + height/2,r,r,paint)
    }

    private fun button(c: Canvas, text: String, y: Float, selected: Boolean) {
        if (selected) {
            box(c,960f,y + 9f,706f,98f,0xff144c37.toInt(),50f)
            box(c,960f,y,706f,98f,Color.WHITE,50f)
        }
        box(c,960f,y,if (selected) 696f else 624f,if (selected) 88f else 82f,
            if (selected) green else 0xfff8faf2.toInt(),46f)
        label(c,text,960f,y,42f,570f,if (selected) Color.WHITE else green)
    }

    private fun image(c: Canvas, bitmap: Bitmap, x: Float, y: Float, size: Float) {
        val scale = size / (2 * max(bitmap.width,bitmap.height))
        val w = bitmap.width * scale
        val h = bitmap.height * scale
        rect.set(x - w,y - h,x + w,y + h)
        paint.color = Color.WHITE
        c.drawBitmap(bitmap,null,rect,paint)
    }

    private fun ring(c: Canvas, x: Float, y: Float, radius: Float, blocked: Boolean = false) {
        paint.style = Paint.Style.STROKE
        paint.color = ink
        paint.strokeWidth = 9f
        c.drawCircle(x,y,radius,paint)
        paint.color = if (blocked) 0xffff4242.toInt() else gold
        paint.strokeWidth = 5.5f
        c.drawCircle(x,y,radius,paint)
        paint.style = Paint.Style.FILL
    }

    private fun actor(c: Canvas, x: Float, y: Float, opponent: Boolean, face: DodgeFace, frame: Int,
                      flip: Boolean = false, size: Float = 120f, holding: Boolean = false, tilt: Float = 0f,
                      flash: Boolean = false) {
        val sprite = actors[(if (opponent) 3 else 0) + face.ordinal] ?: return
        c.save()
        c.translate(x,y - size * .25f + tilt * 6f)
        val factor = (1 + tilt * .05f) * size / 120
        c.scale(if (flip) -factor else factor,factor)
        c.rotate((if (flip) 15f else -15f) * tilt)
        if (holding && face == DodgeFace.BACK) image(c,ball,0f,-6f,24f)
        if (flash) c.saveLayer(-65f,-65f,65f,65f,tint)
        c.save()
        val scale = 120f / max(sprite.intrinsicWidth,sprite.intrinsicHeight)
        c.scale(scale,scale)
        c.translate(-sprite.intrinsicWidth * .5f,-sprite.intrinsicHeight * .5f)
        sprite.frame = frame
        sprite.draw(c)
        c.restore()
        if (flash) c.restore()
        if (holding && face == DodgeFace.FRONT) image(c,ball,0f,36f,24f)
        if (holding && face == DodgeFace.SIDE) image(c,ball,30f,12f,24f)
        c.restore()
    }

    /** Replace the pointer screenshots with looping examples of a single remote action. */
    private fun tutorial(c: Canvas) {
        c.drawColor(gold)
        label(c,ui["scene_snowdodgeball"],960f,136f,102f,1650f,green,script)
        label(c,ui["dodge_select"],960f,252f,44f,1430f,green)
        for (x in listOf(644f,1276f)) {
            box(c,x,554f,590f,446f,0x293f3221)
            box(c,x,542f,590f,446f,Color.WHITE)
        }
        val flight = ((demo - .75f) / .95f).coerceIn(0f,1f)
        val dodge = ((demo - 1.15f) / .16f).coerceIn(0f,1f)
        val x = 660f - 136 * dodge
        actor(c,x,544f,false,DodgeFace.SIDE,10 + (demo * 20).toInt() % 21,true,186f)
        ring(c,x,508f,86f)
        if (demo < 1.85f) image(c,ball,660f,365f + flight * 258f,42f)
        label(c,ui["dodge_evade"],644f,687f,39f,515f)
        actor(c,1390f,450f,true,DodgeFace.FRONT,0,flash = demo in 1.7f..1.94f)
        ring(c,1390f,420f,58f)
        actor(c,1162f,617f,false,DodgeFace.BACK,if (demo < .75f) 40 else 0,size = 146f,
            tilt = (1f - abs(demo - .82f) / .15f).coerceAtLeast(0f))
        if (demo < 1.7f) image(c,ball,1162f + flight * 228f,540f - flight * 105f,37f)
        label(c,ui["dodge_throw"],1276f,687f,39f,515f)
        button(c,"OK    " + ui["start"],899f,true)
    }

    private fun arena(c: Canvas) {
        c.save()
        c.rotate(45f)
        for (i in 0..71) {
            paint.color = stripes[i % stripes.size]
            c.drawRect(i * 30f,-1450f,(i + 1) * 30f + 1f,1470f,paint)
        }
        c.restore()
        c.save()
        c.translate(360f,90f)
        box(c,600f,454f,1214f,915f,0x33123131,8f)
        paint.color = Color.WHITE
        c.drawRect(0f,0f,1200f,900f,paint)
        paint.color = 0x26000000
        paint.strokeWidth = 2f
        c.drawLine(0f,450f,1200f,450f,paint)
        for (b in game.balls) image(c,ball,b.x,b.y,26f)
        for (e in game.elves) {
            val tilt = if (e.hit > 0) 0f else (1f - abs(e.throwing - 9) / 9f).coerceAtLeast(0f)
            actor(c,e.x,e.y,e.opponent,e.face,e.frame,e.flip,holding = e.holding,tilt = tilt,flash = e.hit in 4..9 || e.hit in 16..21)
        }
        val elf = game.elves[game.selected]
        ring(c,elf.x,elf.y - 22f,52f,game.blocked > 0)
        for (team in 0..1) {
            val remaining = 5 - if (team == 0) game.hits else game.taken
            val y = if (team == 0) 31f else 869f
            val flash = game.elves.maxOf { if (it.opponent == (team == 0)) it.hit else 0 }
            for (i in 0..4) {
                val size = if (i == remaining && flash > 12) 40f + (6 - abs(flash - 18)) * 2f else 40f
                image(c,gifts[team][if (i < remaining) 1 else 0],31f + 45f * i,y,size)
            }
        }
        c.restore()
        box(c,239f,540f,210f,76f,ink,35f)
        label(c,level,239f,540f,33f,178f,Color.WHITE)
        val available = game.ammo
        box(c,1661f,540f,160f,76f,if (game.blocked > 0 && game.attacking) red else ink,40f)
        for (i in 0..2) {
            val x = 1617f + 44f * i
            if (i < available) image(c,ball,x,540f,40f)
            else {
                paint.color = 0x66ffffff
                c.drawCircle(x,540f,16f,paint)
            }
        }
        box(c,960f,1016f,1572f,69f,ink,36f)
        label(c,ui["dodge_controls"],960f,1016f,34f,1494f,Color.WHITE)
    }

    private fun menu(c: Canvas) {
        val paused = game.phase == DodgePhase.PAUSE
        if (paused) {
            c.drawColor(0x88172a38.toInt())
            box(c,960f,540f,1000f,882f,gold,48f)
        } else c.drawColor(gold)
        label(c,title(),960f,219f,94f,if (paused) 910f else 1500f,if (!paused && !game.won) red else green,script)
        label(c,level,960f,330f,41f,800f,green)
        if (!paused) {
            box(c,960f,534f,980f,302f,0x19000000)
            val labels = listOf("snowdodgeball_stats_hits","snowdodgeball_stats_throws","snowdodgeball_stats_accuracy")
            val values = listOf(game.taken.toString(),game.thrown.toString(),game.accuracy.toString() + "%")
            for (i in 0..2) {
                label(c,ui[labels[i]],880f,447f + 86 * i,40f,710f,0xff5d4037.toInt())
                label(c,values[i],1330f,447f + 86 * i,48f,162f,Color.WHITE)
            }
        }
        options().forEachIndexed { index, text ->
            button(c,text,(if (paused) 458f else 789f) + 127 * index,game.focus == index)
        }
    }
}
