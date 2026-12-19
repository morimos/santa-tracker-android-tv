/* Google Santa Tracker Present Bounce, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC. Native Android TV adaptation under Apache-2.0.
 * See assets/legal for original sources, licenses and modifications. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.graphics.*
import android.view.Choreographer
import android.view.View
import com.google.android.apps.santatracker.R
import kotlin.math.*

@android.annotation.SuppressLint("ViewConstructor")
internal class BounceView(
    context: Context, private val game: BounceGame, private val audio: () -> Unit
) : View(context), Choreographer.FrameCallback {
    private val art = BounceArt(context)
    private val clock = Choreographer.getInstance()
    private var running = false
    private var last = 0L
    private var fraction = 0L
    private val script = resources.getFont(R.font.lobster)
    private val regular = resources.getFont(R.font.sans)
    private val bold = Typeface.create(regular,700,false)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val ink = 0xff173957.toInt()
    private val violet = 0xff7831a8.toInt()
    private val plum = 0xff48216e.toInt()
    private val pink = 0xffe00051.toInt()
    private val gold = 0xffffe353.toInt()
    private var seconds = -1
    private var timeText = ""
    private var points = "0"
    private var levelText = ""
    private var hint = ""
    private var options = emptyList<String>()
    private var angle = ""
    private var heading = ""
    private var partName = ""
    private var details = ""
    private val goal = resources.getString(R.string.toy_present_hint)

    fun refresh(visible: Boolean) {
        val play = visible && game.running
        if (play != running) {
            running = play
            if (running) {
                last = 0L
                clock.postFrameCallback(this)
            } else clock.removeFrameCallback(this)
        }
        options = game.choices
        levelText = "${game.number} / 10"
        points = game.score.toString()
        angle = "${game.draft?.degrees ?: 0}°"
        partName = game.draft?.tool?.title ?: game.selection?.tool?.title ?: game.tool?.title ?: "Abwurf"
        details = "Level ${game.number}    ·    $points Punkte"
        heading = when (game.mode) {
            BounceMode.PAUSE -> "Pause"
            BounceMode.ACTIONS -> partName
            BounceMode.FINISHED -> "Geschafft!"
            BounceMode.NEXT -> "Level ${game.number+1}"
            else -> "Geschenkeautomat"
        }
        hint = when (game.mode) {
            BounceMode.MOVE, BounceMode.ROTATE -> {
                val action = if (game.mode == BounceMode.ROTATE) "← →   Drehen   $angle" else "Pfeile   Verschieben · Für Tempo halten"
                val confirm = if (game.valid) "OK   Ablegen" else "Hier ist kein Platz"
                "$action        $confirm        Zurück   Abbrechen"
            }
            BounceMode.SELECT -> when {
                game.focus == game.dropSlot -> if (game.missed) "Daneben!     OK   Erneut abwerfen        ↓   Werkzeug wählen"
                    else "OK   Geschenk abwerfen        ↓   Werkzeug wählen        Zurück   Pause"
                game.tool != null -> "OK   $partName nehmen        Pfeile   Auswählen        ↑   Zum Abwurf        Zurück   Pause"
                else -> "OK   Bearbeiten        ← →   Auswählen        ↑   Zum Abwurf        Zurück   Pause"
            }
            BounceMode.NEXT -> "OK   Weiter"
            BounceMode.FINISHED -> "↑ ↓   Wählen        OK   Bestätigen        Zurück   Werkstatt"
            else -> "↑ ↓   Wählen        OK   Bestätigen        Zurück   Schließen"
        }
        contentDescription = if (options.isNotEmpty()) "$heading · ${options[game.choice]} · $details" else
            "$heading · $details · $partName · $hint" + (game.draft ?: game.selection)?.let {
                " · Position ${it.x}, ${it.y} · ${it.degrees}°" + if (it.tool == Tool.BELT)
                    (if (it.direction > 0) " · nach rechts" else " · nach links") else ""
            }.orEmpty()
        invalidate()
    }

    override fun doFrame(time: Long) {
        if (!running) return
        val mode = game.mode
        val wasMissed = game.missed
        if (last != 0L) fraction += (time-last).coerceIn(0L,250_000_000L)*60
        last = time
        while (fraction >= 1_000_000_000L && game.running) {
            fraction -= 1_000_000_000L
            game.tick()
        }
        audio()
        if (mode != game.mode || wasMissed != game.missed) refresh(true)
        if (running) {
            invalidate()
            clock.postFrameCallback(this)
        }
    }

    private fun box(c: Canvas,x: Float,y: Float,w: Float,h: Float,r: Float,color: Int) {
        paint.color = color
        c.drawRoundRect(x,y,x+w,y+h,r,r,paint)
    }
    private fun text(c: Canvas,value: String,x: Float,y: Float,size: Float,
                     font: Typeface = bold,color: Int = Color.WHITE) {
        paint.color = color
        paint.typeface = font
        paint.textSize = size
        c.drawText(value,x,y-(paint.ascent()+paint.descent())*.5f,paint)
    }
    private fun outline(c: Canvas,x: Float,y: Float,w: Float,h: Float,r: Float,
                        color: Int = Color.WHITE) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 12f
        box(c,x,y,w,h,r,ink)
        paint.strokeWidth = 6f
        box(c,x,y,w,h,r,color)
        paint.style = Paint.Style.FILL
    }

    override fun onDraw(canvas: Canvas) {
        canvas.save()
        canvas.scale(width/1920f,height/1080f)
        art.image(canvas,"wall",0f,0f,1920f)
        canvas.save()
        canvas.translate(246f,76f)
        art.board(canvas,game)
        if (game.focus == game.dropSlot) {
            outline(canvas,game.level.pipeX+42f,game.level.pipeY-43f,146f,146f,17f,gold)
        }
        for (i in game.parts.indices) {
            val focused = game.firstPart+i == game.focus
            if (!focused || game.draft == null) part(canvas,game.parts[i],focused,false)
        }
        game.draft?.let { part(canvas,it,true,true) }
        canvas.restore()
        tray(canvas)
        hud(canvas)
        if (options.isNotEmpty()) panel(canvas)
        else if (game.mode == BounceMode.NEXT) next(canvas)
        canvas.restore()
    }

    private fun part(c: Canvas,p: Part,focused: Boolean,editing: Boolean) {
        c.save()
        c.translate(p.x.toFloat(),p.y.toFloat())
        c.rotate(p.degrees.toFloat())
        val belt = p.tool == Tool.BELT
        val w = if (belt) 202f else 51f
        val h = if (belt) 47f else 56f
        val color = when {
            editing && !game.valid -> 0xffff3b43.toInt()
            editing -> gold
            else -> Color.WHITE
        }
        if (focused) {
            box(c,-w,-h,2*w,2*h,if (belt) h else 20f,if (editing && !game.valid) 0x66cc0011 else 0x3310304a)
            outline(c,-w,-h,2*w,2*h,if (belt) h else 20f,color)
        }
        art.tool(c,p.tool,game.ticks*p.direction,if (p == game.bouncing) game.springTime else 0)
        if (belt) {
            val direction = p.direction*1f
            paint.color = Color.WHITE
            paint.strokeWidth = 5f
            paint.strokeCap = Paint.Cap.ROUND
            for (i in -1..1) {
                val x = i * 22f
                c.drawLine(x-6f*direction,-9f,x+4f*direction,0f,paint)
                c.drawLine(x-6f*direction,9f,x+4f*direction,0f,paint)
            }
            paint.strokeCap = Paint.Cap.BUTT
        }
        if (focused) {
            if (game.mode == BounceMode.ROTATE) art.image(c,"rotate",w-30f,-h-21,52f)
            else if (editing) {
                for (i in -1..1 step 2) {
                    box(c,-13f,i*h-5,26f,10f,4f,color)
                    box(c,i*w-5,-13f,10f,26f,4f,color)
                }
            }
        }
        c.restore()
    }

    private fun tray(c: Canvas) {
        val n = game.firstPart
        if (n == 0) return
        val top = 540f-n*78
        box(c,49f,top+7,204f,n*156f,10f,0x44332e6e)
        box(c,44f,top,204f,n*156f,10f,0xffa333b8.toInt())
        art.image(c,"tray_lg_top",44f,top-34,204f)
        art.image(c,"tray_lg_bottom",44f,top+n*156-16,204f)
        if (game.springs > 0) slot(c,Tool.SPRING,top,game.springs,game.focus == game.springSlot)
        if (game.belts > 0) slot(c,Tool.BELT,top+156*game.beltSlot,game.belts,game.focus == game.beltSlot)
    }

    private fun slot(c: Canvas,type: Tool,top: Float,count: Int,focused: Boolean) {
        box(c,44f,top,204f,156f,10f,if (focused) violet else 0xffb757c5.toInt())
        if (focused && game.draft == null) outline(c,43f,top,206f,156f,13f,gold)
        c.save()
        c.translate(146f,top+67)
        val scale = if (type == Tool.BELT) .45f else .93f
        c.scale(scale,scale)
        art.tool(c,type,0)
        c.restore()
        text(c,type.title,146f,top+126,25f)
        box(c,207f,top-7,50f,50f,25f,plum)
        box(c,207f,top-11,50f,50f,25f,gold)
        text(c,count.toString(),232f,top+14,28f,bold,ink)
    }

    private fun hud(c: Canvas) {
        val t = game.ticks/60
        if (seconds != t) {
            seconds = t
            timeText = (t/60).toString()+":"+if (t%60<10) "0"+t%60 else t%60
        }
        box(c,56f,51f,319f,73f,38f,0x4026406e)
        box(c,56f,45f,319f,73f,38f,violet)
        text(c,"Geschenkeautomat",215f,79f,37f,script)
        // Leave the dispenser and its focus ring unobstructed when it starts on the right.
        c.save()
        if (game.level.pipeX > 1000f) c.translate(-612f,0f)
        box(c,1390f,36f,470f,86f,28f,0x4026406e)
        box(c,1390f,30f,470f,86f,28f,violet)
        metric(c,1468f,"PUNKTE",points)
        metric(c,1626f,"ZEIT",timeText)
        metric(c,1780f,"LEVEL",levelText)
        box(c,1548f,45f,2f,56f,0f,0x44ffffff)
        box(c,1703f,45f,2f,56f,0f,0x44ffffff)
        c.restore()
        if (options.isNotEmpty() || game.mode == BounceMode.NEXT) return
        if (game.ticks < 510 && game.number == 1 && game.parts.isEmpty() && game.draft == null &&
            !game.world.falling && !game.missed) {
            box(c,970f,188f,882f,68f,34f,0xe3173957.toInt())
            text(c,goal,1411f,222f,30f)
        }
        paint.typeface = bold
        paint.textSize = 28f
        val width = paint.measureText(hint) + 82
        box(c,960-width/2,978f,width,62f,31f,if (game.error>0) pink else 0xea173957.toInt())
        text(c,hint,960f,1009f,28f)
    }

    private fun metric(c: Canvas,x: Float,label: String,value: String) {
        text(c,label,x,54f,19f,bold,gold)
        text(c,value,x,87f,33f)
    }

    private fun next(c: Canvas) {
        c.drawColor(0x70062743)
        val elapsed = (105-game.transition).toFloat()
        val scale = min(1f,(min(elapsed,game.transition.toFloat())+3)/16f)
        c.save()
        c.translate(960f,540f)
        c.scale(scale,scale)
        box(c,-245f,-127f,490f,268f,100f,plum)
        box(c,-245f,-142f,490f,268f,100f,violet)
        text(c,"Treffer!",0f,-70f,45f,bold,gold)
        text(c,heading,0f,25f,98f,script)
        c.restore()
    }

    private fun panel(c: Canvas) {
        c.drawColor(0x9407213d.toInt())
        box(c,382f,222f,1156f,672f,62f,0x880e2133.toInt())
        box(c,382f,204f,1156f,672f,62f,violet)
        text(c,heading,664f,339f,if (heading.length>9) 58f else 77f,script)
        text(c,details,664f,423f,29f,bold,gold)
        val part = game.selection
        if (game.mode == BounceMode.ACTIONS && part != null) {
            c.save()
            c.translate(664f,607f)
            if (part.tool == Tool.SPRING) c.scale(1.7f,1.7f)
            art.tool(c,part.tool,0)
            c.restore()
        } else {
            art.image(c,"presentSquare1",525f,533f,128f)
            art.image(c,"presentBall0",644f,478f,160f)
        }
        val top = 505f-options.size*51f
        for (i in options.indices) {
            val y = top + i*102f
            val focus = i == game.choice
            box(c,959f,y+7,505f,80f,40f,0xff301058.toInt())
            if (focus) box(c,953f,y-6,517f,92f,46f,gold)
            box(c,959f,y,505f,80f,40f,if (focus) pink else plum)
            text(c,options[i],1211f,y+40f,32f)
        }
        text(c,hint,960f,806f,26f,regular)
    }
}
