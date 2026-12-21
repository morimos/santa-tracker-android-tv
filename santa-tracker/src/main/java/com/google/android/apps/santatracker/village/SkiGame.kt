/* Google Santa Tracker Elf Ski, Copyright 2017 Google Inc. All rights reserved.
 * Native TV adaptation under Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.*
import kotlin.random.Random

internal enum class SkiPhase { READY, RUN, CRASH, PAUSE, RESULT }
internal enum class SkiKey { LEFT, RIGHT, DOWN, UP, OK, BACK, MENU }
internal enum class SkiCue { PICKUP, CRASH }

/**
 * Original 2D Perlin algorithm, ported from static/third_party/lib/noise/noise.js (2012-03-09).
 * Public domain by Stefan Gustavson, optimized by Peter Eastman, JS by Joseph Gentle.
 * The pinned permutation table is read from the bundled data, never from a network resource.
 */
internal class SkiNoise(permutation: ByteArray) {
    private val table = IntArray(512) { permutation[it and 255].toInt() and 255 }
    private fun fade(t: Double) = t*t*t*(t*(t*6-15)+10)
    private fun mix(a: Double,b: Double,t: Double) = a*(1-t) + b*t
    private fun dot(i: Int,x: Double,y: Double): Double = when (table[i]%12) {
        0 -> x+y
        1 -> y-x
        2 -> x-y
        3 -> -x-y
        4,6 -> x
        5,7 -> -x
        8,10 -> y
        else -> -y
    }
    operator fun invoke(x: Double,y: Double): Double {
        val bx = floor(x)
        val by = floor(y)
        val ix = bx.toInt() and 255
        val iy = by.toInt() and 255
        val a = x-bx
        val b = y-by
        val lower = ix+table[iy]
        val upper = ix+table[iy+1]
        val u = fade(a)
        return mix(
            mix(dot(lower,a,b),dot(lower+1,a-1,b),u),
            mix(dot(upper,a,b-1),dot(upper+1,a-1,b-1),u),fade(b))
    }
}

internal data class SkiTree(val x: Double,val y: Double,val col: Int,val row: Int,val tile: Int)
internal data class SkiGift(val x: Double,val y: Double,val style: Int,val spin: Float,
                            val width: Float,val height: Float,val depth: Float,val phase: Float,
                            val pickup: Int = -1)

/** A bounded window of the endless slope. Trees and presents use the same noise as the Web game. */
internal class SkiSlope private constructor(
    private val field: SkiNoise, private val ox: Double, private val oy: Double, private val seed: Int
) {
    constructor(field: SkiNoise, random: Random) : this(field, random.nextDouble()*1000-500,
        random.nextDouble()*1000-500, random.nextInt())
    private var col = Int.MIN_VALUE
    private var row = Int.MIN_VALUE
    var trees: List<SkiTree> = emptyList()
        private set
    var gifts: List<SkiGift> = emptyList()
        private set

    // Rebuild only the current slope window, including pickups that must not score again.
    fun save(out: DataOutputStream) {
        out.writeDouble(ox)
        out.writeDouble(oy)
        out.writeInt(seed)
        out.writeInt(col)
        out.writeInt(row)
        out.writeInt(gifts.size)
        gifts.forEach { out.writeInt(it.pickup) }
    }

    companion object {
        fun restore(field: SkiNoise, input: DataInputStream) =
            SkiSlope(field, input.readDouble(), input.readDouble(), input.readInt()).apply {
                follow(input.readInt()*96.0, input.readInt()*96.0)
                require(input.readInt() == gifts.size)
                gifts = gifts.map { it.copy(pickup = input.readInt()) }
            }
    }

    private fun noise(x: Double,y: Double) = field(ox+x,oy+y)

    private fun tree(x: Int,index: Int): SkiTree? {
        val y = index - 10
        if (y < 0) return null
        var strength = noise(x/3.27,y/8.742)
        if (y < 5) strength -= (5-y)*.1
        if (strength <= -y*.001 && strength > -.5) return null
        val px = 96*(x+.5+2*noise(x/4.1222,y/8.2421))
        val py = 96*(index+.5+2*noise(x/1.21,y/2.31))
        val tile = ((.5+noise(x/1.00124,index/.1241))*6).toInt().coerceIn(0,5)
        return SkiTree(px,py,x,index,tile)
    }

    private fun present(x: Int,y: Int): SkiGift? {
        if (y < 20 || noise(x/12.24,y/13.531) !in 0.0..0.12) return null
        val px = 96*(x+.5+2*noise(x/3.1051,y/3.951))
        val py = 96*(y+.5+2*noise(x/6.71,y/152.1535))
        // Recreate a cell without changing its appearance or pickup status when the window scrolls.
        val existing = gifts.firstOrNull { it.x == px && it.y == py }
        if (existing != null) return existing
        val r = Random(seed xor (x*14731 + y*81929))
        return SkiGift(px,py,r.nextInt(7),if (r.nextBoolean()) 45f else -45f,
            12+r.nextFloat()*7,12+r.nextFloat()*7,10+r.nextFloat()*5,r.nextFloat()*360f)
    }

    fun follow(x: Double,y: Double) {
        val cx = floor(x/96).toInt()
        val cy = floor(y/96).toInt()
        if (cx == col && cy == row) return
        col = cx
        row = cy
        val visible = ArrayList<SkiTree>()
        val prizes = ArrayList<SkiGift>()
        for (j in row-6..row+13) for (i in col-9..col+9) {
            tree(i,j)?.let { visible.add(it) }
            present(i,j)?.let { prizes.add(it) }
        }
        trees = visible
        gifts = prizes
    }

    fun hit(x: Double,y: Double,speedRatio: Double): Boolean {
        if (speedRatio <= .5) return false
        val cx = floor(x/96+.5).toInt()
        val cy = floor(y/96+.5).toInt()
        return trees.any {
            abs(it.col-cx) <= 1 && abs(it.row-cy) <= 1 && hypot(it.x-x,it.y-y) < 12.0
        }
    }

    fun take(x: Double,y: Double,tick: Int): Int {
        var count = 0
        var changes: MutableList<SkiGift>? = null
        gifts.forEachIndexed { index,gift ->
            if (gift.pickup < 0 && hypot(gift.x-x,gift.y-y) < 24.0) {
                val list = changes ?: gifts.toMutableList().also { changes = it }
                list[index] = gift.copy(pickup = tick)
                count++
            }
        }
        changes?.let { gifts = it }
        return count
    }
}

/** Fixed 60 Hz simulation. Releasing the D-pad keeps the skier on the current heading. */
internal class SkiGame(
    private val noise: SkiNoise, var muted: Boolean, private val random: Random = Random.Default
) {
    fun save() = GameCheckpoint.save("ski1") { out ->
        out.writeBoolean(muted)
        out.writeUTF(phase.name)
        out.writeUTF(previous.name)
        out.writeInt(menu)
        out.writeInt(tick)
        out.writeInt(score)
        out.writeInt(collected)
        out.writeDouble(x)
        out.writeDouble(y)
        out.writeDouble(angle)
        out.writeDouble(speed)
        out.writeInt(crashTicks)
        out.writeDouble(crashX)
        out.writeDouble(crashY)
        out.writeFloat(roll)
        out.writeFloat(twist)
        out.writeFloat(spin)
        out.writeDouble(lastX)
        out.writeDouble(lastY)
        trailX.forEach(out::writeFloat)
        trailY.forEach(out::writeFloat)
        slope.save(out)
    }

    companion object {
        fun restore(data: ByteArray?, noise: SkiNoise) = GameCheckpoint.read(data, "ski1") { input ->
            SkiGame(noise, input.readBoolean()).apply {
                phase = SkiPhase.valueOf(input.readUTF())
                previous = SkiPhase.valueOf(input.readUTF())
                menu = input.readInt()
                tick = input.readInt()
                score = input.readInt()
                collected = input.readInt()
                x = input.readDouble()
                y = input.readDouble()
                angle = input.readDouble()
                speed = input.readDouble()
                crashTicks = input.readInt()
                crashX = input.readDouble()
                crashY = input.readDouble()
                roll = input.readFloat()
                twist = input.readFloat()
                spin = input.readFloat()
                lastX = input.readDouble()
                lastY = input.readDouble()
                trailX.indices.forEach { trailX[it] = input.readFloat() }
                trailY.indices.forEach { trailY[it] = input.readFloat() }
                slope = SkiSlope.restore(noise, input)
                pause()
            }
        }

        const val MAX_SPEED = .66
        const val TRAIL = 80
        fun points(y: Double,presents: Int) = max(0,floor((y-850.0)/100).toInt()+presents*25)
    }
    var sound: ((SkiCue) -> Unit)? = null
    var slope = SkiSlope(noise,random)
        private set
    var phase = SkiPhase.READY
        private set
    private var previous = phase
    var menu = 0
        private set
    var exit = false
        private set
    var tick = 0
        private set
    var score = 0
        private set
    var collected = 0
        private set
    var x = 0.0
        private set
    var y = 800.0
        private set
    var angle = PI/2
        private set
    var speed = 0.0
        private set
    var crashTicks = 0
        private set
    var crashX = 0.0
        private set
    var crashY = 0.0
        private set
    var roll = 0f
        private set
    var twist = 0f
        private set
    var spin = 0f
        private set
    val trailX = FloatArray(TRAIL)
    val trailY = FloatArray(TRAIL) { 800f }
    private var lastX = 0.0
    private var lastY = 800.0
    private val held = BooleanArray(3)
    private val tapped = BooleanArray(3)

    init { slope.follow(x,y) }

    private fun start() {
        if (phase != SkiPhase.READY) slope = SkiSlope(noise,random)
        phase = SkiPhase.RUN
        tick = 0
        score = 0
        collected = 0
        crashTicks = 0
        menu = 0
        x = 0.0
        y = 800.0
        speed = 0.0
        // OK or one short Down press starts a straight run, even on remotes without key repeats.
        angle = 0.0
        roll = 0f
        twist = 0f
        spin = 0f
        trailX.fill(0f)
        trailY.fill(800f)
        lastX = x
        lastY = y
        release()
        slope.follow(x,y)
    }

    private fun release() {
        held.fill(false)
        tapped.fill(false)
    }

    fun pause() {
        if (phase != SkiPhase.RUN && phase != SkiPhase.CRASH) return
        previous = phase
        phase = SkiPhase.PAUSE
        menu = 0
        release()
    }

    fun key(key: SkiKey,down: Boolean = true,repeat: Int = 0) {
        val steering = key == SkiKey.LEFT || key == SkiKey.RIGHT || key == SkiKey.DOWN
        if (steering && phase == SkiPhase.RUN) {
            held[key.ordinal] = down
            if (down && repeat == 0) tapped[key.ordinal] = true
            return
        }
        if (!down || repeat != 0) return
        val direction = steering || key == SkiKey.UP
        val step = if (key == SkiKey.UP || key == SkiKey.LEFT) -1 else 1
        when (phase) {
            SkiPhase.READY -> when (key) {
                SkiKey.OK, SkiKey.DOWN -> start()
                SkiKey.BACK -> exit = true
                else -> Unit
            }
            SkiPhase.RUN, SkiPhase.CRASH -> if (!direction) pause()
            SkiPhase.PAUSE -> when {
                direction -> menu = (menu+4+step)%4
                key != SkiKey.OK || menu == 0 -> phase = previous
                menu == 1 -> start()
                menu == 2 -> muted = !muted
                else -> exit = true
            }
            SkiPhase.RESULT -> when {
                direction -> menu = 1-menu
                key == SkiKey.OK && menu == 0 -> start()
                key == SkiKey.BACK || key == SkiKey.OK -> exit = true
            }
        }
    }

    private fun steer() {
        fun pressed(key: SkiKey) = if (held[key.ordinal] || tapped[key.ordinal]) 1 else 0
        val left = pressed(SkiKey.LEFT)
        val right = pressed(SkiKey.RIGHT)
        val total = left + right + pressed(SkiKey.DOWN)
        tapped.fill(false)
        if (total == 0) return
        val target = (right-left)*PI/2/total
        angle += (4.0/60)*(MAX_SPEED*2-speed)*(target-angle)
    }

    private fun move(delta: Double) {
        val accel = cos(angle)-.5
        speed = (speed + (if (accel < 0) tan(accel) else accel)*delta).coerceIn(0.0,MAX_SPEED)
        x += 400*speed*sin(angle)*delta
        y += 600*speed*cos(angle)*delta
        if (hypot(x-lastX,y-lastY) >= 5) {
            trailX.copyInto(trailX,0,1)
            trailY.copyInto(trailY,0,1)
            lastX = x
            lastY = y
        }
        trailX[TRAIL-1] = x.toFloat()
        trailY[TRAIL-1] = y.toFloat()
    }

    fun step() {
        when (phase) {
            SkiPhase.RUN -> {
                tick++
                steer()
                move(1.0/60)
                slope.follow(x,y)
                if (speed > 0) {
                    val picked = slope.take(x,y,tick)
                    if (picked > 0) {
                        collected += picked
                        sound?.invoke(SkiCue.PICKUP)
                    }
                }
                if (slope.hit(x,y,speed/MAX_SPEED)) {
                    phase = SkiPhase.CRASH
                    crashX = x
                    crashY = y
                    release()
                    sound?.invoke(SkiCue.CRASH)
                } else score = points(y,collected)
            }
            SkiPhase.CRASH -> {
                crashTicks++
                if (crashTicks <= 120) {
                    move((1-crashTicks/120.0)/60)
                    roll -= random.nextFloat()*180f/(60*PI.toFloat())
                    twist += (random.nextFloat()-.5f)*180f/(60*PI.toFloat())
                    spin += (random.nextFloat()-.5f)*180f/(60*PI.toFloat())
                }
                if (crashTicks == 180) {
                    phase = SkiPhase.RESULT
                    menu = 0
                }
            }
            else -> Unit
        }
    }
}
