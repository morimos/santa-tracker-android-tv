/* Google Santa Tracker Elf Express, Copyright 2020 Google LLC.
 * Native Android TV adaptation under Apache-2.0.
 * See assets/legal for original sources, licenses and modifications. */
package com.google.android.apps.santatracker.village

import java.io.*
import java.util.Random
import kotlin.math.*

internal enum class ExpressKey { LEFT, RIGHT, UP, DOWN, OK, BACK, MENU }
// Keep ELF and SHIFT first so saved rounds with the old startFocused boolean still load.
internal enum class ExpressFocus { ELF, SHIFT, WORKSHOP }
internal enum class ExpressMode { SELECT, WELCOME, PRACTICE, RECYCLE, SNOW, PLAY, REST, TAKEOFF, WON, LOST, PAUSE }
internal enum class ExpressCue { PICK, MISS, LEVEL, CHEER }
internal enum class ExpressStage { BELT, EDGE, FADE, BAG, STATION, WRAP, PIPE, DONE }

internal class ExpressToy(val cat: Int, val icon: Int, var floor: Int, var x: Float) {
    var stage = ExpressStage.BELT
    var y = 620f-floor*112f-if (cat == -1) 119.5f else 105f
    var time = 0f
    var speed = 1f
    var grace = 0f
    val snow get() = cat == -1
    val active get() = stage == ExpressStage.BELT || stage == ExpressStage.EDGE
    val correct get() = cat == floor
    val wrapped get() = correct && (stage == ExpressStage.PIPE || stage == ExpressStage.WRAP && time >= .2f)

    fun change(next: ExpressStage) {
        stage = next
        time = 0f
    }

    fun route(to: Int, offset: Int) {
        floor = to
        change(ExpressStage.STATION)
        x = 512f-20*offset
        y = 590f-112*floor
    }

    /** Follow the two branches of the original 620 px/s wrapping line. */
    fun transit(dt: Float) {
        val step = 620f*dt
        when (stage) {
            ExpressStage.STATION -> {
                x = min(664f,x+step)
                if (x == 664f) change(ExpressStage.WRAP)
            }
            ExpressStage.WRAP -> if (time >= (if (correct) .4f else .24f)) change(ExpressStage.PIPE)
            ExpressStage.PIPE -> {
                if (correct && x < 730f) x = min(730f,x+step)
                else {
                    val tx = if (correct) 760f else 664f
                    val ty = if (correct) 584f else 658f
                    val bend = if (correct) 544f else 634f
                    if (y < bend) y = min(bend,y+step)
                    else {
                        val distance = hypot(tx-x,ty-y)
                        if (distance <= step) change(ExpressStage.DONE)
                        else {
                            x += (tx-x)*step/distance
                            y += (ty-y)*step/distance
                        }
                    }
                }
            }
            else -> Unit
        }
    }
}

/** The model runs independently of Android, key repeat rate and rendered frame rate. */
internal class ExpressGame(
    private val waves: List<ExpressWave>, var muted: Boolean, private val random: Random = Random()
) {
    var sound: ((ExpressCue) -> Unit)? = null
    var mode = ExpressMode.SELECT
        private set
    private var beforePause = mode
    val phase get() = if (mode == ExpressMode.PAUSE) beforePause else mode
    val tutorial get() = phase == ExpressMode.WELCOME || phase == ExpressMode.PRACTICE || phase == ExpressMode.RECYCLE
    var exit = false
    var elf = 0
    var focus = ExpressFocus.ELF
        private set
    var menu = 0
    var index = 0
    val wave get() = waves[index]
    val target get() = if (tutorial) 2 else wave.target
    var flow = ExpressFlow(random,2)
    val toys = arrayListOf<ExpressToy>()
    val bag = arrayListOf<ExpressToy>()
    var score = 0
    var combo = 0
    var loaded = 0
    var recycled = 0
    var stars = 0
    var elapsed = 0f
    var time = 0f
    var flash = 0f
    var binPulse = 0f
    var snowHit = 0f
    var slow = 0f
    var x = 372f
    var height = 0f
    var facing = -1
    var destination = 372f
    var floor = 0
    val climbing get() = height != floor*112f && x == 372f
    val moving get() = height != floor*112f || x != destination
    private var action = false

    private fun setMode(next: ExpressMode) {
        mode = next
        time = 0f
        if (next == ExpressMode.SELECT) focus = ExpressFocus.ELF
        if (next == ExpressMode.WON || next == ExpressMode.LOST) focus = ExpressFocus.SHIFT
    }

    private fun resetRoom() {
        toys.clear()
        bag.clear()
        flow = ExpressFlow(random,wave.startFloors)
        loaded = 0
        recycled = 0
        binPulse = 0f
        flash = 0f
        slow = 0f
        snowHit = 0f
        action = false
        x = 372f
        destination = x
        floor = 0
        height = 0f
        facing = -1
    }

    private fun begin(training: Boolean) {
        index = 0
        score = 0
        combo = 0
        stars = 0
        resetRoom()
        setMode(if (training) ExpressMode.WELCOME else ExpressMode.PLAY)
    }

    fun pause() {
        if (mode != ExpressMode.SELECT && mode != ExpressMode.PAUSE &&
            mode != ExpressMode.WON && mode != ExpressMode.LOST) {
            beforePause = mode
            mode = ExpressMode.PAUSE
            menu = 0
        }
    }

    fun key(key: ExpressKey, repeat: Int = 0) {
        val up = key == ExpressKey.UP
        val down = key == ExpressKey.DOWN
        val left = key == ExpressKey.LEFT
        val right = key == ExpressKey.RIGHT
        val ok = key == ExpressKey.OK
        if (repeat > 0 && (!(up || down || left || right) || repeat%3 != 0)) return
        if (key == ExpressKey.BACK || key == ExpressKey.MENU) {
            when (mode) {
                ExpressMode.PAUSE -> mode = beforePause
                ExpressMode.SELECT, ExpressMode.WON, ExpressMode.LOST -> if (key == ExpressKey.BACK) exit = true
                else -> pause()
            }
            return
        }
        when (mode) {
            ExpressMode.SELECT, ExpressMode.WON, ExpressMode.LOST -> when (focus) {
                ExpressFocus.ELF -> when {
                    left && elf%3 > 0 -> elf--
                    right && elf%3 < 2 -> elf++
                    up && elf >= 3 -> elf -= 3
                    down && elf < 3 -> elf += 3
                    down || ok -> focus = ExpressFocus.SHIFT
                }
                ExpressFocus.SHIFT -> when {
                    up && mode == ExpressMode.SELECT -> focus = ExpressFocus.ELF
                    down -> focus = ExpressFocus.WORKSHOP
                    ok && mode == ExpressMode.SELECT -> begin(true)
                    ok -> {
                        begin(false)
                        setMode(ExpressMode.SELECT)
                    }
                }
                ExpressFocus.WORKSHOP -> when {
                    up -> focus = ExpressFocus.SHIFT
                    ok -> exit = true
                }
            }
            ExpressMode.WELCOME -> if (ok) {
                toys.add(ExpressToy(1,0,0,158f))
                toys.add(ExpressToy(0,0,1,158f))
                setMode(ExpressMode.PRACTICE)
            }
            ExpressMode.RECYCLE -> if (ok && time >= .35f) begin(false)
            ExpressMode.SNOW -> if (ok) setMode(ExpressMode.PLAY)
            ExpressMode.PRACTICE, ExpressMode.PLAY -> {
                if (up || down) {
                    val next = (floor + if (up) 1 else -1).coerceIn(0,flow.floors-1)
                    if (next != floor) {
                        floor = next
                        destination = 372f
                        action = false
                    }
                }
                if (left || right) {
                    // Stop at the Web delivery threshold so the remote never leaves the elf over a label.
                    destination = when {
                        left -> 203f
                        bag.isNotEmpty() && bag.none { it.cat == floor } && !tutorial -> 428f
                        else -> 398f
                    }
                    action = false
                }
                if (ok) action = true
                if (!moving) interact()
            }
            ExpressMode.PAUSE -> {
                val last = if (tutorial) 4 else 3
                if (up || down) menu = (menu + if (up) -1 else 1).coerceIn(0,last)
                if (ok) when (menu) {
                    0 -> mode = beforePause
                    1 -> begin(tutorial)
                    2 -> muted = !muted
                    last -> exit = true
                    else -> begin(false)
                }
            }
            ExpressMode.TAKEOFF -> if (ok && time >= 1f) setMode(ExpressMode.WON)
            ExpressMode.REST -> Unit
        }
    }

    private fun interact(arrived: Boolean = false) {
        if (mode == ExpressMode.RECYCLE) return
        val manual = action
        action = false
        if (x >= 398f || manual && x >= 356f && bag.isNotEmpty()) {
            if (!manual && !arrived) return
            if (bag.isEmpty()) return
            val matches = bag.filter { it.cat == floor }
            if (matches.isEmpty() && tutorial) return
            val delivery = matches.ifEmpty { listOf(bag.first()) }
            delivery.forEachIndexed { order, toy ->
                bag.remove(toy)
                toy.route(floor,order)
                if (toy.correct) {
                    combo++
                    score += 100*min(1+combo/4,5)
                    flash = .5f
                } else combo = 0
            }
            sound?.invoke(if (matches.isEmpty()) ExpressCue.MISS else ExpressCue.PICK)
            return
        }
        if (x > 352f && !manual || bag.size >= 2) return
        val candidate = toys.filter {
            it.floor == floor && (it.active || it.stage == ExpressStage.FADE && it.time < .1292f) &&
                it.x >= (if (manual) 54f else if (it.speed > 1f) 170f else 180f)
        }.maxByOrNull { it.x+it.time*10 }
        if (candidate == null) {
            if (manual && x > 274f) destination = 203f
            return
        }
        if (candidate.snow) {
            candidate.change(ExpressStage.DONE)
            slow = 2.5f
            snowHit = .4f
            sound?.invoke(ExpressCue.MISS)
        } else {
            candidate.change(ExpressStage.BAG)
            bag.add(candidate)
            sound?.invoke(ExpressCue.PICK)
        }
    }

    private fun walk(dt: Float) {
        val arrived = moving
        val step = dt * if (slow > 0) .5f else 1f
        if (climbing) {
            height += (floor*112f-height).coerceIn(-700f*step,700f*step)
        } else {
            val to = if (height == floor*112f) destination else 372f
            if (x != to) facing = if (x < to) 1 else -1
            x += (to-x).coerceIn(-1200f*step,1200f*step)
        }
        if (arrived && slow > 0) slow = max(0f,slow-dt)
        if (!moving) interact(arrived)
    }

    private fun miss() {
        recycled++
        binPulse = 1f
        combo = 0
        sound?.invoke(ExpressCue.MISS)
        if (recycled >= 10) setMode(ExpressMode.LOST)
    }

    private fun updateToys(dt: Float) {
        for (toy in toys) {
            toy.time += dt
            when (toy.stage) {
                ExpressStage.BELT -> {
                    var limit = 200f
                    for (ahead in toys) {
                        if (ahead.floor != toy.floor || ahead.x <= toy.x) continue
                        if (!ahead.active && !(ahead.stage == ExpressStage.FADE && ahead.time < .1292f)) continue
                        limit = min(limit,ahead.x-if (toy.snow || ahead.snow) 56f else 40f)
                    }
                    if (flow.blown(toy)) toy.speed = wave.gustMul
                    toy.x = min(limit,toy.x+49f*dt*toy.speed)
                    if (toy.x >= 200f) toy.change(ExpressStage.EDGE)
                }
                ExpressStage.EDGE -> {
                    val wait = if (mode == ExpressMode.RECYCLE) 1.45f else wave.teeter
                    if (mode != ExpressMode.PRACTICE && toy.time >= wait) {
                        val approaching = toy.floor == floor && destination == 203f && moving && bag.size < 2
                        if (approaching && toy.grace < 1f) toy.grace += dt
                        else toy.change(ExpressStage.FADE)
                    }
                }
                ExpressStage.FADE -> {
                    if (toy.snow) toy.y = 620f-112f*toy.floor-119.5f+90f*(toy.time/.34f).pow(2)
                    else if (toy.time >= .1292f && toy.time-dt < .1292f) miss()
                    if (toy.time >= .34f) toy.change(ExpressStage.DONE)
                }
                ExpressStage.BAG, ExpressStage.DONE -> Unit
                else -> {
                    toy.transit(dt)
                    if (toy.stage == ExpressStage.DONE) {
                        if (toy.correct) loaded++ else miss()
                    }
                }
            }
            if (mode == ExpressMode.LOST) return
        }
        toys.removeAll { it.stage == ExpressStage.DONE }
        if (loaded >= target) complete()
    }

    private fun complete() {
        if (mode == ExpressMode.PRACTICE) {
            resetRoom()
            x = 512f
            destination = 255f
            floor = 1
            toys.add(ExpressToy(0,0,1,200f).apply { change(ExpressStage.EDGE) })
            toys.add(ExpressToy(1,0,0,434f).apply { route(0,0) })
            setMode(ExpressMode.RECYCLE)
            return
        }
        if (recycled == 0) stars = stars or (1 shl index)
        score += 400*(index+1) + if (recycled == 0) 150 else 0
        toys.clear()
        bag.clear()
        val win = index == waves.lastIndex
        sound?.invoke(ExpressCue.LEVEL)
        if (win) sound?.invoke(ExpressCue.CHEER)
        setMode(if (win) ExpressMode.TAKEOFF else ExpressMode.REST)
    }

    fun advance(seconds: Float) {
        var remaining = seconds
        while (remaining > 0 && mode != ExpressMode.PAUSE) {
            val dt = min(remaining,1f/60)
            remaining -= dt
            time += dt
            elapsed += dt
            when (mode) {
                ExpressMode.PLAY, ExpressMode.PRACTICE, ExpressMode.RECYCLE -> {
                    snowHit = max(0f,snowHit-dt)
                    binPulse = max(0f,binPulse-dt)
                    flash = max(0f,flash-dt)
                    if (mode == ExpressMode.PLAY) flow.tick(wave,dt,recycled,toys)
                    if (mode != ExpressMode.RECYCLE) walk(dt)
                    else if (time > .14f && moving) walk(dt*.42f)
                    updateToys(dt)
                }
                ExpressMode.REST -> if (time >= 3f) {
                    index++
                    resetRoom()
                    setMode(if (index == 2) ExpressMode.SNOW else ExpressMode.PLAY)
                }
                ExpressMode.TAKEOFF -> if (time >= 4f) setMode(ExpressMode.WON)
                else -> Unit
            }
        }
    }

    /** Store only primitive round data. A restored active shift always starts paused. */
    fun save(): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeUTF(mode.name)
            out.writeUTF(beforePause.name)
            out.writeBoolean(muted)
            out.writeByte(focus.ordinal)
            listOf(elf,menu,index,score,combo,loaded,recycled,stars,facing,floor).forEach(out::writeInt)
            listOf(elapsed,time,flash,binPulse,slow,snowHit,x,height,destination).forEach(out::writeFloat)
            flow.save(out)
            out.writeInt(toys.size)
            for (toy in toys) {
                out.writeInt(toy.cat)
                out.writeInt(toy.icon)
                out.writeInt(toy.floor)
                out.writeUTF(toy.stage.name)
                listOf(toy.x,toy.y,toy.time,toy.speed,toy.grace).forEach(out::writeFloat)
            }
            out.writeInt(bag.size)
            bag.forEach { out.writeInt(toys.indexOf(it)) }
        }
        return bytes.toByteArray()
    }

    fun restore(bytes: ByteArray) {
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            mode = ExpressMode.valueOf(input.readUTF())
            beforePause = ExpressMode.valueOf(input.readUTF())
            muted = input.readBoolean()
            focus = ExpressFocus.entries[input.readUnsignedByte()]
            elf = input.readInt()
            menu = input.readInt()
            index = input.readInt()
            score = input.readInt()
            combo = input.readInt()
            loaded = input.readInt()
            recycled = input.readInt()
            stars = input.readInt()
            facing = input.readInt()
            floor = input.readInt()
            elapsed = input.readFloat()
            time = input.readFloat()
            flash = input.readFloat()
            binPulse = input.readFloat()
            slow = input.readFloat()
            snowHit = input.readFloat()
            x = input.readFloat()
            height = input.readFloat()
            destination = input.readFloat()
            flow = ExpressFlow(random,2)
            flow.restore(input)
            toys.clear()
            bag.clear()
            repeat(input.readInt()) {
                val cat = input.readInt()
                val icon = input.readInt()
                val belt = input.readInt()
                val stage = ExpressStage.valueOf(input.readUTF())
                val toy = ExpressToy(cat,icon,belt,input.readFloat())
                toy.stage = stage
                toy.y = input.readFloat()
                toy.time = input.readFloat()
                toy.speed = input.readFloat()
                toy.grace = input.readFloat()
                toys.add(toy)
            }
            repeat(input.readInt()) { bag.add(toys[input.readInt()]) }
        }
        pause()
    }
}
