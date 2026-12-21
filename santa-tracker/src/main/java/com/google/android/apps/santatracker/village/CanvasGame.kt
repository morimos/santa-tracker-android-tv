/* Santa's Canvas, Copyright 2017 Google Inc. All rights reserved.
 * Native TV adaptation, Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream

internal data class CanvasFrame(val offset: Int, val length: Int, val width: Float, val height: Float)

internal enum class CanvasGroup(val text: String, val icon: String) {
    PENS("canvas_pens","drawing"), STAMPS("canvas_stamps","stamp"), SPRAYS("canvas_sprays","explosion"),
    ROLLERS("canvas_rollers","roller"), SHAPES("canvas_shapes","shapes"), STICKERS("canvas_stickers","sticker"),
    SCENES("background","scene"), ERASER("canvas_eraser","eraser");

    companion object {
        fun of(id: String) = when (id.substringBefore('-')) {
            "stamp" -> STAMPS
            "shape" -> SHAPES
            "sticker" -> STICKERS
            "spray" -> SPRAYS
            "scene" -> SCENES
            "roller" -> ROLLERS
            "eraser" -> ERASER
            else -> PENS
        }
    }
}

internal class CanvasCatalog(input: InputStream) {
    private val rows = input.bufferedReader().useLines { lines -> lines.map { it.split('\t') }.toList() }
    val colors = rows[0].drop(1).map { it.substring(1).toInt(16) or 0xff000000.toInt() }
    val groups = rows[1].drop(1).groupBy(CanvasGroup::of)
    val frames = rows.drop(2).associate { (id, offset, length, w, h) ->
        id to CanvasFrame(offset.toInt(), length.toInt(), w.toFloat(), h.toFloat())
    }
    fun art(tool: String, color: Int) = when (CanvasGroup.of(tool)) {
        CanvasGroup.STAMPS -> "$tool:$color"
        CanvasGroup.STICKERS, CanvasGroup.SHAPES -> tool
        CanvasGroup.ERASER -> "tab-eraser"
        else -> "icon-$tool"
    }
}

internal enum class CanvasMode { GROUP, GRID, ACTION, DRAW, COLOR, SIZE, TURN, CLEAR, LEAVE }
internal enum class CanvasCommand(val text: String) {
    COLOR("color"), SIZE("canvas_size"), TURN("turn"), UNDO("canvas_undo"), REDO("canvas_redo"),
    SNOW("canvas_snow"), SAVE("save"), CLEAR("delete"), SOUND("unmute_sound"), LEAVE("back_nursery")
}
internal enum class CanvasInput(val dx: Int = 0, val dy: Int = 0) {
    UP(dy=-1), DOWN(dy=1), LEFT(dx=-1), RIGHT(dx=1), OK, BACK, MENU
}
internal enum class CanvasEffect {
    CLICK, START, STOP, STAMP, SCENE, UNDO, REDO, SNOW, SAVE, CLEAR, SOUND, EXIT, COLOR, SIZE, TURN
}

/** Menu navigation stays entirely discrete. Only the free cursor uses frame time. */
internal class CanvasGame(val catalog: CanvasCatalog, var muted: Boolean) {
    var mode = CanvasMode.GROUP
        private set
    var group = CanvasGroup.PENS
        private set
    var action = CanvasCommand.COLOR
        private set
    private val indices = IntArray(CanvasGroup.values().size)
    val items get() = catalog.groups.getValue(group)
    var index: Int
        get() = indices[group.ordinal]
        private set(value) { indices[group.ordinal] = value }
    val selected get() = items[index]
    var tool = "marker"
        private set
    val kind get() = CanvasGroup.of(tool)
    val single get() = kind == CanvasGroup.STICKERS || kind == CanvasGroup.STAMPS || kind == CanvasGroup.SHAPES
    var color = catalog.colors.indexOf(0xffe51c23.toInt())
        private set
    var size = 5
        private set
    var angle = 0
        private set
    var choice = 0
        private set
    var active = false
        private set
    var dirty = false
    var x = 800f
        private set
    var y = 450f
        private set
    fun move(dx: Float, dy: Float) {
        x = (x + dx).coerceIn(0f,1600f)
        y = (y + dy).coerceIn(0f,900f)
    }
    fun stop() { active = false }

    fun saveControls(out: DataOutputStream) = with(out) {
        writeBoolean(muted)
        writeBoolean(dirty)
        writeUTF(mode.name)
        writeUTF(group.name)
        writeUTF(action.name)
        indices.forEach(::writeInt)
        writeUTF(tool)
        writeInt(color)
        writeInt(size)
        writeInt(angle)
        writeInt(choice)
        writeFloat(x)
        writeFloat(y)
    }

    fun restoreControls(input: DataInputStream) = with(input) {
        muted = readBoolean()
        dirty = readBoolean()
        mode = CanvasMode.valueOf(readUTF())
        group = CanvasGroup.valueOf(readUTF())
        action = CanvasCommand.valueOf(readUTF())
        for (g in CanvasGroup.entries) {
            indices[g.ordinal] = readInt().also { require(it in catalog.groups.getValue(g).indices) }
        }
        tool = readUTF().also {
            val kind = CanvasGroup.of(it)
            require(kind != CanvasGroup.SCENES && it in catalog.groups.getValue(kind))
        }
        color = readInt().also { require(it in catalog.colors.indices) }
        size = readInt().also { require(it in 0..20) }
        angle = readInt().also { require(it in 0..315 && it % 45 == 0) }
        val choices = when (mode) {
            CanvasMode.COLOR -> catalog.colors.indices
            CanvasMode.TURN -> 0..7
            else -> 0..20
        }
        choice = readInt().also { require(it in choices) }
        if (mode == CanvasMode.CLEAR || mode == CanvasMode.LEAVE) choice = 0
        x = readFloat().also { require(it in 0f..1600f) }
        y = readFloat().also { require(it in 0f..900f) }
        stop()
    }

    fun exportFinished(result: PictureResult) {
        if (result.inGallery) dirty = false
    }

    fun key(key: CanvasInput): CanvasEffect {
        val dx = key.dx
        val dy = key.dy
        val ok = key == CanvasInput.OK
        if (key == CanvasInput.MENU) {
            stop()
            mode = if (mode == CanvasMode.ACTION) CanvasMode.GROUP else CanvasMode.ACTION
            return CanvasEffect.CLICK
        }
        if (key == CanvasInput.BACK) {
            stop()
            mode = when (mode) {
                CanvasMode.GROUP -> {
                    if (!dirty) return CanvasEffect.EXIT
                    choice = 0
                    CanvasMode.LEAVE
                }
                CanvasMode.GRID, CanvasMode.ACTION -> CanvasMode.GROUP
                CanvasMode.DRAW -> CanvasMode.GRID
                CanvasMode.LEAVE -> CanvasMode.GROUP
                else -> CanvasMode.ACTION
            }
            return CanvasEffect.CLICK
        }
        when (mode) {
            CanvasMode.GROUP -> when {
                ok || dx > 0 -> mode = CanvasMode.GRID
                dx < 0 -> mode = CanvasMode.ACTION
                else -> group = CanvasGroup.values()[(group.ordinal + dy).mod(indices.size)]
            }
            CanvasMode.GRID -> when {
                ok -> {
                    if (group == CanvasGroup.SCENES) return CanvasEffect.SCENE
                    tool = selected
                    mode = CanvasMode.DRAW
                }
                dx < 0 && index % 4 == 0 -> mode = CanvasMode.GROUP
                dx > 0 && (index % 4 == 3 || index == items.lastIndex) -> mode = CanvasMode.ACTION
                dy < 0 && index < 4 -> index = minOf(items.lastIndex, items.lastIndex / 4 * 4 + index)
                dy > 0 && index / 4 == items.lastIndex / 4 -> index %= 4
                else -> index = (index + dx + 4 * dy).coerceIn(items.indices)
            }
            CanvasMode.DRAW -> {
                if (ok) {
                    dirty = true
                    if (single) return CanvasEffect.STAMP
                    active = !active
                    return if (active) CanvasEffect.START else CanvasEffect.STOP
                }
                move(dx * 7f, dy * 7f)
            }
            CanvasMode.ACTION -> when {
                dx < 0 -> mode = CanvasMode.GRID
                dx > 0 -> mode = CanvasMode.GROUP
                !ok -> action = CanvasCommand.values()[(action.ordinal + dy).mod(CanvasCommand.values().size)]
                else -> when (action) {
                    CanvasCommand.COLOR -> { mode = CanvasMode.COLOR; choice = color }
                    CanvasCommand.SIZE -> { mode = CanvasMode.SIZE; choice = size }
                    CanvasCommand.TURN -> { mode = CanvasMode.TURN; choice = angle / 45 }
                    CanvasCommand.UNDO -> return CanvasEffect.UNDO
                    CanvasCommand.REDO -> return CanvasEffect.REDO
                    CanvasCommand.SNOW -> return CanvasEffect.SNOW
                    CanvasCommand.SAVE -> return CanvasEffect.SAVE
                    CanvasCommand.SOUND -> { muted = !muted; return CanvasEffect.SOUND }
                    CanvasCommand.CLEAR -> { mode = CanvasMode.CLEAR; choice = 0 }
                    CanvasCommand.LEAVE -> {
                        if (!dirty) return CanvasEffect.EXIT
                        mode = CanvasMode.LEAVE
                        choice = 0
                    }
                }
            }
            CanvasMode.COLOR -> if (ok) {
                color = choice
                mode = CanvasMode.GRID
                return CanvasEffect.COLOR
            } else choice = (choice + dx + dy * 5).mod(catalog.colors.size)
            CanvasMode.SIZE -> if (ok) {
                size = choice
                mode = CanvasMode.GRID
            } else {
                choice = (choice + dx - dy).coerceIn(0,20)
                return CanvasEffect.SIZE
            }
            CanvasMode.TURN -> if (ok) {
                angle = choice * 45
                mode = CanvasMode.GRID
            } else {
                choice = (choice + dx - dy).mod(8)
                return CanvasEffect.TURN
            }
            CanvasMode.CLEAR, CanvasMode.LEAVE -> if (ok) {
                val leave = mode == CanvasMode.LEAVE
                mode = if (leave) CanvasMode.GROUP else CanvasMode.ACTION
                if (choice == 1) return if (leave) CanvasEffect.EXIT else CanvasEffect.CLEAR
            } else choice = 1 - choice
        }
        return CanvasEffect.CLICK
    }
}
