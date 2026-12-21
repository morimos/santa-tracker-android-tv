/* Google Santa Tracker Snowbox, Copyright 2020 Google LLC.
 * Native TV adaptation under Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import kotlin.math.*

internal enum class SnowboxShape(
    val label: String, val tint: Int = 0x56b8e1, val width: Float = 1f,
    val height: Float = 1f, val depth: Float = 1f
) {
    CUBE("box_cube"), TREE("tree",0x03b4ca,.76f,2.05f,.74f),
    GIFT("gift",0x009bff,1.03f,1.17f,1.03f), SNOWMAN("box_snowman",0xffffff),
    ARCH("box_arch",width = 2.01f), SPHERE("box_sphere"), PYRAMID("box_pyramid"), PRISM("box_prism")
}

internal enum class SnowboxMode {
    PALETTE, OBJECTS, ACTIONS, TOOLS, PLACE, MOVE, TURN, SIZE, COLOR, CAMERA, ZOOM, GIF, PAUSE, RESET, LEAVE
}

internal enum class SnowboxCue { HOVER, SELECT, CANCEL, IMPACT, COLORS, SIZE, IN, OUT, SAVE, SAVED }
internal enum class SnowboxKey { LEFT, RIGHT, UP, DOWN, OK, BACK, MENU }

internal data class SnowboxCamera(var yaw: Float = 0f, var pitch: Float = 27f, var zoom: Int = 100)

internal data class SnowboxPiece(
    val shape: SnowboxShape, var x: Float = 0f, var y: Float = 0f, var z: Float = 0f,
    var yaw: Float = if (shape == SnowboxShape.SNOWMAN) -90f else 0f,
    var pitch: Float = 0f, var size: Int = 24, var tint: Int = shape.tint, var speed: Float = 0f
) {
    val scale get() = size / 10f
    private val round get() = shape == SnowboxShape.SPHERE || shape == SnowboxShape.SNOWMAN
    private val angle get() = Math.toRadians(pitch.toDouble())
    val halfHeight get() = scale * .5f * if (round) 1f else
        (shape.height * abs(cos(angle)) + shape.depth * abs(sin(angle))).toFloat()
    private val halfDepth get() = scale * .5f * if (round) 1f else
        (shape.depth * abs(cos(angle)) + shape.height * abs(sin(angle))).toFloat()
    val radius get() = max(scale * shape.width * .5f,halfDepth)

    // Intersect projections on both yawed footprints. Round pieces use their circular radius.
    fun touches(other: SnowboxPiece): Boolean {
        val dx = x - other.x
        val dz = z - other.z
        if (dx * dx + dz * dz >= (radius + other.radius).let { 2 * it * it }) return false
        if (round && other.round) return hypot(dx,dz) < radius + other.radius - .01f
        fun intersects(a: SnowboxPiece, b: SnowboxPiece): Boolean {
            val axis = Math.toRadians(a.yaw.toDouble())
            val diff = axis - Math.toRadians(b.yaw.toDouble())
            val c = abs(cos(diff))
            val s = abs(sin(diff))
            val bx = b.scale * b.shape.width * .5f
            val bz = b.halfDepth
            val ux = abs(dx * cos(axis) - dz * sin(axis)) - a.scale * a.shape.width * .5f
            val uz = abs(dx * sin(axis) + dz * cos(axis)) - a.halfDepth
            if (b.round) return hypot(max(0.0,ux),max(0.0,uz)) < b.radius - .01
            return ux < bx * c + bz * s - .01 && uz < bx * s + bz * c - .01
        }
        return (round || intersects(this,other)) && (other.round || intersects(other,this))
    }
}

/** Main-thread editor. The renderer only receives copies. A pending edit never mutates the stack. */
internal class SnowboxGame(var muted: Boolean) {
    val palette = intArrayOf(0xffffff,0x56b8e1,0xffe14d,0xfa9664,0xee6262,0xe17be3,0x7f54fa,0x3399ff,0x03b4ca,0x6bc86e)
    val actions = listOf("move","turn","color","box_size","delete")
    val tools = listOf("box_camera","box_zoom","save")
    val pieces = mutableListOf<SnowboxPiece>()
    val defaults = SnowboxShape.entries.map { it.tint }.toIntArray()
    var sound: ((SnowboxCue) -> Unit)? = null
    var camera = SnowboxCamera()
    private var oldCamera = camera.copy()
    var mode = SnowboxMode.PALETTE
    private var previous = mode
    var shape = 0
    var selected = 0
    var action = 0
    var tool = 0
    var pauseItem = 0
    var confirm = false
    var draft: SnowboxPiece? = null
    var exit = false
    var message: String? = null
    var moving = false
        private set
    var unsaved = false
        private set
    val paused get() = mode == SnowboxMode.PAUSE || mode == SnowboxMode.RESET || mode == SnowboxMode.LEAVE
    val highlighted get() = if (mode == SnowboxMode.OBJECTS || mode == SnowboxMode.ACTIONS) selected else -1

    fun exportFinished(result: PictureResult) {
        if (result.inGallery) unsaved = false
    }

    /** At most 48 objects and one preview. Never resume a GIF capture or a destructive choice. */
    fun snapshot(): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeInt(1)
            out.writeBoolean(muted)
            out.writeBoolean(unsaved)
            out.writeBoolean(moving)
            val edit = when {
                paused -> previous
                mode == SnowboxMode.GIF -> SnowboxMode.TOOLS
                else -> mode
            }
            out.writeUTF(edit.name)
            out.writeInt(shape)
            out.writeInt(selected)
            out.writeInt(action)
            out.writeInt(tool)
            defaults.forEach(out::writeInt)
            fun view(c: SnowboxCamera) {
                out.writeFloat(c.yaw)
                out.writeFloat(c.pitch)
                out.writeInt(c.zoom)
            }
            view(camera)
            view(oldCamera)
            fun piece(p: SnowboxPiece) {
                out.writeUTF(p.shape.name)
                out.writeFloat(p.x)
                out.writeFloat(p.y)
                out.writeFloat(p.z)
                out.writeFloat(p.yaw)
                out.writeFloat(p.pitch)
                out.writeInt(p.size)
                out.writeInt(p.tint)
                out.writeFloat(p.speed)
            }
            out.writeInt(pieces.size)
            pieces.forEach(::piece)
            out.writeBoolean(draft != null)
            draft?.let(::piece)
        }
        return bytes.toByteArray()
    }

    companion object {
        fun restore(bytes: ByteArray): SnowboxGame? {
            if (bytes.size > 4096) return null
            return try {
                DataInputStream(bytes.inputStream()).use { input ->
                    require(input.readInt() == 1)
                    SnowboxGame(input.readBoolean()).apply {
                        unsaved = input.readBoolean()
                        moving = input.readBoolean()
                        mode = SnowboxMode.valueOf(input.readUTF())
                        require(!paused && mode != SnowboxMode.GIF)
                        shape = input.readInt().also { require(it in defaults.indices) }
                        selected = input.readInt()
                        action = input.readInt().also { require(it in actions.indices) }
                        tool = input.readInt().also { require(it in tools.indices) }
                        fun tint() = input.readInt().also { require(it in 0..0xffffff) }
                        for (i in defaults.indices) defaults[i] = tint()
                        fun angle() = input.readFloat().also { require(it in -90f..360f) }
                        fun view() = SnowboxCamera(angle(),
                            input.readFloat().also { require(it in 5f..72f) },
                            input.readInt().also { require(it in 70..170) })
                        camera = view()
                        oldCamera = view()
                        fun piece() = SnowboxPiece(SnowboxShape.valueOf(input.readUTF()),
                            input.readFloat().also { require(it in -19f..19f) },
                            input.readFloat().also { require(it in 0f..600f) },
                            input.readFloat().also { require(it in -19f..19f) },
                            angle(), angle(), input.readInt().also { require(it in 5..40) },
                            tint(), input.readFloat().also { require(it in -200f..200f) })
                        val count = input.readInt()
                        require(count in 0..48 && selected in 0..max(0,count-1))
                        repeat(count) { pieces.add(piece()) }
                        if (input.readBoolean()) draft = piece()
                        val editing = mode in listOf(SnowboxMode.MOVE, SnowboxMode.TURN,
                            SnowboxMode.COLOR, SnowboxMode.SIZE)
                        if (editing || mode == SnowboxMode.OBJECTS || mode == SnowboxMode.ACTIONS)
                            require(pieces.isNotEmpty())
                        if (mode == SnowboxMode.PLACE) require(count < 48)
                        require((draft != null) == (editing || mode == SnowboxMode.PLACE))
                        require(input.read() == -1)
                        pause()
                    }
                }
            } catch (_: IOException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }
    }

    fun pause() {
        if (paused || mode == SnowboxMode.GIF) return
        previous = mode
        pauseItem = 0
        mode = SnowboxMode.PAUSE
    }

    private fun cancel() {
        mode = when (mode) {
            SnowboxMode.PALETTE -> { pause(); return }
            SnowboxMode.OBJECTS, SnowboxMode.TOOLS, SnowboxMode.PLACE -> SnowboxMode.PALETTE
            SnowboxMode.ACTIONS -> SnowboxMode.OBJECTS
            SnowboxMode.CAMERA, SnowboxMode.ZOOM -> { camera = oldCamera; SnowboxMode.TOOLS }
            SnowboxMode.RESET, SnowboxMode.LEAVE -> SnowboxMode.PAUSE
            SnowboxMode.PAUSE -> previous
            SnowboxMode.GIF -> return
            else -> SnowboxMode.ACTIONS
        }
        if (mode == SnowboxMode.PALETTE || mode == SnowboxMode.ACTIONS) draft = null
    }

    private fun applyDraft() {
        val p = checkNotNull(draft)
        val fresh = mode == SnowboxMode.PLACE
        val floor = support(p)
        if (!fresh) pieces.removeAt(selected)
        p.y = floor + p.halfHeight + if (fresh || mode == SnowboxMode.MOVE) 2.5f else 0f
        p.speed = 0f
        selected = if (fresh) pieces.size else selected
        pieces.add(selected,p)
        unsaved = true
        defaults[p.shape.ordinal] = p.tint
        draft = null
        moving = true
        mode = if (fresh) SnowboxMode.PALETTE else SnowboxMode.ACTIONS
    }

    private fun support(p: SnowboxPiece): Float {
        // An in-place edit must not lift the bottom of a stack onto its own roof.
        val limit = if (mode == SnowboxMode.PLACE || mode == SnowboxMode.MOVE) Float.MAX_VALUE
            else pieces[selected].let { it.y - it.halfHeight + .01f }
        var floor = 0f
        pieces.forEachIndexed { index, piece ->
            val top = piece.y + piece.halfHeight
            if ((mode == SnowboxMode.PLACE || index != selected) &&
                top <= limit && top > floor && p.touches(piece)) floor = top
        }
        return floor
    }

    private fun preview(p: SnowboxPiece) {
        val factor = (18.225f - p.radius) / max(.01f,hypot(p.x,p.z))
        if (factor < 1f) { p.x *= factor; p.z *= factor }
        p.y = support(p) + p.halfHeight + .35f
        draft = p
    }

    /** Fixed 60 Hz vertical rigid-body integration. Resolve supports from bottom to top. */
    fun step() {
        if (!moving || paused || draft != null || mode == SnowboxMode.GIF) return
        moving = false
        var impact = false
        val order = pieces.sortedBy { it.y - it.halfHeight }
        order.forEachIndexed { index, piece ->
            var support = 0f
            for (i in 0 until index) {
                val below = order[i]
                val top = below.y + below.halfHeight
                if (top > support && piece.touches(below)) support = top
            }
            piece.speed -= 9.8f / 60f
            piece.y += piece.speed / 60f
            if (piece.y <= support + piece.halfHeight) {
                piece.y = support + piece.halfHeight
                if (piece.speed < -2f) impact = true
                piece.speed = if (piece.speed < -4f) -piece.speed * .05f else 0f
            }
            if (piece.speed != 0f) moving = true
        }
        if (impact) sound?.invoke(SnowboxCue.IMPACT)
    }

    fun key(key: SnowboxKey) {
        if (mode == SnowboxMode.GIF) return
        message = null
        if (key == SnowboxKey.BACK || key == SnowboxKey.MENU) {
            if (key == SnowboxKey.BACK || paused) cancel() else pause()
            sound?.invoke(SnowboxCue.CANCEL)
            return
        }
        val dx = when (key) { SnowboxKey.LEFT -> -1; SnowboxKey.RIGHT -> 1; else -> 0 }
        val dy = when (key) { SnowboxKey.UP -> -1; SnowboxKey.DOWN -> 1; else -> 0 }
        val ok = key == SnowboxKey.OK
        fun cycle(i: Int, n: Int, step: Int = dx) = (i + step + n) % n
        var cue = if (ok) SnowboxCue.SELECT else SnowboxCue.HOVER
        when (mode) {
            SnowboxMode.PALETTE -> when {
                ok && pieces.size >= 48 -> message = "box_full"
                ok -> {
                    mode = SnowboxMode.PLACE
                    preview(SnowboxPiece(SnowboxShape.entries[shape],tint = defaults[shape]))
                }
                dy < 0 && pieces.isNotEmpty() -> mode = SnowboxMode.OBJECTS
                dy > 0 -> mode = SnowboxMode.TOOLS
                else -> shape = cycle(shape,SnowboxShape.entries.size)
            }
            SnowboxMode.OBJECTS -> when {
                ok -> { action = 0; mode = SnowboxMode.ACTIONS }
                dy > 0 -> mode = SnowboxMode.PALETTE
                else -> selected = cycle(selected,pieces.size)
            }
            SnowboxMode.ACTIONS -> when {
                !ok -> action = cycle(action,actions.size,dx + dy)
                action == 4 -> {
                    pieces.removeAt(selected)
                    unsaved = pieces.isNotEmpty()
                    selected = min(selected,max(0,pieces.lastIndex))
                    moving = true
                    mode = if (pieces.isEmpty()) SnowboxMode.PALETTE else SnowboxMode.OBJECTS
                }
                else -> {
                    mode = listOf(SnowboxMode.MOVE,SnowboxMode.TURN,SnowboxMode.COLOR,SnowboxMode.SIZE)[action]
                    preview(pieces[selected].copy())
                    if (mode == SnowboxMode.COLOR) cue = SnowboxCue.COLORS
                }
            }
            SnowboxMode.TOOLS -> when {
                ok -> {
                    oldCamera = camera.copy()
                    mode = listOf(SnowboxMode.CAMERA,SnowboxMode.ZOOM,SnowboxMode.GIF)[tool]
                    if (mode == SnowboxMode.GIF) cue = SnowboxCue.SAVE
                }
                dy < 0 -> mode = SnowboxMode.PALETTE
                else -> tool = cycle(tool,tools.size)
            }
            SnowboxMode.CAMERA, SnowboxMode.ZOOM -> if (ok) {
                if (camera != oldCamera && pieces.isNotEmpty()) unsaved = true
                mode = SnowboxMode.TOOLS
            } else if (mode == SnowboxMode.CAMERA) {
                camera.yaw = (camera.yaw + dx * 45f + 360f) % 360f
                camera.pitch = (camera.pitch - dy * 22.5f).coerceIn(5f,72f)
            } else {
                camera.zoom = (camera.zoom + 10 * (dx - dy)).coerceIn(70,170)
                cue = if (dx - dy > 0) SnowboxCue.IN else SnowboxCue.OUT
            }
            SnowboxMode.PAUSE -> if (!ok) pauseItem = cycle(pauseItem,4,dy + dx) else when (pauseItem) {
                0 -> cancel()
                1 -> { mode = SnowboxMode.RESET; confirm = false }
                2 -> muted = !muted
                else -> {
                    val adjusting = previous == SnowboxMode.CAMERA || previous == SnowboxMode.ZOOM
                    if (unsaved || draft != null || (adjusting && camera != oldCamera && pieces.isNotEmpty())) {
                        mode = SnowboxMode.LEAVE
                        confirm = false
                    } else exit = true
                }
            }
            SnowboxMode.RESET, SnowboxMode.LEAVE -> when {
                !ok -> confirm = !confirm
                !confirm -> cancel()
                mode == SnowboxMode.LEAVE -> exit = true
                else -> {
                    unsaved = false
                    pieces.clear()
                    draft = null
                    camera = SnowboxCamera()
                    shape = 0
                    selected = 0
                    tool = 0
                    SnowboxShape.entries.forEach { defaults[it.ordinal] = it.tint }
                    mode = SnowboxMode.PALETTE
                }
            }
            else -> if (ok) applyDraft() else {
                val p = checkNotNull(draft)
                when (mode) {
                    SnowboxMode.TURN -> {
                        p.yaw = (p.yaw + dx * 45f + 360f) % 360f
                        p.pitch = (p.pitch + dy * 45f + 360f) % 360f
                    }
                    SnowboxMode.COLOR -> p.tint = palette[cycle(palette.indexOf(p.tint).coerceAtLeast(0),palette.size,dx + dy)]
                    SnowboxMode.SIZE -> {
                        p.size = (p.size + 2 * (dx - dy)).coerceIn(5,40)
                        cue = SnowboxCue.SIZE
                    }
                    else -> {
                        val angle = Math.toRadians(camera.yaw.toDouble())
                        p.x += (dx * cos(angle) + dy * sin(angle)).toFloat() * .6f
                        p.z += (dy * cos(angle) - dx * sin(angle)).toFloat() * .6f
                    }
                }
                preview(p)
            }
        }
        sound?.invoke(cue)
    }
}
