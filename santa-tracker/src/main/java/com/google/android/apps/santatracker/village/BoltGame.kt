/* Google Santa Tracker Build & Bolt, Copyright 2020 Google LLC.
 * Native TV adaptation under Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

internal enum class BoltPhase { SELECT, JOIN, HELP, READY, PLAY, PAUSE, RESULT, EXIT }
internal enum class BoltKey { LEFT, RIGHT, UP, DOWN, OK, BACK, MENU }
internal enum class BoltCue { START, COUNT, GO, THUD, PENGUIN, BUMP, FALL, SPAWN, PICK, COMPLETE, GIFT, LEVEL, WIN }

internal class BoltElf(val id: Int, private val spawn: Pair<Float,Float>) {
    var x = spawn.first
    var y = spawn.second
    var vx = 0f
    var vy = 0f
    var face = BoltKey.DOWN
    val inventory = linkedSetOf<Int>()
    var delivered = 0
    var falling = 0
    var ice = false
    var bump = 0
    var blocked = 0
    var heldSince = 0
    var flash = 0
    var wrong = 0
    val walking get() = abs(vx) + abs(vy) > .0001f
    private val held = BooleanArray(4)
    private val tap = IntArray(4)

    fun direction(key: BoltKey, down: Boolean) {
        if (down && !held[key.ordinal]) tap[key.ordinal] = 7
        held[key.ordinal] = down
    }
    fun release() {
        held.fill(false)
        tap.fill(0)
    }
    fun respawn() {
        x = spawn.first
        y = spawn.second
        vx = 0f
        vy = 0f
        ice = false
        inventory.clear()
        face = BoltKey.DOWN
        release()
    }

    private fun axis(value: Float, negative: Int): Float {
        fun active(i: Int) = if (held[i] || tap[i] > 0) 1 else 0
        val sign = active(negative + 1) - active(negative)
        val speed = if (ice) .02f else .01f
        val brake = if (ice) .00025f else .0005f
        if (sign == 0) return when {
            value < 0 -> min(0f, value + brake)
            else -> max(0f, value - brake)
        }
        if (negative == 0) face = if (sign < 0) BoltKey.LEFT else BoltKey.RIGHT
        else face = if (sign < 0) BoltKey.UP else BoltKey.DOWN
        val drag = if (value * sign < 0) brake else 0f
        return (value + sign * (speed / 20f + drag)).coerceIn(-speed,speed)
    }

    fun accelerate() {
        vx = axis(vx,0)
        vy = axis(vy,2)
        for (i in tap.indices) if (tap[i] > 0) tap[i]--
    }

    fun push(dx: Float, dy: Float, strength: Float) {
        val dist = hypot(dx,dy)
        vx = if (dist < .001f) strength else dx * strength / dist
        vy = if (dist < .001f) 0f else dy * strength / dist
        bump = 12
    }
}

internal class BoltGame(val levels: List<BoltLevel>, var muted: Boolean,
                        private val sound: (BoltCue) -> Unit = {}, initialDuel: Boolean = false) {
    var phase = BoltPhase.SELECT
        private set
    var two = initialDuel
        private set
    private val devices = IntArray(2) { NO_DEVICE }
    val missing get() = devices.indexOf(NO_DEVICE)
    private var rejoin: BoltPhase? = null
    private var resumePhase = BoltPhase.PLAY
    var option = 0
        private set
    var index = 0
        private set
    val level get() = levels[index]
    val last get() = index == levels.lastIndex
    val scores = List(2) { mutableListOf<String>() }
    var elves = emptyList<BoltElf>()
        private set
    var boxes = emptyList<BoltBox>()
        private set
    var sliders = emptyList<BoltSlider>()
        private set
    private var solids = emptyList<BoltRect>()
    private val closed = mutableSetOf<BoltBox>()
    fun isClosed(box: BoltBox) = box in closed
    var frame = 0
        private set
    var readyTicks = 0
        private set
    val countdown get() = when {
        readyTicks > 270 -> -1
        readyTicks > 90 -> (readyTicks - 31) / 60
        else -> 0
    }
    val seconds get() = max(0,level.seconds - frame / 60)
    private var accumulator = 0.0
    val active get() = phase == BoltPhase.READY || phase == BoltPhase.PLAY

    private fun setup(withSound: Boolean = true) {
        elves = List(if (two) 2 else 1) { BoltElf(it,level.starts[it]) }
        boxes = level.boxes.filter { two || it.owner == 0 }
        solids = level.walls + level.tables.map { it.area } + boxes.map { it.area } + level.fences
        sliders = level.tracks.map { BoltSlider(it) }
        closed.clear()
        readyTicks = 360
        frame = 0
        accumulator = 0.0
        phase = BoltPhase.READY
        if (withSound) sound(BoltCue.LEVEL)
    }

    private fun restart() {
        index = 0
        scores.forEach { it.clear() }
        setup()
    }

    fun pause() {
        elves.forEach { it.release() }
        if (active) {
            resumePhase = phase
            phase = BoltPhase.PAUSE
            option = 0
        }
    }

    // Virtual remotes can have a negative Android device ID, including -1.
    private companion object { const val NO_DEVICE = Int.MIN_VALUE }

    fun checkDevices(available: (Int) -> Boolean) {
        devices.filter { it >= 0 && !available(it) }.forEach(::disconnected)
    }

    fun disconnected(device: Int) {
        if (phase == BoltPhase.SELECT || phase == BoltPhase.EXIT || device !in devices) return
        pause()
        if (!two) return
        devices[devices.indexOf(device)] = NO_DEVICE
        if (phase != BoltPhase.JOIN) rejoin = phase
        phase = BoltPhase.JOIN
    }

    fun key(device: Int, key: BoltKey, down: Boolean = true) {
        val player = if (!two || device == devices[0]) 0 else if (device == devices[1]) 1 else -1
        if (key.ordinal < 4 && phase == BoltPhase.PLAY) {
            elves.getOrNull(player)?.direction(key,down)
            return
        }
        if (!down) return
        val ok = key == BoltKey.OK
        val back = key == BoltKey.BACK
        val move = when (key) {
            BoltKey.LEFT, BoltKey.UP -> -1
            BoltKey.RIGHT, BoltKey.DOWN -> 1
            else -> 0
        }
        when (phase) {
            BoltPhase.SELECT -> when {
                move != 0 -> two = !two
                back -> phase = BoltPhase.EXIT
                ok -> {
                    devices[0] = device
                    devices[1] = NO_DEVICE
                    rejoin = null
                    phase = if (two) BoltPhase.JOIN else BoltPhase.HELP
                    sound(BoltCue.START)
                }
            }
            BoltPhase.JOIN -> when {
                back -> phase = BoltPhase.SELECT
                ok && device !in devices -> {
                    devices[missing] = device
                    if (missing == -1) {
                        phase = rejoin ?: BoltPhase.HELP
                        rejoin = null
                    }
                    sound(BoltCue.START)
                }
            }
            BoltPhase.HELP -> when {
                back -> phase = BoltPhase.SELECT
                ok -> restart()
            }
            BoltPhase.READY -> when {
                back || key == BoltKey.MENU -> pause()
                ok -> begin()
            }
            BoltPhase.PLAY -> when {
                back || key == BoltKey.MENU -> pause()
                ok -> elves.getOrNull(player)?.let { interact(it) }
            }
            BoltPhase.PAUSE -> when {
                move != 0 -> option = Math.floorMod(option + move,4)
                back || key == BoltKey.MENU -> phase = resumePhase
                ok -> when (option) {
                    0 -> phase = resumePhase
                    1 -> restart()
                    2 -> muted = !muted
                    3 -> phase = BoltPhase.EXIT
                }
            }
            BoltPhase.RESULT -> when {
                back -> phase = BoltPhase.EXIT
                ok && last -> phase = BoltPhase.SELECT
                ok -> { index++; setup() }
            }
            BoltPhase.EXIT -> Unit
        }
    }

    private fun begin() {
        if (readyTicks > 90) sound(BoltCue.GO)
        readyTicks = 0
        phase = BoltPhase.PLAY
    }

    private fun interact(e: BoltElf) {
        if (e.falling > 0) return
        val box = boxes.firstOrNull { it.owner == e.id && !isClosed(it) && it.area.near(e) }
        val table = level.tables.firstOrNull { it.area.near(e) }
        if (box != null && e.inventory.size == level.parts) {
            closed.add(box)
            scores[e.id].add(level.toy)
            e.inventory.clear()
            e.delivered++
            sound(BoltCue.GIFT)
            if (e.delivered == level.capacity) finish()
        } else if (table != null && e.inventory.add(table.part)) {
            e.heldSince = frame
            e.flash = 15
            sound(if (e.inventory.size == level.parts) BoltCue.COMPLETE else BoltCue.PICK)
        } else {
            e.wrong = 16
            sound(BoltCue.THUD)
        }
    }

    private fun finish() {
        phase = BoltPhase.RESULT
        elves.forEach { it.release() }
        sound(if (last) BoltCue.WIN else BoltCue.LEVEL)
    }

    // Keep an interrupted match in the activity's saved state, including moving obstacles.
    // Held keys are deliberately cleared. Resume always requires a fresh button press.
    fun save(): ByteArray {
        pause()
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeUTF(phase.name)
            out.writeUTF(resumePhase.name)
            out.writeUTF(rejoin?.name.orEmpty())
            out.writeBoolean(two)
            out.writeBoolean(muted)
            for (v in intArrayOf(index, option, frame, readyTicks, devices[0], devices[1]))
                out.writeInt(v)
            for (list in scores) {
                out.writeInt(list.size)
                list.forEach(out::writeUTF)
            }
            val hasBoard = phase == BoltPhase.PAUSE || phase == BoltPhase.RESULT || rejoin == BoltPhase.PAUSE ||
                rejoin == BoltPhase.RESULT
            out.writeBoolean(hasBoard)
            if (!hasBoard) return@use
            for (e in elves) {
                out.writeFloat(e.x)
                out.writeFloat(e.y)
                out.writeFloat(e.vx)
                out.writeFloat(e.vy)
                out.writeUTF(e.face.name)
                out.writeInt(e.falling)
                out.writeInt(e.delivered)
                out.writeInt(e.inventory.size)
                e.inventory.forEach(out::writeInt)
            }
            boxes.forEach { out.writeBoolean(isClosed(it)) }
            sliders.forEach { out.writeFloat(it.distance); out.writeBoolean(it.reversing) }
        }
        return bytes.toByteArray()
    }

    fun restore(bytes: ByteArray) {
        DataInputStream(bytes.inputStream()).use { input ->
            val saved = BoltPhase.valueOf(input.readUTF())
            resumePhase = BoltPhase.valueOf(input.readUTF())
            rejoin = input.readUTF().takeIf { it.isNotEmpty() }?.let(BoltPhase::valueOf)
            two = input.readBoolean()
            muted = input.readBoolean()
            index = input.readInt()
            option = input.readInt()
            val tick = input.readInt()
            val countdown = input.readInt()
            devices[0] = input.readInt()
            devices[1] = input.readInt()
            for (list in scores) {
                list.clear()
                repeat(input.readInt()) { list.add(input.readUTF()) }
            }
            if (input.readBoolean()) {
                setup(false)
                frame = tick
                readyTicks = countdown
                for (e in elves) {
                    e.x = input.readFloat()
                    e.y = input.readFloat()
                    e.vx = input.readFloat()
                    e.vy = input.readFloat()
                    e.face = BoltKey.valueOf(input.readUTF())
                    e.falling = input.readInt()
                    e.delivered = input.readInt()
                    repeat(input.readInt()) { e.inventory.add(input.readInt()) }
                }
                boxes.forEach { if (input.readBoolean()) closed.add(it) }
                sliders.forEach { it.restore(input.readFloat(),input.readBoolean()) }
            }
            phase = saved
        }
    }

    fun advance(seconds: Double) {
        if (!active) return
        accumulator += seconds * 60
        while (active && accumulator >= 1.0) {
            accumulator--
            if (phase == BoltPhase.READY) {
                readyTicks--
                when (readyTicks) {
                    270,210,150 -> sound(BoltCue.COUNT)
                    78 -> sound(BoltCue.GO)
                    0 -> begin()
                }
            } else step()
        }
    }

    private fun step() {
        frame++
        for (s in sliders) {
            val x = s.x
            val y = s.y
            s.step()
            if (!s.track.penguin) for (e in elves) {
                if (e.falling == 0 && e.x+.5f >= x && e.x+.5f < x+s.track.area.w &&
                    e.y+.5f >= y && e.y+.5f < y+s.track.area.h) {
                    move(e,s.x-x,s.y-y)
                }
            }
        }
        for (e in elves) {
            if (e.flash > 0) e.flash--
            if (e.wrong > 0) e.wrong--
            if (e.blocked > 0) e.blocked--
            if (e.bump > 0) e.bump--
            if (e.falling > 0) {
                if (--e.falling == 0) {
                    e.respawn()
                    sound(BoltCue.SPAWN)
                }
                continue
            }
            e.ice = level.ice.any { it.contains(e.x+.5f,e.y+.5f) }
            e.accelerate()
            move(e,e.vx * (1000f/60),e.vy * (1000f/60))
            if (level.pits.any { it.contains(e.x+.5f,e.y+.5f) } && sliders.none { it.carries(e) }) {
                e.falling = 30
                sound(BoltCue.FALL)
                continue
            }
            for (s in sliders) if (s.track.penguin && e.bump == 0 && hypot(e.x-s.x,e.y-s.y) < 1f) {
                val sign = if (s.reversing) -1f else 1f
                if (e.walking) e.push(-e.vx,-e.vy,.01f)
                else if (s.track.vertical) e.push(0f,sign,.01f) else e.push(sign,0f,.01f)
                sound(BoltCue.PENGUIN)
            }
        }
        if (two) collide(elves[0],elves[1])
        if (seconds == 0) finish()
    }

    private fun collide(a: BoltElf, b: BoltElf) {
        if (a.falling+b.falling+a.bump+b.bump > 0 || hypot(a.x-b.x,a.y-b.y) >= 1f) return
        val diff = abs(a.vx)+abs(a.vy)-abs(b.vx)-abs(b.vy)
        val dx = if (a.x == b.x && a.y == b.y) -1f else a.x-b.x
        a.push(dx,a.y-b.y,if (diff > .005f) .005f else .01f)
        b.push(-dx,b.y-a.y,if (diff < -.005f) .005f else .01f)
        sound(BoltCue.BUMP)
    }

    // Resolve each axis separately so that the elf can slide along tables or thin fence edges.
    private fun move(e: BoltElf, dx: Float, dy: Float) {
        var x = (e.x+dx).coerceIn(0f,27f)
        var y = (e.y+dy).coerceIn(0f,15f)
        for (r in solids) {
            if (e.y + .85f <= r.y || e.y + .15f >= r.y + r.h) continue
            if (dx > 0 && e.x <= r.x-.85f && x > r.x-.85f) x = r.x-.85f
            if (dx < 0 && e.x >= r.x+r.w-.15f && x < r.x+r.w-.15f) x = r.x+r.w-.15f
        }
        for (r in solids) {
            if (x + .85f <= r.x || x + .15f >= r.x + r.w) continue
            if (dy > 0 && e.y <= r.y-.85f && y > r.y-.85f) y = r.y-.85f
            if (dy < 0 && e.y >= r.y+r.h-.15f && y < r.y+r.h-.15f) y = r.y+r.h-.15f
        }
        if (abs(e.x+dx-x) > .0001f || abs(e.y+dy-y) > .0001f) {
            if (e.blocked == 0) sound(BoltCue.THUD)
            e.blocked = 42
            if (abs(e.x+dx-x) > .0001f) e.vx = 0f
            if (abs(e.y+dy-y) > .0001f) e.vy = 0f
        }
        e.x = x
        e.y = y
    }
}
