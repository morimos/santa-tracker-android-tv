/* Google Santa Tracker Code Boogie. Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC. Native Android TV adaptation under Apache-2.0.
 * See assets/legal for the upstream files and changes. */
package com.google.android.apps.santatracker.village

import java.io.Reader
import kotlin.random.Random

internal data class BoogieLesson(
    val stage: Int, val bpm: Int, val ideal: Int, val intro: Int, val finish: String,
    val steps: String, val tools: String, val initial: String
) {
    companion object {
        fun read(input: Reader): List<BoogieLesson> = input.readLines().map { line ->
            val p = line.split('\t')
            BoogieLesson(p[0].toInt(), p[1].toInt(), p[2].toInt(), p[3].toInt(), p[4], p[5], p[6],
                p[7].takeUnless { it == "-" }.orEmpty())
        }
    }
}

internal enum class BoogieMode { CHOOSE, TOOLS, PROGRAM, START, ACTION, MOVE, VALUE, RUN, RESULT, OPTIONS }
internal enum class BoogieCue { PLACE, REMOVE, PICK, COUNT, RIGHT, WRONG, WIN, FAIL }
internal enum class BoogieOption { RESUME, DEMO, RESTART, SOUND, CHOOSE, LEAVE }
internal data class BoogieBeat(
    val teacher: String, val dancer: String, val title: String, val block: CodeBlock? = null,
    val move: Char? = null, val count: Boolean = false, val continuation: Boolean = false
)

internal val boogieSteps = listOf("pointLeft","pointRight","stepLeft","stepRight","jump","splits","hip")
private fun Char.pose() = boogieSteps[this-'A']
internal fun Char.boogieLabel() = if (this == 'R') "repeat" else "codeboogie-block-" +
    listOf("leftarm","rightarm","leftfoot","rightfoot","jump","split","shake")[this-'A']

/** Code Lab supplies the same remote keys, identity-based blocks, repeat groups and insertion slots.
 * Dance evaluation has no maze coordinates. One executed step occupies a four-beat bar. */
internal class BoogieGame(
    val lessons: List<BoogieLesson>, var muted: Boolean = true, private val random: Random = Random.Default
) {
    var mode = BoogieMode.CHOOSE
        private set
    var exit = false
        private set
    var freestyle = false
        private set
    var level = 0
        private set
    var lesson = lessons.first()
        private set
    var program = mutableListOf<CodeBlock>()
        private set
    val rows = mutableListOf<CodeRow>()
    var tool = 0
        private set
    var row = 0
        private set
    var option = 0
        private set
    var hint = ""
        private set
    var editKind = 'A'
        private set
    var editCount = 2
        private set
    private var adding = false
    private var previous = BoogieMode.TOOLS
    private var startOrigin = BoogieMode.PROGRAM
    private var original: CodeRow? = null
    var moving: CodeBlock? = null
        private set
    val options get() = if (freestyle) freeOptions else classOptions
    val actions = BlockAction.values().toList()
    private val classOptions = BoogieOption.values().toList()
    private val freeOptions = classOptions - BoogieOption.DEMO

    var sound: ((BoogieCue, Int) -> Unit)? = null
    private fun play(cue: BoogieCue, index: Int = 0) { if (!muted) sound?.invoke(cue, index) }
    var demo = false
        private set
    var won = false
        private set
    var result = ""
        private set
    var expected: Char? = null
        private set
    val routine = mutableListOf<BoogieBeat>()
    var elapsed = 0L
        private set
    val beat get() = elapsed * lesson.bpm / 60000.0
    val bar get() = beat.toInt() / 4
    val current get() = if (running) routine.getOrNull(bar) else null
    val running get() = mode == BoogieMode.RUN || (mode == BoogieMode.OPTIONS && previous == BoogieMode.RUN)
    val performing get() = running && bar >= introBars
    val musicMillis get() = if (performing) elapsed - (240000L*introBars/lesson.bpm) else elapsed
    private var introBars = 0

    fun open(number: Int, free: Boolean = false, stage: Int = random.nextInt(1,4)) {
        freestyle = free
        level = number
        lesson = if (free) lessons.first { it.stage == stage }.copy(
            ideal = Int.MAX_VALUE, steps = "", tools = "ABCDEFGR", initial = ""
        ) else lessons[number]
        program = CodeBlock.read(lesson.initial)
        moving = null
        original = null
        rebuild()
        row = rows.lastIndex
        tool = 0
        option = 0
        hint = ""
        elapsed = 0
        routine.clear()
        mode = BoogieMode.TOOLS
        if (!free) begin(true, lesson.intro)
    }

    private fun rebuild() {
        rows.clear()
        fun visit(list: MutableList<CodeBlock>, depth: Int) {
            for (i in 0..list.size) {
                val slot = CodeRow(list, i, depth)
                rows.add(slot)
                slot.block?.takeIf { it.kind == 'R' }?.let { visit(it.body, depth+1) }
            }
        }
        visit(program,0)
        row = row.coerceIn(rows.indices)
    }

    private fun select(list: MutableList<CodeBlock>, index: Int) {
        row = rows.indexOfFirst { it.list === list && it.index == index }
        check(row >= 0)
    }

    private fun insert(block: CodeBlock, target: CodeRow = rows[row], drop: Boolean = false) {
        if (rows.count { it.block != null } >= 64) { hint = "max_blocks"; return }
        if (target.depth + block.depth() > 4) { hint = "max_depth"; return }
        target.list.add(target.index, block)
        rebuild()
        if (drop) {
            select(target.list, target.index)
            mode = BoogieMode.PROGRAM
            moving = null
            original = null
        } else if (block.kind == 'R') {
            select(block.body,0)
            tool = 0
        } else select(target.list,target.index+1)
        play(BoogieCue.PLACE)
    }

    private fun edit(block: CodeBlock?) {
        adding = block == null
        editKind = block?.kind ?: 'R'
        editCount = block?.count ?: 2
        mode = BoogieMode.VALUE
    }

    private fun action() {
        val target = rows[row]
        val item = checkNotNull(target.block)
        when (actions[option]) {
            BlockAction.CHANGE -> edit(item)
            BlockAction.INSERT -> mode = BoogieMode.TOOLS
            BlockAction.MOVE, BlockAction.DELETE -> {
                target.list.removeAt(target.index)
                rebuild()
                select(target.list,target.index)
                if (actions[option] == BlockAction.MOVE) {
                    original = target
                    moving = item
                    mode = BoogieMode.MOVE
                    play(BoogieCue.PICK)
                } else {
                    mode = BoogieMode.PROGRAM
                    play(BoogieCue.REMOVE)
                }
            }
        }
    }

    private fun value(delta: Int, confirm: Boolean) {
        if (!confirm) {
            if (editKind == 'R') editCount = (editCount+delta).coerceIn(2,6)
            else {
                val choices = lesson.tools.removeSuffix("R")
                editKind = choices[(choices.indexOf(editKind)+delta+choices.length)%choices.length]
            }
        } else if (adding) {
            mode = BoogieMode.TOOLS
            insert(CodeBlock('R',editCount))
        } else {
            val target = rows[row]
            if (editKind == 'R') checkNotNull(target.block).count = editCount
            else target.list[target.index] = CodeBlock(editKind)
            mode = BoogieMode.PROGRAM
            play(BoogieCue.PLACE)
        }
    }

    private fun focusStart() {
        startOrigin = mode
        mode = BoogieMode.START
    }

    private fun pause() {
        previous = mode
        option = 0
        mode = BoogieMode.OPTIONS
    }

    private fun resumeEditor() {
        mode = BoogieMode.TOOLS
        elapsed = 0
    }

    private fun choose() {
        mode = BoogieMode.CHOOSE
        option = 0
        elapsed = 0
    }

    private fun back() {
        when (mode) {
            BoogieMode.CHOOSE -> exit = true
            BoogieMode.VALUE -> mode = if (adding) BoogieMode.TOOLS else BoogieMode.PROGRAM
            BoogieMode.MOVE -> insert(checkNotNull(moving),checkNotNull(original),true)
            BoogieMode.ACTION -> mode = BoogieMode.PROGRAM
            BoogieMode.OPTIONS -> mode = previous
            BoogieMode.RESULT -> resumeEditor()
            else -> pause()
        }
    }

    fun key(k: LabKey) {
        hint = ""
        if (k == LabKey.BACK) { back(); return }
        val confirm = k == LabKey.OK || k == LabKey.PLAY
        val delta = k.dx + k.dy
        if (mode in editable) {
            if (k == LabKey.MENU) { pause(); return }
            if (k == LabKey.PLAY) { begin(); return }
        }
        when (mode) {
            BoogieMode.CHOOSE -> if (confirm) open(0,freestyle)
                else if (delta != 0) freestyle = delta > 0
            BoogieMode.TOOLS -> when (k) {
                LabKey.RIGHT -> mode = BoogieMode.PROGRAM
                LabKey.DOWN -> if (tool == lesson.tools.lastIndex) focusStart() else tool++
                LabKey.UP -> if (tool > 0) tool--
                LabKey.OK -> {
                    val type = lesson.tools[tool]
                    if (type == 'R') edit(null) else insert(CodeBlock(type))
                }
                else -> Unit
            }
            BoogieMode.PROGRAM -> when (k) {
                LabKey.LEFT -> mode = BoogieMode.TOOLS
                LabKey.RIGHT -> focusStart()
                LabKey.DOWN -> if (row == rows.lastIndex) focusStart() else row++
                LabKey.UP -> if (row > 0) row--
                LabKey.OK -> {
                    option = 0
                    mode = if (rows[row].block == null) BoogieMode.TOOLS else BoogieMode.ACTION
                }
                else -> Unit
            }
            BoogieMode.START -> when (k) {
                LabKey.LEFT -> mode = BoogieMode.PROGRAM
                LabKey.UP -> mode = startOrigin
                LabKey.OK -> begin()
                else -> Unit
            }
            BoogieMode.ACTION -> if (confirm) action() else option = (option+delta).coerceIn(actions.indices)
            BoogieMode.VALUE -> value(delta,confirm)
            BoogieMode.MOVE -> if (confirm) insert(checkNotNull(moving),drop=true)
                else row = (row+delta).coerceIn(rows.indices)
            BoogieMode.RUN -> if (confirm && demo) resumeEditor() else if (confirm || k == LabKey.MENU) pause()
            BoogieMode.RESULT -> when {
                confirm && (!won || option == 1 || freestyle) -> resumeEditor()
                confirm && level == lessons.lastIndex -> choose()
                confirm -> open(level+1)
                won && !freestyle -> option = (option+delta).coerceIn(0,1)
            }
            BoogieMode.OPTIONS -> if (confirm) {
                when (options[option]) {
                    BoogieOption.RESUME -> mode = previous
                    BoogieOption.DEMO -> begin(true)
                    BoogieOption.RESTART -> open(level,freestyle,lesson.stage)
                    BoogieOption.SOUND -> muted = !muted
                    BoogieOption.CHOOSE -> choose()
                    BoogieOption.LEAVE -> exit = true
                }
            } else if (k == LabKey.MENU) back() else option = (option+delta+options.size)%options.size
        }
    }

    // Expand only as far as the first step beyond the longest playable sequence.
    private fun expand(list: List<CodeBlock>, steps: MutableList<CodeBlock>) {
        for (b in list) {
            if (steps.size > 32) return
            if (b.kind == 'R') repeat(b.count) { expand(b.body,steps) } else steps.add(b)
        }
    }

    private fun begin(show: Boolean = false, lead: Int = 1) {
        val steps = mutableListOf<CodeBlock>()
        if (!show) expand(program,steps)
        won = false
        expected = null
        option = 0
        elapsed = 0
        routine.clear()
        val empty = rows.any { it.block?.kind == 'R' && it.block?.body?.isEmpty() == true }
        result = when {
            !show && empty -> "codelab-result-empty-repeat-fail"
            freestyle && steps.size > 32 -> "codeboogie-result-too-many-steps"
            freestyle && steps.isEmpty() -> "codeboogie-get-dancing"
            else -> ""
        }
        if (result.isNotEmpty()) { finish(); return }
        introBars = lead
        demo = steps.isEmpty()
        repeat(lead) {
            routine.add(BoogieBeat("idle","idle",if (demo) "codeboogie-watch-closely"
                else "codeboogie-lets-dance",count=it == lead-1))
        }
        val goal = if (freestyle) steps.joinToString("") { it.kind.toString() } else lesson.steps
        val wrong = goal.indices.firstOrNull { it < steps.size && goal[it] != steps[it].kind }
        expected = wrong?.let { goal[it] }
        for ((i,kind) in goal.withIndex()) {
            val block = steps.getOrNull(i)?.takeIf { wrong == null || i <= wrong }
            val fail = wrong != null && i == wrong+1
            routine.add(BoogieBeat(kind.pose(),if (fail) "fail" else block?.kind?.pose() ?: "watch",
                if (fail) "codelab-oops" else kind.boogieLabel(),block,kind))
        }
        if (wrong == null && steps.size > goal.length) {
            val extra = steps[goal.length]
            routine.add(BoogieBeat("watch",extra.kind.pose(),"codelab-oops",extra))
        }
        if (wrong == goal.lastIndex || wrong == null && steps.size > goal.length) {
            routine.add(BoogieBeat("watch","fail","codelab-oops"))
        }
        won = wrong == null && steps.size == goal.length
        if (won && !freestyle) {
            val victory = BoogieBeat(lesson.finish,lesson.finish,"codeboogie-success")
            routine.add(victory)
            routine.add(victory.copy(continuation=true))
        }
        result = when {
            demo -> ""
            wrong != null -> "codeboogie-result-wrong-move"
            !won && steps.size < goal.length -> "codeboogie-result-too-few-blocks-fail"
            !won -> "codelab-result-extra-top-block-fail"
            freestyle -> "codeboogie-keep-dancing"
            rows.count { it.block != null } > lesson.ideal -> "codeboogie-result-too-many-blocks-success"
            else -> "codeboogie-result-perfect-success"
        }
        mode = BoogieMode.RUN
        cue()
    }

    private fun finish() {
        mode = BoogieMode.RESULT
        elapsed = 0
        play(if (won) BoogieCue.WIN else BoogieCue.FAIL)
    }

    private fun cue() {
        val item = current ?: return
        val tick = beat.toInt()%4
        when {
            item.count -> play(BoogieCue.COUNT,tick)
            tick != 0 || item.continuation -> Unit
            item.dancer == "fail" -> play(BoogieCue.WRONG,bar%5)
            item.dancer != "idle" && item.dancer == item.teacher -> play(BoogieCue.RIGHT,bar%5)
        }
    }

    fun advance(ms: Long) {
        if (mode == BoogieMode.OPTIONS || mode == BoogieMode.CHOOSE) return
        val before = beat.toLong()
        elapsed += ms
        if (mode != BoogieMode.RUN) return
        if (bar >= routine.size) {
            if (demo) resumeEditor() else finish()
        } else if (before != beat.toLong()) cue()
    }

    fun pausePerformance() {
        if (mode == BoogieMode.RUN) pause()
    }

    // Keep an in-progress move separate from the program. Both the current drop slot and
    // the original cancel slot are addresses in the tree with the block lifted out.
    fun save() = GameCheckpoint.save("boogie1") { out ->
        out.writeBoolean(muted)
        out.writeBoolean(freestyle)
        out.writeUTF(mode.name)
        if (mode != BoogieMode.CHOOSE) {
            out.writeInt(level)
            out.writeInt(lesson.stage)
            out.writeUTF(program.joinToString("") { it.save() })
            out.writeInt(row)
            out.writeInt(tool)
            out.writeInt(option)
            out.writeUTF(previous.name)
            out.writeUTF(startOrigin.name)
            out.writeBoolean(adding)
            out.writeChar(editKind.code)
            out.writeInt(editCount)
            out.writeLong(elapsed)
            out.writeBoolean(demo)
            out.writeInt(introBars)
            if (mode == BoogieMode.MOVE) {
                val slot = checkNotNull(original)
                out.writeInt(rows.indexOfFirst { it.list === slot.list && it.index == slot.index })
                out.writeUTF(checkNotNull(moving).save())
            }
        }
    }

    companion object {
        fun restore(data: ByteArray?, lessons: List<BoogieLesson>) =
            GameCheckpoint.read(data, "boogie1") { input ->
                BoogieGame(lessons, input.readBoolean()).apply {
                    freestyle = input.readBoolean()
                    val screen = BoogieMode.valueOf(input.readUTF())
                    if (screen == BoogieMode.CHOOSE) return@apply
                    open(input.readInt(), freestyle, input.readInt())
                    program = CodeBlock.read(input.readUTF())
                    rebuild()
                    row = input.readInt().also { require(it in rows.indices) }
                    tool = input.readInt().also { require(it in lesson.tools.indices) }
                    val focus = input.readInt()
                    previous = BoogieMode.valueOf(input.readUTF())
                    startOrigin = BoogieMode.valueOf(input.readUTF())
                    adding = input.readBoolean()
                    editKind = input.readChar()
                    editCount = input.readInt()
                    val time = input.readLong()
                    val watching = input.readBoolean()
                    val lead = input.readInt()
                    if (screen == BoogieMode.MOVE) {
                        original = rows[input.readInt()]
                        moving = CodeBlock.read(input.readUTF()).single()
                    }
                    // Rebuild beats against the new block identities before reattaching audio.
                    // Score feedback is recomputed without replaying the success sound.
                    mode = screen
                    if (running) {
                        require(lead in 1..lesson.intro)
                        begin(watching, lead)
                        elapsed = time
                        require(current != null)
                    } else if (screen == BoogieMode.RESULT) {
                        begin()
                        require(result.isNotEmpty())
                    }
                    mode = screen
                    option = focus
                    elapsed = time
                    pausePerformance()
                }
            }

        private val editable = setOf(BoogieMode.TOOLS,BoogieMode.PROGRAM,BoogieMode.START)
    }
}

// Some locales translate the name of the count placeholder or omit it altogether.
internal fun boogieFeedback(text: String, count: Int): String {
    val number = count.toString()
    return text.replace("{{ideal}}", number)
        .replace("{{best}}", number)
        .replace("{{idealius}}", number)
}
