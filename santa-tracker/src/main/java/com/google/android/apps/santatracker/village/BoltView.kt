/* Google Santa Tracker Build & Bolt, Copyright 2020 Google LLC.
 * Native TV adaptation under Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.annotation.SuppressLint
import android.graphics.*
import android.view.View
import com.google.android.apps.santatracker.R
import kotlin.math.*

@SuppressLint("ViewConstructor")
internal class BoltView(context: VillageScreen, private val game: BoltGame,
                        private val syncAudio: () -> Unit) : View(context) {
    private val ui = context.ui
    private val art = BoltArt(context) { invalidate() }
    private val sans = Typeface.create(resources.getFont(R.font.sans),700,false)
    private val script = resources.getFont(R.font.lobster)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val yellow = 0xfff9d231.toInt()
    private val green = 0xff1a844b.toInt()
    private val purple = 0xff6f00ff.toInt()
    private val ink = 0xff10365a.toInt()
    private val white = Color.WHITE
    private val red = 0xffff0057.toInt()
    private var running = false
    private var lastTime = 0L
    private var lastDescription = ""
    private val players = listOf(ui["buildandbolt-player-one-label"],ui["buildandbolt-player-two-label"])
    private val modes = listOf(ui["buildandbolt-players-selection-one"],ui["buildandbolt-players-selection-two"])
    private val menu = listOf("resume","restart_game","unmute_sound","back_kitchen")
    private val target = game.levels.map { level ->
        val key = if (level.toy == "teddy") "teddybear" else level.toy
        val form = if (level.capacity > 1) "multiple" else "single"
        ui["buildandbolt-build-$key-$form"].replace("{{count}}",level.capacity.toString())
    }

    init {
        isFocusable = true
        isSoundEffectsEnabled = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }
    fun refresh(visible: Boolean) {
        running = visible
        if (!visible || !game.active) lastTime = 0
        if (visible) { describe(); invalidate() }
    }

    private fun choice(i: Int) = if (i == 2) ui[soundActionKey(game.muted)] else ui[menu[i]]
    private fun joinHint() = ui("bolt_join",players[game.missing])
    private fun description() = when (game.phase) {
        BoltPhase.SELECT -> ui["buildandbolt-players-selection"] + " · " + modes[if (game.two) 1 else 0]
        BoltPhase.JOIN -> joinHint()
        BoltPhase.HELP -> ui["buildandbolt-instructions-label"] + " · " + ui["bolt_controls"]
        BoltPhase.PAUSE -> ui["pause_label"] + " · " + choice(game.option)
        BoltPhase.READY -> target[game.index] + " · " + ui["buildandbolt-skip"]
        BoltPhase.PLAY -> target[game.index] + " · " + game.elves.joinToString(" · ") {
            players[it.id]+"  "+it.inventory.size+"/"+game.level.parts+"   "+it.delivered+"/"+game.level.capacity
        } + " · " + ui["bolt_controls"]
        BoltPhase.RESULT -> ui["score"] + " · " + game.elves.joinToString(" · ") {
            players[it.id]+"  "+game.scores[it.id].size
        } + " · " + ui[if (game.last) "playagain" else "next"]
        BoltPhase.EXIT -> ""
    }
    private fun describe() {
        val text = description()
        if (text != lastDescription) {
            lastDescription = text
            contentDescription = text
        }
    }

    override fun onDraw(canvas: Canvas) {
        val before = game.phase
        val now = System.nanoTime()
        if (running && game.active) {
            if (lastTime != 0L) game.advance(((now-lastTime)/1e9).coerceIn(0.0,.25))
            lastTime = now
            syncAudio()
            if (game.phase != before || game.frame%10 == 0) describe()
        }
        val scale = min(width/VW.toFloat(),height/VH.toFloat())
        canvas.drawColor(Color.BLACK)
        canvas.save()
        canvas.translate((width-VW*scale)/2,(height-VH*scale)/2)
        canvas.scale(scale,scale)
        canvas.clipRect(0,0,VW,VH)
        when (game.phase) {
            BoltPhase.SELECT, BoltPhase.JOIN -> selection(canvas)
            BoltPhase.HELP -> instructions(canvas)
            BoltPhase.RESULT -> score(canvas)
            BoltPhase.EXIT -> Unit
            else -> {
                art.board(canvas,game)
                counters(canvas)
                if (game.phase == BoltPhase.READY) walkthrough(canvas)
                if (game.phase == BoltPhase.PAUSE) pause(canvas)
            }
        }
        canvas.restore()
        if (running && game.active) postInvalidateOnAnimation() else lastTime = 0L
    }

    private fun label(c: Canvas, text: String, x: Float, y: Float, size: Float, max: Float,
                      color: Int = white, font: Typeface = sans) {
        p.color = color
        p.typeface = font
        p.textSize = size
        p.fitLabel(text,max)
        c.drawText(text,x,y-(p.descent()+p.ascent())/2,p)
    }
    private fun pill(c: Canvas, x: Float, y: Float, w: Float, h: Float, color: Int, r: Float = h/2) {
        p.color = color
        c.drawRoundRect(x-w/2,y-h/2,x+w/2,y+h/2,r,r,p)
    }
    private fun button(c: Canvas, text: String, y: Float, width: Float = 360f) {
        pill(c,800f,y+8,width+12,82f,0x33143740)
        pill(c,800f,y,width+12,82f,white)
        pill(c,800f,y,width,70f,red)
        label(c,text,800f,y,34f,width-44)
    }

    private fun selection(c: Canvas) {
        c.drawColor(yellow)
        val join = game.phase == BoltPhase.JOIN
        label(c,ui["buildandbolt-players-selection"],800f,104f,86f,1410f,green,script)
        for (i in 0..1) {
            val x = if (i == 0) 500f else 1100f
            val selected = game.two == (i == 1)
            val size = if (selected) 474f else 406f
            if (selected) {
                pill(c,x,436f,size+22,size+22,0xffdca20b.toInt())
                pill(c,x,425f,size+22,size+22,white)
            }
            art.image(c,if (i == 0) "player-selection-one" else "player-selection-two",x,425f,size)
            if (selected && !join) {
                pill(c,x,206f,192f,67f,red)
                label(c,"OK   "+ui["codeboogie-go"],x,206f,36f,164f)
            }
            label(c,modes[i],x,729f,43f,480f,green)
        }
        if (join) {
            pill(c,800f,825f,1150f,74f,purple)
            label(c,joinHint(),800f,825f,32f,1080f)
        } else label(c,"←   →    "+ui["select"]+"          "+ui["back"]+"   "+ui.destination("kitchen"),
            800f,826f,29f,1280f,ink)
    }

    private fun instructions(c: Canvas) {
        c.drawColor(yellow)
        label(c,ui["buildandbolt-instructions-label"],800f,98f,80f,1360f,green,script)
        art.image(c,"instructions/player01_elf",308f,379f,314f,410f)
        art.image(c,"instructions/player02_elf",1292f,379f,314f,410f)
        pill(c,800f,335f,555f,315f,green,48f)
        label(c,"↑",645f,259f,65f,90f)
        label(c,"←  ↓  →",645f,326f,50f,204f)
        pill(c,923f,290f,122f,122f,white)
        label(c,"OK",923f,290f,49f,105f,green)
        label(c,ui["buildandbolt-instructions-move-key"],643f,412f,31f,205f)
        label(c,ui["buildandbolt-instructions-action-key"],921f,412f,29f,260f)
        recipe(c,800f,572f,game.levels.first(),64f)
        label(c,ui["bolt_controls"],800f,678f,32f,1390f,ink)
        button(c,"OK   "+ui["codeboogie-go"],792f)
    }

    private fun recipe(c: Canvas, cx: Float, y: Float, level: BoltLevel, size: Float) {
        val width = size*1.72f
        var x = cx-level.parts*width/2
        for (part in 1..level.parts) {
            art.image(c,"toys/${level.toy}/$part",x,y,size)
            label(c,if (part == level.parts) "=" else "+",x+width/2,y,size*.53f,size*.65f,ink)
            x += width
        }
        art.image(c,"toys/${level.toy}/full",x,y,size*1.26f)
    }

    private fun counters(c: Canvas) {
        val urgent = game.seconds <= game.level.hurry
        val time = "%d:%02d".format(ui.locale,game.seconds/60,game.seconds%60)
        pill(c,800f,51f,198f,67f,if (urgent) red else purple)
        label(c,time,800f,50f,43f,163f)
        pill(c,324f,49f,330f,55f,0xdf10365b.toInt())
        label(c,ui["level"]+"  "+(game.index+1)+" / "+game.levels.size,324f,49f,25f,293f)
        pill(c,1276f,49f,330f,55f,0xdf10365b.toInt())
        label(c,ui["back"]+"   "+ui["pause_label"],1276f,49f,25f,294f)
        for (e in game.elves) {
            val x = if (game.two) (if (e.id == 0) 680f else 920f) else 800f
            val avatar = if (e.id == 0) "a" else "b"
            pill(c,x,847f,236f,66f,if (e.id==0) 0xff148ed5.toInt() else 0xffed285d.toInt())
            art.image(c,"players/$avatar/head",x-76,845f,56f)
            art.image(c,"toys/${game.level.toy}/full",x-6,845f,60f)
            label(c,"× "+(game.level.capacity-e.delivered),x+65,846f,33f,78f)
        }
        if (game.phase == BoltPhase.PLAY) {
            pill(c,334f,849f,459f,51f,0xdf10365b.toInt())
            pill(c,1266f,849f,459f,51f,0xdf10365b.toInt())
            label(c,ui["buildandbolt-instructions-action-key"].let { "OK   $it" },
                334f,849f,25f,426f,white)
            label(c,target[game.index],1266f,849f,28f,426f,white,script)
        }
    }

    private fun walkthrough(c: Canvas) {
        c.drawColor(0x730d2545)
        val n = game.countdown
        val shown = when (n) {
            -1 -> ui["level"]+" "+(game.index+1)
            0 -> ui["codeboogie-go"]
            else -> n.toString()
        }
        val stretch = if (n <= 0) 1f else .86f+.14f*sin((game.readyTicks%60)*PI.toFloat()/60)
        label(c,shown,800f,265f,(if (n < 0) 140f else 235f)*stretch,1080f,white,script)
        pill(c,800f,565f,945f,277f,purple,48f)
        label(c,target[game.index],800f,484f,53f,875f,white,script)
        pill(c,800f,607f,860f,132f,white,30f)
        recipe(c,800f,608f,game.level,91f)
        label(c,"OK   "+ui["buildandbolt-skip"],800f,756f,31f,900f)
    }

    private fun pause(c: Canvas) {
        c.drawColor(0xa0132441.toInt())
        pill(c,800f,451f,689f,626f,white,53f)
        label(c,ui["pause_label"],800f,229f,77f,570f,green,script)
        for (i in menu.indices) {
            val y = 349f+i*98
            val focused = game.option == i
            pill(c,800f,y,555f,79f,if (focused) red else 0xffe6f4f8.toInt())
            label(c,choice(i),800f,y,35f,510f,if (focused) white else ink)
        }
    }

    private fun score(c: Canvas) {
        c.drawColor(yellow)
        val tie = game.two && game.scores[0].size == game.scores[1].size
        val heading = when {
            !game.last -> ui["score"]
            tie -> ui["buildandbolt-result-tie"]
            else -> ui["buildandbolt-result-win"]
        }
        label(c,heading,800f,102f,86f,1410f,green,script)
        for (e in game.elves) {
            val x = if (!game.two) 800f else if (e.id == 0) 477f else 1123f
            val list = game.scores[e.id]
            val win = if (game.two) list.size >= game.scores[1-e.id].size
                else e.delivered == game.level.capacity
            val avatar = if (e.id == 0) "a" else "b"
            val expression = if (win) "win" else "lose"
            pill(c,x,385f,557f,385f,if (win) green else 0xffdb9c13.toInt(),52f)
            art.image(c,"players/$avatar/$expression",x-101f,364f,241f)
            label(c,list.size.toString(),x+137f,338f,151f,205f,white,script)
            label(c,players[e.id],x,514f,32f,503f)
            val step = min(70f,510f/list.size.coerceAtLeast(1))
            for ((i,item) in list.withIndex()) art.image(c,"toys/$item/full",
                x + (i-(list.size-1)*.5f)*step,642f,step*1.1f)
        }
        button(c,"OK   "+ui[if (game.last) "playagain" else "next"],783f,465f)
    }
}
