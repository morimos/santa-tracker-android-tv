/* Copyright 2015 Google Inc. All rights reserved. Copyright 2020 Google LLC.
 * Apache-2.0. Native TV adaptation of Season of Giving. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import kotlin.math.hypot
import kotlin.random.Random

internal data class GivingFrame(val offset: Int, val length: Int, val w: Int, val h: Int)

internal class GivingCatalog(input: InputStream) {
    private val rows = input.bufferedReader().useLines { lines -> lines.map { it.split('\t') }.toList() }
    val motifs = rows[0].drop(1)
    val pens = rows[1].drop(1)
    val colors = rows[2].drop(1).map { token ->
        when (token) {
            "rainbow" -> 0
            "#fff" -> -1
            else -> token.substring(1).toInt(16) or 0xff000000.toInt()
        }
    }
    val frames = rows.drop(3).associate { (id,start,count,w,h) ->
        id to GivingFrame(start.toInt(),count.toInt(),w.toInt(),h.toInt())
    }
    val organizations = listOf("Khan Academy","Libraries Without Borders","Code.org","DonorsChoose","Pratham Books")
    val keys = listOf("khan","lwb","code","donorschoose","pratham")
}

internal enum class GivingMode { GALLERY, DRAW, PENS, SIZE, ACTION, INFO, CLEAR, LEAVE }
internal enum class GivingAction { ORNAMENT, INFO, SAVE, CLEAR, SOUND, GALLERY, EXIT }
internal enum class GivingInput(val dx: Int = 0, val dy: Int = 0) {
    UP(dy=-1), DOWN(dy=1), LEFT(dx=-1), RIGHT(dx=1), OK, BACK, MENU
}
internal enum class GivingEffect { CLICK, SWITCH, SIZE, MOVE, START, STOP, SCROLL, CLEAR, SAVE, SOUND, EXIT }

/** The original drawing area is a circle with a 560-unit diameter. Keep all
 * pointer positions and widths in those units regardless of the TV resolution. */
internal class GivingGame(val catalog: GivingCatalog, var muted: Boolean, private val random: Random = Random.Default) {
    var mode = GivingMode.GALLERY
        private set
    var index = 0
        private set
    val motif get() = catalog.motifs[index]
    var pen = 0
        private set
    var selected = 0
        private set
    var size = 4
        private set
    val strokeWidth get() = size * 10f
    var sizeChoice = size
        private set
    var action = GivingAction.ORNAMENT
        private set
    var confirm = false
        private set
    var drawing = false
        private set
    val erasing get() = catalog.pens[pen] == "eraser"
    var ink = catalog.colors[0]
        private set
    var x = 0f
        private set
    var y = 0f
        private set
    private var dirty = 0
    val unsaved get() = dirty != 0
    fun saved(ornament: Int = index) { dirty = dirty and (1 shl ornament).inv() }

    fun saveControls(out: DataOutputStream) = with(out) {
        writeBoolean(muted)
        writeInt(dirty)
        writeUTF(mode.name)
        writeInt(index)
        writeInt(pen)
        writeInt(selected)
        writeInt(size)
        writeInt(sizeChoice)
        writeUTF(action.name)
        writeInt(ink)
        writeFloat(x)
        writeFloat(y)
    }

    fun restoreControls(input: DataInputStream) = with(input) {
        muted = readBoolean()
        dirty = readInt().also { require(it in 0 until (1 shl catalog.motifs.size)) }
        mode = GivingMode.valueOf(readUTF())
        index = readInt().also { require(it in catalog.motifs.indices) }
        pen = readInt().also { require(it in catalog.pens.indices) }
        selected = readInt().also { require(it in catalog.pens.indices) }
        size = readInt().also { require(it in 1..4) }
        sizeChoice = readInt().also { require(it in 1..4) }
        action = GivingAction.valueOf(readUTF())
        ink = readInt()
        x = readFloat().also { require(it in -281f..281f) }
        y = readFloat().also { require(it in -281f..281f) }
        confirm = false
        stop()
    }

    fun exportFinished(ornament: Int, result: PictureResult) {
        if (result.inGallery) saved(ornament)
    }

    fun stop() { drawing = false }

    fun move(dx: Float, dy: Float) {
        if (mode != GivingMode.DRAW) return
        val scale = 280f / maxOf(280f,hypot(x+dx,y+dy))
        x = (x+dx)*scale
        y = (y+dy)*scale
    }
    private fun change(step: Int): GivingEffect {
        index = (index+step).mod(catalog.motifs.size)
        x = 0f
        y = 0f
        return GivingEffect.SWITCH
    }
    private fun actions() {
        action = GivingAction.ORNAMENT
        mode = GivingMode.ACTION
    }
    private fun pens() {
        selected = pen
        mode = GivingMode.PENS
    }
    private fun leave(): GivingEffect {
        if (!unsaved) return GivingEffect.EXIT
        confirm = false
        mode = GivingMode.LEAVE
        return GivingEffect.CLICK
    }

    fun key(key: GivingInput): GivingEffect {
        val dx = key.dx
        val dy = key.dy
        val ok = key == GivingInput.OK
        if (key == GivingInput.BACK) {
            stop()
            when (mode) {
                GivingMode.GALLERY -> return leave()
                GivingMode.DRAW -> pens()
                GivingMode.PENS, GivingMode.ACTION, GivingMode.LEAVE -> mode = GivingMode.GALLERY
                GivingMode.SIZE -> pens()
                GivingMode.INFO, GivingMode.CLEAR -> mode = GivingMode.ACTION
            }
            return GivingEffect.CLICK
        }
        if (key == GivingInput.MENU) {
            stop()
            when (mode) {
                GivingMode.DRAW, GivingMode.PENS -> actions()
                GivingMode.ACTION -> mode = GivingMode.DRAW
                else -> Unit
            }
            return GivingEffect.CLICK
        }
        when (mode) {
            GivingMode.GALLERY -> if (ok) mode = GivingMode.DRAW else return change(dx+dy)
            GivingMode.DRAW -> {
                if (!ok) {
                    move(dx*5f,dy*5f)
                    return GivingEffect.MOVE
                }
                drawing = !drawing
                if (!drawing) return GivingEffect.STOP
                // The Web rainbow crayon chooses one color per stroke, not per pixel.
                ink = if (catalog.pens[pen] == "rainbow") random.nextInt(0x1000000) or 0xff000000.toInt()
                    else catalog.colors[pen]
                dirty = dirty or (1 shl index)
                return GivingEffect.START
            }
            GivingMode.PENS -> when {
                ok -> { pen = selected; mode = GivingMode.DRAW }
                dx < 0 && selected%3 == 0 || dx > 0 && selected%3 == 2 -> actions()
                selected+dy*3 !in catalog.pens.indices -> { sizeChoice = size; mode = GivingMode.SIZE }
                else -> selected += dx+dy*3
            }
            GivingMode.SIZE -> when {
                ok -> { size = sizeChoice; mode = GivingMode.DRAW; return GivingEffect.SIZE }
                dy != 0 -> { selected = (if (dy < 0) 9 else 0)+selected%3; mode = GivingMode.PENS }
                else -> { sizeChoice = (sizeChoice+dx).coerceIn(1,4); return GivingEffect.SIZE }
            }
            GivingMode.ACTION -> when {
                dy != 0 -> action = GivingAction.values()[(action.ordinal+dy).mod(GivingAction.values().size)]
                dx != 0 -> if (action == GivingAction.ORNAMENT) return change(dx) else pens()
                ok -> when (action) {
                    GivingAction.ORNAMENT -> mode = GivingMode.DRAW
                    GivingAction.INFO -> mode = GivingMode.INFO
                    GivingAction.SAVE -> return GivingEffect.SAVE
                    GivingAction.CLEAR -> { confirm = false; mode = GivingMode.CLEAR }
                    GivingAction.SOUND -> { muted = !muted; return GivingEffect.SOUND }
                    GivingAction.GALLERY -> mode = GivingMode.GALLERY
                    GivingAction.EXIT -> return leave()
                }
            }
            GivingMode.INFO -> if (ok) mode = GivingMode.ACTION else return GivingEffect.SCROLL
            GivingMode.CLEAR, GivingMode.LEAVE -> if (ok) {
                val exit = mode == GivingMode.LEAVE
                mode = if (exit) GivingMode.GALLERY else GivingMode.ACTION
                if (confirm) {
                    if (exit) return GivingEffect.EXIT
                    saved()
                    return GivingEffect.CLEAR
                }
            } else confirm = !confirm
        }
        return GivingEffect.CLICK
    }
}
