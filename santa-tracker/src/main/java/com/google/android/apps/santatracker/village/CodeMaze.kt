/* Google Santa Tracker Code Lab, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC. Native Android TV adaptation under Apache-2.0.
 * See assets/legal for the upstream files and changes. */
package com.google.android.apps.santatracker.village

import java.io.Reader

/** The two extra map rows are decoration. Only seven columns and twelve rows accept landings. */
internal data class CodeMaze(
    val startX:Int, val startY:Int, val goalX:Int, val goalY:Int, val ideal:Int,
    val required:String, val tools:String, val initial:String, val tiles:List<String>
) {
    fun free(x:Int,y:Int) = x in 0..6 && y in 0..11 && tiles[y+1][x]!='T'

    companion object {
        fun read(input:Reader):List<CodeMaze> = input.readLines().chunked(15).map { lines ->
            val h=lines.first().split(' ')
            CodeMaze(h[0].toInt(),h[1].toInt(),h[2].toInt(),h[3].toInt(),h[4].toInt(),
                h[5],h[6],h[7],lines.drop(1))
        }
    }
}

/** Identity matters. Two equal movement blocks can occupy different editor positions. */
internal class CodeBlock(val kind:Char, var count:Int=1, var direction:Char='N') {
    val body=mutableListOf<CodeBlock>()
    var locked=false
    fun depth():Int = if(kind!='R') 0 else 1+(body.maxOfOrNull { it.depth() } ?: 0)

    // Compact app-owned state. No executable expressions or script interpreter.
    fun save():String = when(kind) {
        'R' -> "R"+count+"("+body.joinToString("") { it.save() }+")"
        'J' -> "J"+count+direction
        else -> (if(locked) "!" else "")+kind
    }
    companion object {
        fun read(text:String):MutableList<CodeBlock> {
            var i=0
            fun group():MutableList<CodeBlock> {
                val list=mutableListOf<CodeBlock>()
                while(i<text.length) {
                    var c=text[i++]
                    if(c==')') break
                    val locked=c=='!'
                    if(locked) c=text[i++]
                    val b=CodeBlock(c)
                    b.locked=locked
                    if(c=='J' || c=='R') b.count=text[i++].digitToInt()
                    if(c=='J') b.direction=text[i++]
                    if(c=='R') {
                        check(text[i++]=='(')
                        b.body.addAll(group())
                    }
                    list.add(b)
                }
                return list
            }
            return group()
        }
    }
}

internal data class CodeStep(val block:CodeBlock, val x:Int, val y:Int, val facing:Char, val blocked:Boolean)

internal data class CodeRun(
    val steps:List<CodeStep>, val won:Boolean, val message:String, val missing:Char?=null
) {
    val retry get() = !won || message.isNotEmpty()
}

// Mirror the order of the Web MazeLevel.processResult checks, including successful
// solutions that use extra blocks or omit one of the suggested block types.
internal fun CodeMaze.execute(program:List<CodeBlock>):CodeRun {
    val all=mutableListOf<CodeBlock>()
    fun collect(items:List<CodeBlock>) {
        for (b in items) {
            all.add(b)
            if (b.kind=='R') collect(b.body)
        }
    }
    collect(program)
    if(all.any { it.kind=='R' && it.body.isEmpty() })
        return CodeRun(emptyList(),false,"result-empty-repeat-fail")
    val missing=required.firstOrNull { k -> all.none { it.kind==k } }
    val steps=mutableListOf<CodeStep>()
    var x=startX
    var y=startY
    var won=false
    var limit=false
    fun play(items:List<CodeBlock>):Boolean {
        for(b in items) {
            if(b.kind=='R') {
                repeat(b.count) { if(play(b.body)) return true }
                continue
            }
            // Nested loops must not allocate an unbounded animation queue on a TV.
            if(steps.size>=256) { limit=true; return true }
            val dir=if(b.kind=='J') b.direction else b.kind
            val stride=if(b.kind=='J') b.count+1 else 1
            val nx=x+when(dir) { 'W' -> -stride; 'E' -> stride; else -> 0 }
            val ny=y+when(dir) { 'N' -> -stride; 'S' -> stride; else -> 0 }
            val blocked=!free(nx,ny)
            if(!blocked) { x=nx; y=ny }
            steps.add(CodeStep(b,x,y,dir,blocked))
            if(blocked) return true
            if(x==goalX && y==goalY) { won=true; return true }
        }
        return false
    }
    play(program)
    if(limit) return CodeRun(emptyList(),false,"limit")
    val message=when {
        missing!=null -> if(won) "result-missing-block-success" else "result-missing-block-fail"
        !won && all.size<ideal -> "result-too-few-blocks-fail"
        !won -> "result-generic-fail"
        all.size>ideal -> "result-too-many-blocks-success"
        else -> ""
    }
    return CodeRun(steps,won,message,missing)
}
