/* Google Santa Tracker Code Lab, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC. Native Android TV adaptation under Apache-2.0.
 * See assets/legal for the upstream files and changes. */
package com.google.android.apps.santatracker.village

internal enum class LabKey(val dx:Int=0,val dy:Int=0) {
    UP(dy=-1), DOWN(dy=1), LEFT(-1), RIGHT(1), OK, BACK, MENU, PLAY
}
internal enum class LabMode { PIECES, PLACE, TOOLS, PROGRAM, START, ACTION, VALUE, MOVE, RUN, RESULT, OPTIONS }
internal enum class LabSound { PICKUP, PLACE, CONNECT, TRASH, START, WALK, STOP_WALK, JUMP, HUH, SUCCESS, FAIL }
internal enum class BlockAction(val titleKey:String) {
    CHANGE("edit"), MOVE("move"), INSERT("insert_before"), DELETE("delete")
}
internal class CodeRow(val list:MutableList<CodeBlock>,val index:Int,val depth:Int) {
    val block get() = list.getOrNull(index)
}

/** Remote-only editor. Every group, including an empty loop, has its own end slot. */
internal class CodeLabGame(val mazes:List<CodeMaze>,var muted:Boolean=true) {
    var level=1
        private set
    val puzzle get() = level<=2
    val maze get() = mazes[level-3]
    var mode=LabMode.PIECES
        private set
    var exit=false
        private set
    var sound:((LabSound)->Unit)?=null
    private fun play(cue:LabSound) { if(!muted) sound?.invoke(cue) }
    var pieces=IntArray(2){-1}
        private set
    var piece=0
        private set
    var slot=0
        private set
    var program=mutableListOf<CodeBlock>()
        private set
    val rows=mutableListOf<CodeRow>()
    var row=0
        private set
    var tool=0
        private set
    var option=0
        private set
    var hint=""
        private set
    var moving:CodeBlock?=null
        private set
    private var original:CodeRow?=null
    private var beforeOptions=LabMode.PIECES
    var startOrigin=LabMode.PROGRAM
        private set
    val downToStart get()=when(mode) {
        LabMode.TOOLS -> tool==maze.tools.lastIndex
        LabMode.PROGRAM -> row==rows.lastIndex
        else -> false
    }
    private var changing:CodeBlock?=null
    var draft=CodeBlock('N')
        private set
    val actions get()=buildList {
        val b=rows[row].block ?: return@buildList
        if(!b.locked) {
            add(BlockAction.CHANGE)
            add(BlockAction.MOVE)
        }
        add(BlockAction.INSERT)
        if(!b.locked) add(BlockAction.DELETE)
    }
    val resultOptions get()=if(run.won && run.retry) 2 else 1
    var run=CodeRun(emptyList(),false,"")
        private set
    var step=0
        private set
    var elapsed=0L
        private set
    val current get() = run.steps.getOrNull(step)
    val previous get() = run.steps.getOrNull(step-1)
    val startFacing get() = previous?.facing ?: initialFacing
    val rotateTime get() = if(current!=null && startFacing!=current?.facing) 200 else 0
    val motionTime get() = when {
        current==null -> 800
        current?.blocked==true -> 160
        current?.block?.kind=='J' -> 1000
        else -> 400
    }
    val phase get() = if(run.won) elapsed.toFloat() else elapsed/1.5f
    var initialFacing='N'
        private set
    val activeRow get() = if(mode==LabMode.RUN && current!=null)
        rows.indexOfFirst { it.block===current?.block }.coerceAtLeast(0) else row

    fun open(number:Int,facing:Char='N') {
        require(number in 1..mazes.size+2)
        level=number
        initialFacing=facing
        mode=if(puzzle) LabMode.PIECES else LabMode.TOOLS
        pieces=IntArray(if(puzzle) number+1 else 0){-1}
        run=CodeRun(emptyList(),false,"")
        step=0; elapsed=0; slot=0; piece=0; tool=0; row=0; option=0
        hint=""; moving=null; original=null; changing=null
        program=mutableListOf()
        if(!puzzle) {
            when(maze.initial) {
                "N" -> program.add(CodeBlock('N').apply { locked=true })
                "RN" -> {
                    program=CodeBlock.read("R1(N)")
                    mode=LabMode.PROGRAM
                }
            }
        }
        rebuild()
        if(mode==LabMode.TOOLS) row=rows.lastIndex
    }

    private fun rebuild() {
        rows.clear()
        fun visit(list:MutableList<CodeBlock>,depth:Int) {
            for(i in 0..list.size) {
                val r=CodeRow(list,i,depth)
                rows.add(r)
                r.block?.takeIf { it.kind=='R' }?.let { visit(it.body,depth+1) }
            }
        }
        visit(program,0)
        row=row.coerceIn(rows.indices)
    }
    private fun select(list:MutableList<CodeBlock>,index:Int) {
        row=rows.indexOfFirst { it.list===list && it.index==index }
        check(row>=0)
    }

    fun key(k:LabKey) {
        hint=""
        if(k==LabKey.BACK) { back(); return }
        if(k==LabKey.MENU && mode==LabMode.OPTIONS) { back(); return }
        if(mode in setOf(LabMode.PIECES,LabMode.TOOLS,LabMode.PROGRAM,LabMode.START)) {
            if(k==LabKey.MENU) { options(); return }
            if(k==LabKey.PLAY && !puzzle) { start(); return }
            if((k==LabKey.DOWN && downToStart) || (k==LabKey.RIGHT && mode==LabMode.PROGRAM)) {
                startOrigin=mode
                mode=LabMode.START
                return
            }
        }
        val dy=k.dy
        val delta=dy+k.dx
        when(mode) {
            LabMode.PIECES -> when(k) {
                LabKey.OK,LabKey.RIGHT -> {
                    slot=pieces.indexOf(piece).takeIf { it>=0 } ?: pieces.indexOf(-1)
                    mode=LabMode.PLACE
                    play(LabSound.PICKUP)
                }
                else -> piece=(piece+dy).coerceIn(pieces.indices)
            }
            LabMode.PLACE -> when(k) {
                LabKey.OK -> dropPiece()
                LabKey.LEFT -> back()
                else -> slot=(slot+dy).coerceIn(pieces.indices)
            }
            LabMode.TOOLS -> when(k) {
                LabKey.RIGHT -> mode=LabMode.PROGRAM
                LabKey.OK -> {
                    val type=maze.tools[tool]
                    if(type=='R' || type=='J') edit(null,type) else insert(CodeBlock(type))
                }
                else -> tool=(tool+dy).coerceIn(maze.tools.indices)
            }
            LabMode.PROGRAM -> when(k) {
                LabKey.LEFT -> mode=LabMode.TOOLS
                LabKey.OK -> if(rows[row].block==null) mode=LabMode.TOOLS else {
                    option=0
                    mode=LabMode.ACTION
                }
                else -> row=(row+dy).coerceIn(rows.indices)
            }
            LabMode.START -> when(k) {
                LabKey.LEFT -> mode=LabMode.PROGRAM
                LabKey.OK -> start()
                LabKey.UP -> mode=startOrigin
                else -> Unit
            }
            LabMode.ACTION -> if(k==LabKey.OK) act(actions[option])
                else option=(option+delta).coerceIn(actions.indices)
            LabMode.MOVE -> if(k==LabKey.OK) dropBlock(true)
                else row=(row+delta).coerceIn(rows.indices)
            LabMode.VALUE -> editKey(k)
            LabMode.RUN -> if(k==LabKey.OK || k==LabKey.PLAY) back()
            LabMode.RESULT -> if(k==LabKey.OK || k==LabKey.PLAY) {
                when {
                    !run.won || option==1 -> retry()
                    level==mazes.size+2 -> exit=true
                    else -> open(level+1,run.steps.lastOrNull()?.facing ?: 'N')
                }
            } else option=(option+delta).coerceIn(0 until resultOptions)
            LabMode.OPTIONS -> if(k==LabKey.OK) {
                when(option) {
                    0 -> back()
                    1 -> open(level,initialFacing)
                    2 -> muted=!muted
                    3 -> exit=true
                }
            } else option=(option+delta).coerceIn(0..3)
        }
    }

    private fun dropPiece() {
        val old=pieces.indexOf(piece)
        if(old>=0) pieces[old]=pieces[slot]
        pieces[slot]=piece
        if(pieces.indices.all { pieces[it]==pieces.lastIndex-it }) {
            run=CodeRun(emptyList(),true,"")
            finishRun()
        } else {
            mode=LabMode.PIECES
            piece=pieces.indices.firstOrNull { it !in pieces } ?: 0
            play(LabSound.CONNECT)
        }
    }

    private fun act(action:BlockAction) {
        val target=rows[row]
        val b=checkNotNull(target.block)
        when(action) {
            BlockAction.CHANGE -> edit(b,b.kind)
            BlockAction.INSERT -> mode=LabMode.TOOLS
            BlockAction.MOVE,BlockAction.DELETE -> {
                target.list.removeAt(target.index)
                rebuild()
                if(action==BlockAction.MOVE) {
                    original=target
                    moving=b
                    mode=LabMode.MOVE
                    play(LabSound.PICKUP)
                } else {
                    mode=LabMode.PROGRAM
                    play(LabSound.TRASH)
                }
            }
        }
    }

    private fun edit(block:CodeBlock?,kind:Char) {
        changing=block
        draft=CodeBlock(kind,block?.count ?: 1,block?.direction ?: 'N')
        if(kind=='R') draft.count=draft.count.coerceIn(2,6)
        option=0
        mode=LabMode.VALUE
    }

    private fun editKey(k:LabKey) {
        val dirs="NESW"
        fun shift(d:Char) = dirs[(dirs.indexOf(d)+k.dx+4)%4]
        if(k==LabKey.OK) {
            val b=changing
            if(b==null) {
                mode=LabMode.TOOLS
                insert(draft)
            } else {
                val target=rows[row]
                if(b.kind=='J') b.direction=draft.direction
                else if(b.kind!='R') target.list[target.index]=CodeBlock(draft.kind)
                b.count=draft.count
                changing=null
                mode=LabMode.PROGRAM
                play(LabSound.PLACE)
            }
            return
        }
        when(draft.kind) {
            'R' -> draft.count=(draft.count+k.dx+k.dy).coerceIn(2,6)
            'J' -> {
                option=(option+k.dy).coerceIn(0..1)
                if(option==0) draft.count=(draft.count+k.dx).coerceIn(1,3)
                else draft.direction=shift(draft.direction)
            }
            else -> if(k.dx!=0) draft=CodeBlock(shift(draft.kind))
        }
    }

    private fun insert(block:CodeBlock) {
        val target=rows[row]
        if(rows.count { it.block!=null }>=64) { hint="max_blocks"; return }
        if(target.depth+block.depth()>4) { hint="max_depth"; return }
        target.list.add(target.index,block)
        rebuild()
        if(block.kind=='R') {
            select(block.body,0)
            tool=0
        } else select(target.list,target.index+1)
        play(LabSound.PLACE)
    }

    private fun dropBlock(commit:Boolean) {
        val target=if(commit) rows[row] else checkNotNull(original)
        val block=checkNotNull(moving)
        if(target.depth+block.depth()>4) { hint="max_depth"; return }
        target.list.add(target.index,block)
        moving=null
        original=null
        rebuild()
        select(target.list,target.index)
        mode=LabMode.PROGRAM
        play(LabSound.CONNECT)
    }

    private fun options() { beforeOptions=mode; mode=LabMode.OPTIONS; option=0 }
    private fun back() {
        when(mode) {
            LabMode.PLACE -> mode=LabMode.PIECES
            LabMode.MOVE -> dropBlock(false)
            LabMode.VALUE -> {
                mode=if(changing==null) LabMode.TOOLS else LabMode.PROGRAM
                changing=null
            }
            LabMode.ACTION -> mode=LabMode.PROGRAM
            LabMode.RUN,LabMode.RESULT -> retry()
            LabMode.OPTIONS -> mode=beforeOptions
            else -> options()
        }
    }

    private fun retry() {
        if(puzzle) { open(level); return }
        mode=LabMode.PROGRAM
        step=0; elapsed=0
        run=CodeRun(emptyList(),false,"")
    }

    private fun start() {
        step=0; elapsed=0
        run=maze.execute(program)
        play(LabSound.START)
        mode=LabMode.RUN
        if(run.steps.isEmpty()) finishRun() else cue()
    }

    private fun cue() {
        val currentStep=current ?: return
        play(when {
            currentStep.blocked -> LabSound.STOP_WALK
            currentStep.block.kind=='J' -> LabSound.JUMP
            else -> LabSound.WALK
        })
    }

    fun advance(ms:Long) {
        if(mode!=LabMode.RUN) return
        elapsed+=ms
        if(phase < rotateTime+motionTime) return
        if(current==null) { finishRun(); return }
        step++
        elapsed=0
        if(current==null) play(if(run.won) LabSound.STOP_WALK else LabSound.HUH) else cue()
    }

    private fun finishRun() {
        mode=LabMode.RESULT
        option=0
        play(if(run.won) LabSound.SUCCESS else LabSound.FAIL)
    }

    // Treat a pending move like Cancel when saving. Never lose a picked-up subtree.
    fun savedProgram():String {
        val src=original
        if(src!=null) src.list.add(src.index,checkNotNull(moving))
        val data=program.joinToString("") { it.save() }
        if(src!=null) src.list.removeAt(src.index)
        return data
    }

    fun restore(number:Int,layout:IntArray,blocks:String,position:Int,facing:Char,completed:Boolean) {
        open(number,facing)
        if(puzzle) pieces=layout else {
            program=CodeBlock.read(blocks)
            rebuild()
            row=position.coerceIn(rows.indices)
        }
        if(completed) {
            run=if(puzzle) CodeRun(emptyList(),true,"") else maze.execute(program)
            mode=LabMode.RESULT
        }
    }
}
