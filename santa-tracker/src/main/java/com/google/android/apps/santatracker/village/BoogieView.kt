/* Google Santa Tracker Code Boogie. Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC. Native Android TV adaptation under Apache-2.0.
 * See assets/legal for the upstream files and changes. */
package com.google.android.apps.santatracker.village

import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import kotlin.math.max
import kotlin.math.min

@android.annotation.SuppressLint("ViewConstructor")
internal class BoogieView(ctx: VillageScreen, private val game: BoogieGame) : View(ctx) {
    private val ui = ctx.ui
    private val art = BoogieArt(ctx)
    private val lab = CodeLabArt(ctx)
    private val white = Color.WHITE
    private val yellow = 0xffffda54.toInt()
    private val ink = 0xff273272.toInt()
    private val words = mapOf(false to ui["codeboogie-mode-dance-class"], true to ui["codeboogie-mode-freestyle"])
    private val modeName get() = words.getValue(game.freestyle)
    private val gameTitle get() = if (game.freestyle) modeName else modeName + "   " + (game.level+1) + " / 9"
    private val cue get() = if (game.demo) "OK   " + ui["codeboogie-your-turn"] else "OK   " + ui["pause_label"]

    fun close() { art.close() }

    private fun label(block: CodeBlock): String = if (block.kind == 'R') ui("repeat_label",block.count)
        else ui[block.kind.boogieLabel()]

    private fun name(option: BoogieOption) = ui[when (option) {
        BoogieOption.RESUME -> "resume"
        BoogieOption.DEMO -> "codeboogie-watch-closely"
        BoogieOption.RESTART -> "restart_game"
        BoogieOption.SOUND -> if (game.muted) "unmute_sound" else "mute_sound"
        BoogieOption.CHOOSE -> "codeboogie-choose-game-mode"
        BoogieOption.LEAVE -> "back_disco"
    }]

    private fun choices(): List<String> = when (game.mode) {
        BoogieMode.OPTIONS -> game.options.map(::name)
        BoogieMode.ACTION -> game.actions.map { ui[it.titleKey] }
        BoogieMode.RESULT -> when {
            !game.won -> listOf(ui["codelab-try-again"])
            game.freestyle -> listOf(ui["codeboogie-keep-dancing"])
            else -> listOf(ui[if (game.level == game.lessons.lastIndex) "codeboogie-back-to-start"
                else "codeboogie-next-dance"],ui["codelab-try-again"])
        }
        else -> emptyList()
    }

    private fun value() = if (game.editKind == 'R') ui("repeat_label",game.editCount)
        else ui[game.editKind.boogieLabel()]

    private fun feedback() = boogieFeedback(ui[game.result], game.lesson.ideal)

    fun refresh() {
        val focus = when (game.mode) {
            BoogieMode.CHOOSE -> ui["codeboogie-choose-game-mode"] + " · " + modeName
            BoogieMode.TOOLS -> ui["tools"] + " · " + ui[game.lesson.tools[game.tool].boogieLabel()]
            BoogieMode.PROGRAM, BoogieMode.MOVE -> ui["program"] + " · " + (game.row+1) + " · " +
                (game.rows[game.row].block?.let(::label) ?: ui["insert"])
            BoogieMode.VALUE -> ui["edit"] + " · " + value()
            BoogieMode.START -> ui["start"]
            BoogieMode.OPTIONS -> ui["pause_label"] + " · " + choices()[game.option]
            BoogieMode.ACTION -> choices()[game.option]
            BoogieMode.RUN -> ui[checkNotNull(game.current).title] + " · " + cue
            BoogieMode.RESULT -> feedback() + " · " + choices()[game.option]
        }
        contentDescription = ui["scene_codeboogie"] + " · " +
            (if (game.mode == BoogieMode.CHOOSE) "" else "$gameTitle · ") + focus +
            if (game.hint.isNotEmpty()) " · " + ui[game.hint] else ""
        invalidate()
    }

    override fun onDraw(canvas: Canvas) = with(canvas) {
        save()
        scale(width/1600f,width/1600f)
        drawColor(0xff3f4da1.toInt())
        if (game.mode == BoogieMode.CHOOSE) {
            choose(this)
        } else {
            stage(this)
            editor(this)
            when (game.mode) {
                BoogieMode.RESULT -> result(this)
                BoogieMode.OPTIONS, BoogieMode.ACTION, BoogieMode.VALUE -> overlay(this)
                else -> Unit
            }
        }
        restore()
        Unit
    }

    private fun choose(c: Canvas) = with(lab) {
        box(c,0f,0f,1600f,150f,0f,0xff35428f)
        text(c,ui["scene_codeboogie"],800f,78f,84f,1350f,script)
        text(c,ui["codeboogie-choose-game-mode"],800f,204f,41f,1300f)
        for (i in 0..1) {
            val free = i == 1
            val selected = game.freestyle == free
            val x = 515f+i*570f
            val size = if (selected) 386f else 342f
            art.draw(c,if (free) "mode-freestyle" else "mode-class",x,466f,size,size)
            button(c,words.getValue(free),x,723f,468f,74f,selected)
        }
        text(c,"←   →     " + ui["select"] + "         OK    " + ui["codeboogie-go"] +
            "         ↩    " + ui["back_disco"],800f,824f,28f,1380f,sans)
    }

    private fun button(c: Canvas, title: String, x: Float, y: Float, w: Float, h: Float, selected: Boolean) = with(lab) {
        val left = x-w/2
        val top = y-h/2
        box(c,left,top+7,w,h,h/2,if (selected) 0xffd98909 else 0xff273272)
        box(c,left,top,w,h,h/2,if (selected) 0xffffcf28 else 0xff5969c8)
        if (selected) box(c,left,top,w,h,h/2,0xffffffff,4f)
        text(c,title,x,y,32f,w-46,bold,if (selected) ink else white)
    }

    private fun stage(c: Canvas) = with(lab) {
        c.save()
        c.clipRect(690f,0f,1600f,819f)
        art.stage(c,game)
        c.restore()
        val item = game.current
        val title = when {
            item != null -> ui[item.title]
            game.freestyle -> ui["codeboogie-get-dancing"]
            else -> ui["codeboogie-your-turn"]
        }
        box(c,790f,43f,710f,93f,46f,0xcb242e6e)
        text(c,title,1145f,85f,60f,645f,script)
        if (item?.count == true) {
            val number = (game.beat.toInt()%4+1).toString()
            box(c,1088f,164f,114f,114f,57f,0xea35428f)
            text(c,number,1145f,217f,92f,100f,script)
        }
        val count = if (game.running) min(game.bar + 1,game.routine.size) else 0
        val moves = if (game.running) game.routine.take(count).mapNotNull { it.move }
            else if (!game.freestyle && game.level < 2) game.lesson.steps.toList() else emptyList()
        val slots = min(moves.size,4)
        repeat(slots) {
            val i = moves.size - slots + it
            val x = 1145f+(it-(slots-1)/2f)*122f
            box(c,x-54f,671f,108f,105f,16f,0xda35428f)
            box(c,x-54f,671f,108f,105f,16f,if (i == moves.lastIndex && game.running) 0xffffda54 else 0x99ffffff,3f)
            art.draw(c,"tile"+moves[i],x,711f,86f,68f)
            text(c,(i+1).toString(),x,756f,24f,85f)
        }
    }

    private fun piece(c: Canvas, kind: Char, title: String, x: Float, y: Float, w: Float,
                      selected: Boolean, tool: Boolean = false) = with(lab) {
        val color = if (kind == 'R') 0xff008b9b else 0xff9a459f
        val h = if (tool) 63f else 59f
        joint(c,x,y+4,w,h,true,true,if (kind == 'R') 0xff00566b else 0xff642e82)
        joint(c,x,y,w,h,true,true,color)
        art.draw(c,"block$kind",x+37,y+h/2+2,58f,50f)
        text(c,title,x+w/2+29,y+h/2+2,25f,w-82)
        if (selected) focus(c,x,y,w,h+4)
    }

    private fun editor(c: Canvas) = with(lab) {
        val mode = game.mode
        box(c,0f,0f,285f,819f,0f,0xff3f4da1)
        box(c,285f,0f,405f,819f,0f,0xff303c87)
        text(c,ui["scene_codeboogie"],152f,72f,42f,224f,script)
        text(c,gameTitle,489f,72f,29f,355f)
        game.lesson.tools.forEachIndexed { i,k ->
            piece(c,k,ui[k.boogieLabel()],54f,122f+i*84,211f,mode == BoogieMode.TOOLS && game.tool == i,true)
        }
        joint(c,308f,119f,354f,53f,false,true,0xffe86023)
        text(c,ui["codelab-block-whenrun"],485f,146f,26f,318f)
        val active = game.current?.block
        val cursor = if (active == null) game.row else game.rows.indexOfFirst { it.block === active }
        val first = (cursor-4).coerceIn(0,max(0,game.rows.size-8))
        val end = min(first+8,game.rows.size)
        for (i in first until end) {
            val slot = game.rows[i]
            val block = slot.block
            val x = 308f+slot.depth*26
            val y = 180f+(i-first)*62
            val w = 662f-x
            val selected = !game.running && mode !in setOf(BoogieMode.TOOLS,BoogieMode.START) && i == game.row
            repeat(slot.depth) { j -> box(c,312f+j*26,y,10f,64f,4f,0xff0a9eb2) }
            if (block != null) {
                piece(c,block.kind,label(block),x,y,w,selected || active === block)
            } else {
                box(c,x,y+6,w,49f,12f,0xff4859b2)
                text(c,"+  "+ui["insert"],x+w/2,y+31,23f,w-20,sans)
                if (selected) focus(c,x,y+6,w,49f)
            }
            if ((mode == BoogieMode.TOOLS || mode == BoogieMode.MOVE) && i == game.row) {
                box(c,x,y-1,w,5f,2f,0xffffda54)
            }
        }
        if (game.rows.size > 8) {
            box(c,678f,183f,5f,486f,2f,0x557c8af7)
            box(c,678f,183f+486f*first/game.rows.size,5f,486f*8/game.rows.size,2f,0xffffda54)
        }
        val play = if (game.running) ui["pause_label"] else ui["start"]
        button(c,play,485f,747f,292f,69f,mode == BoogieMode.START)
        box(c,0f,819f,1600f,81f,0f,0xff1d275f)
        val info = when {
            game.hint.isNotEmpty() -> ui[game.hint]
            mode == BoogieMode.MOVE -> ui["move"] + "   ·   " + label(checkNotNull(game.moving)) +
                "      ↕    OK   " + ui["insert"] + "      ↩   " + ui["cancel"]
            game.running -> gameTitle
            else -> ui["boogie_controls"]
        }
        text(c,info,if (game.running) 352f else 800f,857f,27f,if (game.running) 600f else 1460f,sans)
        if (game.running) text(c,cue,1145f,857f,30f,810f,bold,yellow)
    }

    private fun overlay(c: Canvas) = with(lab) {
        c.drawColor(0xa0111942.toInt())
        val editing = game.mode == BoogieMode.VALUE
        val list = choices()
        val h = if (editing) 306f else 153f+list.size*89
        val top = (900-h)/2
        box(c,430f,top,740f,h,42f,0xff3f4da1)
        val title = when (game.mode) {
            BoogieMode.ACTION -> label(checkNotNull(game.rows[game.row].block))
            BoogieMode.VALUE -> ui["edit"]
            else -> ui["pause_label"]
        }
        text(c,title,800f,top+62,58f,647f,script)
        if (editing) {
            button(c,"‹    " + value() + "    ›",800f,top+160,586f,76f,true)
            text(c,"OK   " + ui["confirm"] + "      ↩   " + ui["cancel"],800f,top+254,26f,620f)
        } else list.forEachIndexed { i,s ->
            button(c,s,800f,top+154+i*89,598f,67f,i == game.option)
        }
    }

    private fun result(c: Canvas) = with(lab) {
        c.drawColor(0xec3f49a3.toInt())
        text(c,ui[if (game.won) "codeboogie-nice-moves" else "codelab-oops"],800f,110f,76f,1370f,script)
        text(c,feedback(),800f,207f,35f,1390f,sans)
        art.draw(c,if (game.won) "success" else "failure",800f,455f,450f,380f)
        game.expected?.let {
            box(c,1048f,292f,167f,148f,24f,0xff9a459f)
            art.draw(c,"block$it",1131f,366f,138f,121f)
        }
        val list = choices()
        list.forEachIndexed { i,s ->
            button(c,s,800f+(i-(list.size-1)/2f)*522f,744f,492f,78f,i == game.option)
        }
    }
}
