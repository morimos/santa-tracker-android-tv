/* Google Santa Tracker Snowball Storm, Copyright 2020 Google LLC.
 * Native Android TV adaptation under Apache-2.0.
 * See assets/legal for original sources, licenses and modifications. */
package com.google.android.apps.santatracker.village


import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.*
import kotlin.random.Random

internal enum class SnowMode { SELECT, INTRO, PLAY, PAUSE, WON, LOST }
internal enum class SnowKey { LEFT, RIGHT, UP, DOWN, OK, BACK, MENU }
internal enum class SnowCue { TOSS, HIT, FROZEN, PICK }

internal class SnowGame(private val rules: List<SnowRules>, var muted: Boolean, initialMode: Int = 0,
                        private val seed: () -> Int = { Random.nextInt() }) {
    var mode = SnowMode.SELECT
        private set
    var index = initialMode.takeIf { it in rules.indices } ?: 0
        private set
    var choice = 0
        private set
    var exit = false
        private set
    var ticks = 0
        private set
    var match: SnowMatch? = null
        private set
    var sound: ((SnowCue) -> Unit)? = null
    private var resume = SnowMode.PLAY
    private var held = 0

    fun save() = GameCheckpoint.save("snow1") { out ->
        out.writeBoolean(muted)
        out.writeInt(index)
        out.writeUTF(mode.name)
        out.writeUTF(resume.name)
        out.writeInt(choice)
        out.writeInt(ticks)
        match?.save(out)
    }

    companion object {
        fun restore(data: ByteArray?, rules: List<SnowRules>) =
            GameCheckpoint.read(data, "snow1") { input ->
                val muted = input.readBoolean()
                val variant = input.readInt().also { require(it in rules.indices) }
                SnowGame(rules, muted, variant).apply {
                    mode = SnowMode.valueOf(input.readUTF())
                    resume = SnowMode.valueOf(input.readUTF())
                    choice = input.readInt()
                    ticks = input.readInt()
                    if (mode != SnowMode.SELECT) {
                        match = SnowMatch(rules[index], input.readInt()) { sound?.invoke(it) }
                            .also { it.restore(input) }
                        pause()
                    }
                }
            }
    }

    fun pause() {
        held = 0
        match?.stop()
        if (mode == SnowMode.PLAY || mode == SnowMode.INTRO) {
            resume = mode
            choice = 0
            mode = SnowMode.PAUSE
        }
    }

    private fun start(intro: Boolean) {
        ticks = 0
        held = 0
        match = SnowMatch(rules[index], seed()) { sound?.invoke(it) }
        mode = if (intro) SnowMode.INTRO else SnowMode.PLAY
    }

    fun key(k: SnowKey, down: Boolean, repeat: Int = 0) {
        val arrow = k.ordinal < 4
        if (arrow && mode == SnowMode.PLAY) {
            val mask = 1 shl k.ordinal
            if (down && (held and mask) != 0) return
            held = if (down) held or mask else held and mask.inv()
            val dx = (held shr 1 and 1) - (held and 1)
            val dy = (held shr 3 and 1) - (held shr 2 and 1)
            if (dx == 0 && dy == 0) match!!.stop() else match!!.steer(dx,dy)
            return
        }
        if (!down || repeat != 0) return
        val back = k == SnowKey.BACK || k == SnowKey.MENU
        val delta = if (k == SnowKey.LEFT || k == SnowKey.UP) -1 else 1
        when (mode) {
            SnowMode.SELECT -> when (k) {
                SnowKey.LEFT, SnowKey.RIGHT -> index = 1 - index
                SnowKey.OK -> start(true)
                SnowKey.BACK -> exit = true
                else -> Unit
            }
            SnowMode.INTRO -> if (back) pause() else if (k == SnowKey.OK) mode = SnowMode.PLAY
            SnowMode.PLAY -> if (back) pause() else if (k == SnowKey.OK) match!!.toss()
            SnowMode.PAUSE -> when {
                arrow -> choice = (choice+4+delta)%4
                back || choice == 0 -> mode = resume
                choice == 1 -> start(false)
                choice == 2 -> muted = !muted
                else -> exit = true
            }
            SnowMode.WON, SnowMode.LOST -> when {
                arrow -> choice = (choice+3+delta)%3
                back || choice == 2 -> exit = true
                choice == 0 -> start(false)
                else -> { mode = SnowMode.SELECT; match = null; ticks = 0 }
            }
        }
    }

    fun step() {
        if (mode == SnowMode.PAUSE) return
        ticks++
        if (mode == SnowMode.INTRO && ticks >= 300) mode = SnowMode.PLAY
        if (mode != SnowMode.PLAY) return
        match!!.advance()?.let {
            mode = it
            held = 0
            choice = 0
        }
    }
}

internal class SnowElf(val id: Int, var tile: Int, val landing: Int, island: SnowIsland,
                       val hair: Int = island.random.int(4), val skin: Int = island.random.int(4),
                       val suit: Int = island.random.int(6), val fall: Int = island.random.int(3)) {
    var x = island.x[tile]
    var y = island.y[tile]
    var dx = 0f
    var dy = 1f
    var shield = 0
    var ammo = 0
    var reserve = false
    var thrown = -100
    var lastAim = landing - 42
    var target: SnowElf? = null
    var seeking: SnowGift? = null
    var out = -1
    var sunk = false
    val alive get() = out == -1
    val steps = ArrayDeque<Int>()
    var goal = -1

    fun collect(guard: Boolean, tick: Int) {
        when {
            guard -> shield = tick + 180
            ammo == 0 -> ammo = 3
            else -> reserve = true
        }
    }

    fun useBall(): Boolean {
        if (ammo == 0) return false
        if (--ammo == 0 && reserve) { reserve = false; ammo = 3 }
        return true
    }
}

internal data class SnowGift(val tile: Int, val shield: Boolean, val landing: Int)
internal class SnowBurst(val x: Float, val y: Float, val z: Float, val tick: Int, val size: Float)

internal class SnowShot(val owner: SnowElf, val dx: Float, val dy: Float, val range: Float,
                        val born: Int, val big: Boolean,
                        val x0: Float = owner.x, val y0: Float = owner.y) {
    val size = if (big) 40f else 12f
    private val length = range / 256f
    private val arc = (atan2(abs(dx),abs(dy))*2f/PI.toFloat()).let { 20f * it*it * length }
    var x = x0
    var y = y0
    var z = 16f

    fun move(tick: Int): Boolean {
        val t = ((tick-born) / (42f*length)).coerceAtMost(1f)
        x = x0 + dx*range*t
        y = y0 + dy*range*t
        z = 16f + arc*sin(t*PI.toFloat())
        return t == 1f
    }
}

/** LocalLevel at a fixed 60 Hz. No wall clock, Android framework or network dependency. */
internal class SnowMatch(val rules: SnowRules, private val seed: Int, val cue: (SnowCue) -> Unit) {
    val island = SnowIsland(rules, seed)
    private val random = island.random
    private val sight = SnowSight(island)
    val elves = ArrayList<SnowElf>(rules.maximum)
    val me get() = elves[0]
    val gifts = ArrayList<SnowGift>()
    val shots = ArrayList<SnowShot>()
    val bursts = ArrayList<SnowBurst>()
    var tick = 0
        private set
    var iced = 0
        private set
    val remaining get() = rules.maximum - iced
    var score = 0
        private set
    private var inputX = 0f
    private var inputY = 1f
    private var moving = false
    private var line = 0f
    private var shields = rules.quick
    var cameraX: Float
    var cameraY: Float

    init {
        join()
        repeat(rules.maximum / 4) { drop(false) }
        repeat(rules.bots) { join() }
        cameraX = me.x
        cameraY = me.y
    }

    // Erosion has its own deterministic stream. Rebuild the island from seed + time,
    // keeping only the dynamic actors, their references and the independent AI stream.
    // No replay of input or bot decisions on the TV's UI thread.
    fun save(out: DataOutputStream) = with(out) {
        writeInt(seed)
        writeInt(tick)
        writeInt(random.state())
        writeInt(iced)
        writeInt(score)
        writeBoolean(shields)
        writeFloat(cameraX)
        writeFloat(cameraY)
        fun gift(g: SnowGift) {
            writeInt(g.tile)
            writeBoolean(g.shield)
            writeInt(g.landing)
        }
        writeInt(gifts.size)
        gifts.forEach(::gift)
        writeInt(elves.size)
        for (elf in elves) {
            writeInt(elf.tile)
            writeInt(elf.landing)
            writeByte(elf.hair)
            writeByte(elf.skin)
            writeByte(elf.suit)
            writeByte(elf.fall)
            writeFloat(elf.x)
            writeFloat(elf.y)
            writeFloat(elf.dx)
            writeFloat(elf.dy)
            writeInt(elf.shield)
            writeInt(elf.ammo)
            writeBoolean(elf.reserve)
            writeInt(elf.thrown)
            writeInt(elf.lastAim)
            writeInt(elf.out)
            writeBoolean(elf.sunk)
            writeInt(elf.goal)
            writeInt(elf.steps.size)
            elf.steps.forEach(::writeShort)
            writeInt(elf.target?.id ?: -1)
            // A just-collected gift can still be a bot's target for one frame.
            writeBoolean(elf.seeking != null)
            elf.seeking?.let(::gift)
        }
        writeInt(shots.size)
        for (ball in shots) {
            writeInt(ball.owner.id)
            writeFloat(ball.dx)
            writeFloat(ball.dy)
            writeFloat(ball.range)
            writeInt(ball.born)
            writeBoolean(ball.big)
            writeFloat(ball.x0)
            writeFloat(ball.y0)
        }
        writeInt(bursts.size)
        for (burst in bursts) {
            writeFloat(burst.x)
            writeFloat(burst.y)
            writeFloat(burst.z)
            writeInt(burst.tick)
            writeFloat(burst.size)
        }
    }

    fun restore(input: DataInputStream) = with(input) {
        tick = readInt().also { require(it in 0..1_000_000) }
        for (t in 17..tick step 17) island.erode(t)
        random.restore(readInt())
        iced = readInt()
        score = readInt()
        shields = readBoolean()
        cameraX = readFloat()
        cameraY = readFloat()
        fun tile() = readInt().also { require(it in island.state.indices) }
        fun gift() = SnowGift(tile(), readBoolean(), readInt())
        gifts.clear()
        repeat(readInt().also { require(it in 0..island.area) }) { gifts.add(gift()) }
        elves.clear()
        val targets = IntArray(readInt().also { require(it in 1..rules.maximum) })
        for (id in targets.indices) {
            val elf = SnowElf(id, tile(), readInt(), island, readUnsignedByte(), readUnsignedByte(),
                readUnsignedByte(), readUnsignedByte())
            elf.x = readFloat()
            elf.y = readFloat()
            elf.dx = readFloat()
            elf.dy = readFloat()
            elf.shield = readInt()
            elf.ammo = readInt()
            elf.reserve = readBoolean()
            elf.thrown = readInt()
            elf.lastAim = readInt()
            elf.out = readInt()
            elf.sunk = readBoolean()
            elf.goal = readInt().also { require(it in -1 until island.area) }
            repeat(readInt().also { require(it in 0..island.area) }) {
                elf.steps.addLast(readUnsignedShort().also { require(it in island.state.indices) })
            }
            targets[id] = readInt()
            if (readBoolean()) elf.seeking = gift()
            elves.add(elf)
        }
        for (elf in elves) elf.target = elves.getOrNull(targets[elf.id])
        repeat(readInt()) {
            val ball = SnowShot(elves[readInt()], readFloat(), readFloat(), readFloat(), readInt(),
                readBoolean(), readFloat(), readFloat())
            ball.move(tick)
            shots.add(ball)
        }
        repeat(readInt()) {
            bursts.add(SnowBurst(readFloat(), readFloat(), readFloat(), readInt(), readFloat()))
        }
    }

    private fun free() = island.spawn { tile ->
        gifts.any { it.tile == tile } || elves.any { it.alive && it.tile == tile }
    }

    private fun join() {
        val tile = free()
        if (tile >= 0) elves.add(SnowElf(elves.size, tile, tick + 300, island))
    }

    private fun drop(shield: Boolean) {
        val tile = free()
        if (tile >= 0) gifts.add(SnowGift(tile, shield, tick + 300))
    }

    fun stop() { moving = false }

    fun steer(dx: Int, dy: Int) {
        if (!me.alive) return
        val length = hypot(dx.toFloat(), dy.toFloat())
        if (length == 0f) return stop()
        inputX = dx / length
        inputY = dy / length
        me.dx = inputX
        me.dy = inputY
        line = me.x*inputY - me.y*inputX
        moving = true
        // Commit a tap immediately, even when key-up precedes the next display frame.
        if (tick >= me.landing && me.goal < 0) me.goal = nextStep()
    }

    private fun nextStep(): Int {
        val step = island.walk(me.tile, inputX, inputY, line)
        if (step < 0) return -1
        val second = island.walk(step,inputX,inputY,line)
        val end = if (second >= 0) second else step
        val dx = island.x[end]-me.x
        val dy = island.y[end]-me.y
        val length = hypot(dx,dy)
        if (length > .001f) { me.dx = dx/length; me.dy = dy/length }
        return step
    }

    fun toss() {
        if (me.alive && tick >= me.landing) fire(me, me.dx, me.dy, 256f)
    }

    private fun fire(elf: SnowElf, dx: Float, dy: Float, range: Float) {
        elf.thrown = tick
        shots.add(SnowShot(elf, dx, dy, range, tick, elf.useBall()))
        if (elf === me) cue(SnowCue.TOSS)
    }

    private fun nearby(elf: SnowElf) = abs(elf.x-me.x) < 400f && abs(elf.y-me.y) < 300f

    private fun bot(elf: SnowElf) {
        val seeking = elf.seeking
        if (seeking != null && (!island.open(seeking.tile) || seeking !in gifts)) {
            elf.steps.clear()
            elf.seeking = null
        }
        if (elf.goal < 0 && elf.steps.isEmpty()) {
            var dest = -1
            if (rules.quick && elf.shield <= tick && random.next() > .95) {
                var minDistance = 8f*64f
                for (gift in gifts) {
                    if (!gift.shield || gift.landing > tick) continue
                    val d = hypot(island.x[gift.tile]-elf.x, island.y[gift.tile]-elf.y)
                    if (d <= minDistance) { dest = gift.tile; minDistance = d; elf.seeking = gift }
                }
            }
            if (dest < 0 && random.next() > .985) dest = island.wander(elf.tile)
            if (dest >= 0) island.path(elf.tile, dest, elf.steps)
        }
        if (tick - elf.lastAim <= 40) return
        val view = sight.view(elf)
        fun valid(other: SnowElf) = other !== elf && other.alive && tick >= other.landing && sight.sees(view,other) &&
            hypot(elf.x-other.x,elf.y-other.y) < 320f
        val target = elf.target?.takeIf(::valid) ?: run {
            val start = random.int(elves.size)
            var found: SnowElf? = null
            for (i in elves.indices) {
                val other = elves[(start+i)%elves.size]
                if (valid(other) && random.next() > .25) { found = other; break }
            }
            found
        }
        elf.target = target
        if (target == null) return
        elf.lastAim = tick
        if (random.next() <= .5) return
        val d = hypot(target.x-elf.x,target.y-elf.y)
        if (d < .001f) return
        elf.dx = (target.x-elf.x)/d
        elf.dy = (target.y-elf.y)/d
        fire(elf, elf.dx, elf.dy, min(256f,d))
    }

    private fun move(elf: SnowElf) {
        if (elf.goal < 0) {
            if (elf === me && moving) elf.goal = nextStep()
            else if (elf.steps.isNotEmpty()) elf.goal = elf.steps.removeFirst()
        }
        val goal = elf.goal
        if (goal < 0) return
        if (!island.open(goal) && elf.tile != goal) {
            elf.steps.clear()
            elf.goal = elf.tile
            return
        }
        val dx = island.x[goal] - elf.x
        val dy = island.y[goal] - elf.y
        val d = hypot(dx,dy)
        val speed = if (elf === me) 2.25f else 2.25f*.75f
        if (d <= speed) {
            elf.tile = goal
            elf.x = island.x[goal]
            elf.y = island.y[goal]
            elf.goal = -1
        } else {
            if (elf !== me && tick - elf.thrown > 20) { elf.dx = dx/d; elf.dy = dy/d }
            elf.x += dx/d*speed
            elf.y += dy/d*speed
            elf.tile = island.at(elf.x,elf.y).takeIf { it >= 0 } ?: elf.tile
        }
    }

    private fun knock(elf: SnowElf, sunk: Boolean) {
        elf.out = tick
        elf.sunk = sunk
        elf.steps.clear()
        elf.goal = -1
        iced++
        if (nearby(elf)) cue(SnowCue.FROZEN)
    }

    private fun collide(shot: SnowShot): Boolean {
        val radius = shot.size*.5f
        if (island.blocked(shot.x,shot.y,radius)) return true
        for (elf in elves) {
            if (!elf.alive || tick < elf.landing || elf === shot.owner) continue
            val dx = max(0f,abs(shot.x-elf.x)-7.5f)
            val dy = max(0f,abs(shot.y-elf.y)-22.5f)
            if (dx*dx+dy*dy > radius*radius) continue
            if (elf.shield <= tick) knock(elf, false)
            return true
        }
        return false
    }

    fun advance(): SnowMode? {
        tick++
        if (tick % 17 == 0) island.erode(tick)
        if (tick % 129 == 0 && elves.size < rules.maximum) join()
        if (!shields && (tick >= 3600 || remaining < 70 || island.remaining <= island.initial*.7)) shields = true
        if (tick % (rules.interval+1) == 0) {
            repeat(if (rules.quick) 1+random.int(3) else 1) {
                drop(shields && random.next() < if (rules.quick) .5 else 1.0/3)
            }
        }
        sight.refresh(elves,tick)
        for (elf in elves) {
            if (!elf.alive || tick < elf.landing) continue
            if (island.state[elf.tile] == SnowIsland.SINK) { knock(elf,true); continue }
            if (elf !== me) bot(elf)
            move(elf)
        }
        for (i in gifts.lastIndex downTo 0) {
            val g = gifts[i]
            if (island.state[g.tile] == SnowIsland.SINK) { gifts.removeAt(i); continue }
            if (tick < g.landing) continue
            for (elf in elves) {
                if (!elf.alive || tick < elf.landing || elf.tile != g.tile) continue
                elf.collect(g.shield, tick)
                if (nearby(elf)) cue(SnowCue.PICK)
                gifts.removeAt(i)
                break
            }
        }
        for (i in shots.lastIndex downTo 0) {
            val s = shots[i]
            val end = s.move(tick)
            if (collide(s) || end) {
                bursts.add(SnowBurst(s.x,s.y,s.z,tick,s.size))
                if (abs(s.x-me.x) < 400f && abs(s.y-me.y) < 300f) cue(SnowCue.HIT)
                shots.removeAt(i)
            }
        }
        for (i in bursts.lastIndex downTo 0) if (tick-bursts[i].tick > 22) bursts.removeAt(i)
        cameraX += me.x - cameraX - (me.x-cameraX).coerceIn(-44f,44f)
        cameraY += me.y - cameraY - (me.y-cameraY).coerceIn(-30f,30f)
        if (me.alive) score = iced
        return when {
            me.alive && remaining == 1 -> SnowMode.WON
            !me.alive && tick-me.out >= (if (me.sunk) 150 else 132) -> SnowMode.LOST
            else -> null
        }
    }
}
