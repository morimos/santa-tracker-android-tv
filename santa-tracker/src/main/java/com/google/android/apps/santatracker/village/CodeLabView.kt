/* Google Santa Tracker Code Lab, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC. Native Android TV adaptation under Apache-2.0.
 * See assets/legal for the upstream files and changes. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.View
import com.google.android.apps.santatracker.R
import kotlin.math.min

@android.annotation.SuppressLint("ViewConstructor")
internal class CodeLabView(ctx:Context,private val g:CodeLabGame):View(ctx) {
    private val art=CodeLabArt(ctx)
    private val objective=ctx.getString(R.string.science_code_hint)
    private var active=false
    private var last=0L
    private var age=0L
    private var level=g.level
    private val triangle=Path().apply { moveTo(1045f,738f); lineTo(1045f,782f); lineTo(1079f,760f); close() }
    private val directions=mapOf('N' to "north",'W' to "west",'E' to "east",'S' to "south")
    private fun word(id:String)=art.words.getString(id)
    private fun direction(d:Char)=word("block-move"+directions.getValue(d))
    private fun name(b:CodeBlock)=when(b.kind) {
        'R' -> b.count.toString()+" "+word("block-repeat-times")+" wiederholen"
        'J' -> word("block-jump-length")+" "+b.count+"   ·   "+direction(b.direction)
        else -> direction(b.kind)
    }
    private fun palette(k:Char)=when(k) {
        'R' -> "Wiederholen"
        'J' -> "Springen"
        else -> direction(k)
    }
    private val clock=object:Runnable {
        override fun run() {
            if(!active) return
            val now=SystemClock.uptimeMillis()
            val delta=(now-last).coerceIn(0,100)
            last=now
            age+=delta
            val before=g.mode
            g.advance(delta)
            if(before!=g.mode) changed()
            else {
                invalidate()
                if(g.mode==LabMode.RUN || (g.level==3 && age<2850)) postOnAnimationDelayed(this,16)
            }
        }
    }
    fun playing(value:Boolean) {
        if(value==active) return
        active=value
        if(value) changed() else removeCallbacks(clock)
    }
    fun changed() {
        if(g.level!=level) { level=g.level; age=0 }
        removeCallbacks(clock)
        last=SystemClock.uptimeMillis()
        if(active && (g.mode==LabMode.RUN || (level==3 && age<2850))) postOnAnimation(clock)
        contentDescription="Code-Labor · Aufgabe "+g.level+" · "+help()
        invalidate()
    }
    override fun onDetachedFromWindow() { playing(false); super.onDetachedFromWindow() }

    override fun onDraw(canvas:Canvas) = with(art) {
        canvas.save()
        val scale=width/1600f
        canvas.scale(scale,scale)
        canvas.drawColor(0xff364189.toInt())
        val strip=if(g.puzzle) 318f else 284f
        box(canvas,0f,0f,strip,900f,0f,0xff3f4da1)
        val right=if(g.puzzle) 1600f else 1056f
        text(canvas,"Code-Labor",strip/2,69f,44f,strip-48,script)
        box(canvas,right-245,40f,208f,56f,28f,0xff263571)
        text(canvas,"Aufgabe "+g.level+" / "+(g.mazes.size+2),right-141,67f,24f,188f)
        if(g.puzzle) puzzles(canvas) else workspace(canvas)
        when(g.mode) {
            LabMode.RESULT -> result(canvas)
            LabMode.OPTIONS,LabMode.ACTION,LabMode.VALUE -> dialog(canvas)
            else -> {
                box(canvas,40f,817f,right-138f,55f,27f,0xe5212a67)
                text(canvas,help(),(right-58)/2,844f,23f,right-180,sans)
            }
        }
        canvas.restore()
    }

    private fun help():String {
        if(g.hint.isNotEmpty()) return g.hint
        return when(g.mode) {
            LabMode.PIECES -> if(g.pieces.none { it<0 }) "Tausche zwei Teile.    ↑ ↓  Teil wählen      OK  Aufnehmen      Zurück  Menü"
                else "↑ ↓  Teil wählen      OK  Aufnehmen      Zurück  Menü"
            LabMode.PLACE -> "↑ ↓  Platz wählen      OK  Ablegen      Zurück  Abbrechen"
            LabMode.TOOLS -> "↑ ↓  Block wählen      OK  Einfügen      →  Programm      Zurück  Menü"
            LabMode.PROGRAM -> if(g.rows[g.row].block==null)
                "↑ ↓  Zeile wählen      OK  Block wählen      ←  Blöcke      →  Start"
                else "↑ ↓  Zeile wählen      OK  Bearbeiten      ←  Blöcke      →  Start"
            LabMode.START -> "OK  Starten      ←  Programm      ↓  Spielmenü"
            LabMode.MOVE -> "↑ ↓  Position wählen      OK  Ablegen      Zurück  Abbrechen"
            LabMode.VALUE -> "Wert einstellen"
            LabMode.ACTION -> "Block bearbeiten"
            LabMode.RUN -> "Schritt "+min(g.step+1,g.run.steps.size)+" von "+g.run.steps.size+"      OK  Stopp"
            LabMode.RESULT -> if(g.run.won) word("great") else word("oops")
            LabMode.OPTIONS -> "Spielmenü"
        }
    }

    private fun puzzles(c:Canvas)=with(art) {
        val picture=png("puzzle-"+g.level)
        val color=if(g.level==1) 0xff9a51a0 else 0xff25baa3
        val n=g.pieces.size
        val h=300f/n
        val cx=956f
        text(c,if(g.level==1) "Setze das Rentier zusammen" else "Setze den Wichtel zusammen",
            cx,134f,43f,960f,script)
        val top=202f
        val part=495f/n
        val width=330f
        val left=cx-width/2
        box(c,left,top,width,495f,15f,color)
        box(c,left,top,width,495f,15f,0x92364189)
        image(c,"puzzle-"+g.level,left,top,width,495f,91)
        for(i in 0 until n) {
            val y=top+part*i
            val picked=g.pieces[i]
            if(picked>=0 && !(g.mode==LabMode.PLACE && picked==g.piece)) {
                val index=n-1-picked
                joint(c,left,y,width,part,index!=0 || n==3,index!=n-1 || n==3,
                    color,picture,index*part,495f)
            }
            if(i!=0) box(c,left,y-1,width,2f,0f,0x66364189)
        }
        for(i in 0 until n) {
            val y=177f+i*(h+51f)
            val index=n-1-i
            val dim=i in g.pieces || (g.mode==LabMode.PLACE && i==g.piece)
            joint(c,59f,y,200f,h,index!=0 || n==3,index!=n-1 || n==3,color,
                picture,index*h,300f,if(dim) 87 else 255)
            if(g.mode==LabMode.PIECES && i==g.piece) focus(c,56f,y-3,206f,h+17)
        }
        if(g.mode==LabMode.PLACE) {
            val i=n-1-g.piece
            val y=top+g.slot*part
            box(c,left-7,y+6,width+14,part+16,16f,0x550d1540)
            joint(c,left,y,width,part,i!=0 || n==3,i!=n-1 || n==3,color,picture,i*part,495f)
            focus(c,left-4,y-4,width+8,part+14)
            text(c,"›",left-49,y+part/2,78f,54f,bold,0xffffda54.toInt())
        }
        val count=g.pieces.count { it>=0 }
        text(c,"$count von $n Teilen",cx,760f,24f,470f,sans)
    }

    private fun block(c:Canvas,k:Char,label:String,x:Float,y:Float,w:Float,selected:Boolean,
                      mini:Boolean=false)=with(art) {
        val color=when(k) { 'R','J' -> 0xff0099c0; else -> 0xff9a51a0 }
        val h=if(mini) 68f else 61f
        joint(c,x,y+5,w,h,!mini,!mini,0xff222d6a)
        joint(c,x,y,w,h,!mini,!mini,color)
        fit(c,"block-"+k,x+34,y+h/2+1,36f,37f)
        text(c,label,x+62,y+h/2+1,if(mini) 21f else 23f,w-79,bold,Color.WHITE,Paint.Align.LEFT)
        if(selected) focus(c,x,y,w,h,13f)
    }

    private fun workspace(c:Canvas)=with(art) {
        val maze=g.maze
        board(c,g,age)
        text(c,"Dein Programm",342f,66f,29f,440f,bold,Color.WHITE,Paint.Align.LEFT)
        for((i,k) in maze.tools.withIndex()) {
            block(c,k,palette(k),36f,150f+100f*i,212f,g.mode==LabMode.TOOLS && g.tool==i,true)
        }
        val x=346f
        joint(c,x,126f,346f,65f,false,true,0xfff58a38)
        text(c,word("block-whenrun"),x+26,158f,25f,300f,bold,Color.WHITE,Paint.Align.LEFT)
        val selection=g.activeRow
        val first=(selection-6).coerceIn(0,maxOf(0,g.rows.size-8))
        val last=min(g.rows.size,first+8)
        if(first>0) text(c,"↑  $first",754f,158f,21f,116f)
        for(i in first until last) {
            val r=g.rows[i]
            val b=r.block
            val left=x+r.depth*43
            val y=208f+(i-first)*73
            val w=when(b?.kind) { 'J' -> 380f; 'R' -> 338f; else -> 294f }
            val selected=i==selection && (g.mode==LabMode.PROGRAM || g.mode==LabMode.RUN)
            for(j in 0 until r.depth) box(c,x+j*43,y-15,17f,77f,6f,0xff0099c0)
            if(b!=null) {
                block(c,b.kind,name(b),left,y,w,selected)
                if(b.locked) text(c,"Vorgabe",left+w+75,y+29,20f,116f,sans)
            } else {
                box(c,left,y+3,w,54f,14f,0x5532396b)
                val label=if(r.depth==0) "+  Block einfügen" else "+  In Schleife"
                text(c,label,left+w/2,y+30,22f,w-20,sans,0xffdce7ff.toInt())
                if(selected) focus(c,left,y+3,w,54f)
            }
            if(i==g.row && (g.mode==LabMode.TOOLS || g.mode==LabMode.MOVE)) {
                val color=if(g.mode==LabMode.MOVE) 0xffffda54 else 0xff7fe9ff
                box(c,left-12,y-8,w+25,5f,2.5f,color)
                text(c,"›",left-26,y-7,37f,25f,bold,color.toInt())
            }
        }
        if(last<g.rows.size) text(c,"↓ "+(g.rows.size-last),904f,756f,21f,105f)
        if(g.rows.size<=5 && (g.mode==LabMode.TOOLS || g.mode==LabMode.PROGRAM)) {
            val tip=when {
                g.level==3 -> objective
                g.level==6 -> "Mit OK auf dem Wiederholungsblock änderst du die Anzahl."
                g.level>=11 -> "Überspringe 1 bedeutet, du landest zwei Felder weiter."
                g.level>=7 -> "Wähle „In Schleife“, um Blöcke zu wiederholen."
                else -> "Bringe den Wichtel zum Geschenk. Weiche den Bäumen aus."
            }
            text(c,tip,x,664f,23f,663f,sans,0xffe6eaff.toInt(),Paint.Align.LEFT)
            text(c,if(g.mode==LabMode.TOOLS) "Mit → → und OK startest du dein Programm."
                else "Mit → und OK startest du dein Programm.",x,701f,22f,634f,sans,0xffaeeaff.toInt(),Paint.Align.LEFT)
        }
        if(g.mode==LabMode.MOVE) {
            box(c,332f,34f,474f,66f,15f,0xff23306d)
            text(c,"Verschieben   ·   "+name(checkNotNull(g.moving)),569f,67f,23f,433f)
        }
        val start=g.mode==LabMode.START
        box(c,985f,689f,142f,142f,71f,0xff364189)
        box(c,1001f,711f,110f,109f,55f,0xffb90846)
        box(c,1001f,705f,110f,109f,55f,0xffff1459)
        if(g.mode==LabMode.RUN) box(c,1038f,742f,36f,36f,4f,0xffffffff)
        else {
            paint.style=Paint.Style.FILL
            paint.color=Color.WHITE
            c.drawPath(triangle,paint)
        }
        if(start) focus(c,1000f,704f,112f,112f,56f)
        box(c,850f,738f,129f,46f,23f,if(start) 0xffffda54 else 0xff263571)
        text(c,if(g.mode==LabMode.RUN) "Stopp" else "Start",914f,760f,24f,112f,
            bold,if(start) 0xff16265b.toInt() else Color.WHITE)
    }

    private fun choice(c:Canvas,title:String,x:Float,y:Float,w:Float,selected:Boolean)=with(art) {
        box(c,x,y,w,64f,26f,if(selected) 0xffe50653 else 0xff5264b9)
        if(selected) focus(c,x,y,w,64f,26f)
        text(c,title,x+w/2,y+31,25f,w-36)
    }

    private fun dialog(c:Canvas)=with(art) {
        c.drawColor(0xa5071233.toInt())
        val menu=g.mode==LabMode.OPTIONS
        val edit=g.mode==LabMode.VALUE
        val title=when {
            menu -> "Code-Labor"
            edit -> when(g.draft.kind) { 'R' -> "Wiederholen"; 'J' -> "Springen"; else -> "Richtung" }
            else -> name(checkNotNull(g.rows[g.row].block))
        }
        val items=when {
            menu -> listOf("Weiterspielen","Aufgabe neu starten",
                if(g.muted) "Ton einschalten" else "Ton ausschalten","Zurück zum Labor")
            edit -> when(g.draft.kind) {
                'R' -> listOf("‹     "+g.draft.count+" Mal     ›")
                'J' -> listOf("‹    Überspringe "+g.draft.count+"    ›","‹    "+direction(g.draft.direction)+"    ›")
                else -> listOf("‹    "+direction(g.draft.kind)+"    ›")
            }
            else -> g.actions.map { it.title }
        }
        val h=232f+items.size*88
        val top=450f-h/2
        box(c,462f,top+9,676f,h,36f,0xff15215a)
        box(c,462f,top,676f,h,36f,0xff364189)
        text(c,title,800f,top+64,48f,572f,script)
        items.forEachIndexed { i,value -> choice(c,value,558f,top+130+i*88,484f,i==g.option) }
        if(g.mode==LabMode.ACTION && BlockAction.DELETE in g.actions)
            fit(c,"trash",611f,top+162+g.actions.indexOf(BlockAction.DELETE)*88,32f,32f)
        val bottom=when {
            edit && g.draft.kind=='J' -> "↑ ↓  Feld     ← →  Ändern     OK  Bestätigen     Zurück  Abbrechen"
            edit -> "← →  Ändern     OK  Bestätigen     Zurück  Abbrechen"
            else -> "↑ ↓  Wählen     OK  Bestätigen     Zurück  Abbrechen"
        }
        text(c,bottom,800f,top+h-57,21f,599f,sans)
    }

    private fun result(c:Canvas)=with(art) {
        c.drawColor(0xb207102a.toInt())
        val run=g.run
        val final=g.level==g.mazes.size+2 && run.won
        val graphic=when {
            !run.won -> "failure"
            final -> "final"
            g.puzzle -> "puzzle"
            else -> "success"
        }
        text(c,word(if(run.won) "great" else "oops"),800f,142f,86f,1220f,script)
        val message=when {
            g.puzzle -> ""
            run.message=="limit" -> "Dein Programm braucht zu viele Schritte. Kürze die Schleifen."
            run.message.isEmpty() -> word("result-perfect-success").removePrefix(word("great")).trim()
            else -> word(run.message).replace("{{ideal}}",g.maze.ideal.toString())
        }
        text(c,message,800f,240f,28f,1320f,sans)
        if(!final) fit(c,"result-trees",800f,469f,530f,350f)
        fit(c,"result-"+graphic,800f,469f,551f,350f)
        run.missing?.let { block(c,it,palette(it),1111f,383f,221f,false,true) }
        val next=when {
            !run.won -> "try-again"
            final -> "finish"
            else -> "next-challenge"
        }
        if(g.resultOptions==1) choice(c,word(next),606f,706f,388f,true)
        else {
            choice(c,word(next),422f,706f,356f,g.option==0)
            choice(c,word("try-again"),822f,706f,356f,g.option==1)
        }
    }
}
