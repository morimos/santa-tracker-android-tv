/* Google Santa Tracker Penguin Dash, Copyright 2015 Google Inc. All rights reserved.
 * Native TV adaptation under Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.InputStream
import kotlin.math.*
import kotlin.random.Random

internal enum class PenguinKey { LEFT, RIGHT, UP, DOWN, OK, BACK, MENU }
internal enum class PenguinPhase { READY, PLAY, FALL, NEXT, RESULT, PAUSE }
internal enum class PenguinCue { FAST, BUMP, FREEZE, FALL, GIFT, NEXT, RESTART, WIN }

internal data class PenguinItem(
    val group: String, val sprite: String, val startX: Float, val startY: Float,
    val rotation: Float, val flip: String, val axis: String = "", val distance: Float = 0f,
    val ticks: Int = 120
) {
    val shadow = sprite + "-shadow"
    var x = startX
        private set
    var y = startY
        private set

    // The Web scene tweens each floating platform between its endpoints using cubic ease-in-out.
    fun move(frame: Int) {
        val t = 1f - abs((frame % (2 * ticks)) - ticks) / ticks.toFloat()
        val u = min(t,1f-t)
        val delta = distance * if (t <= .5f) 4*u*u*u else 1-4*u*u*u
        if (axis == "x") x = startX + delta else y = startY + delta
    }
}

internal data class PenguinObstacle(val x: Float,val y: Float,val w: Float,val h: Float)
internal class PenguinGift(val sprite: String,val x: Float,val y: Float,val w: Float,val h: Float) {
    var collected = false
}

internal class PenguinLevel(val items: List<PenguinItem>) {
    val snow = items.filter { it.group == "snow" }
    val fast = items.filter { it.group == "ice" }
    val platforms = items.filter { it.group == "moving" }
    val ground = snow + fast + platforms
    val details = items.filter { it.group == "character" }
    val foreground = items.filter { it.group == "obstacle" || it.group == "scenery" }
    val goal = items.single { it.group == "finish" }
    val start = snow.first()
    val heading = atan2(snow[1].y-start.y,snow[1].x-start.x) * (180f/PI.toFloat())
    val blocks = items.filter { it.group == "obstacle" }.map { item ->
        // Phaser sets size and offset in unscaled texture coordinates, then applies 0.5x.
        fun block(w: Int,h: Int,dx: Int,dy: Int) =
            PenguinObstacle(item.x+dx*.5f,item.y+dy*.5f,w*.5f,h*.5f)
        when (item.sprite) {
            "coal1" -> block(82,82,110,80)
            "coal2" -> block(150,102,135,100)
            "coal3" -> block(160,160,145,105)
            "tree1" -> block(240,240,380,110)
            "tree2" -> block(400,400,480,240)
            "pole" -> block(50,50,0,0)
            else -> error(item.sprite)
        }
    }

    fun gifts(random: Random): List<PenguinGift> {
        val locations = (snow.drop(1).dropLast(1) + fast)
        val widths = intArrayOf(107,106,101,131,130,107)
        val heights = intArrayOf(95,95,119,123,89,95)
        return List((snow.size+fast.size)/2) {
            val variant = random.nextInt(6)
            val tile = locations.random(random)
            PenguinGift("present" + (variant+1), tile.x+50+random.nextFloat()*95,
                tile.y+50+random.nextFloat()*95, widths[variant]*.5f, heights[variant]*.5f)
        }
    }

    companion object {
        fun read(stream: InputStream): List<PenguinLevel> {
            val levels = mutableListOf<MutableList<PenguinItem>>()
            stream.bufferedReader().forEachLine { row ->
                if (row == "level") levels.add(mutableListOf())
                else {
                    val fields = row.split(' ')
                    require(fields.size == 6 || fields.size == 9)
                    levels.last().add(PenguinItem(fields[0],fields[1],fields[2].toFloat(),fields[3].toFloat(),
                        fields[4].toFloat(),fields[5],fields.getOrNull(6).orEmpty(),
                        fields.getOrNull(7)?.toFloat() ?: 0f,(fields.getOrNull(8)?.toInt() ?: 2000)*60/1000))
                }
            }
            require(levels.size == 10)
            return levels.map(::PenguinLevel)
        }
    }
}

/** Fixed 60 Hz simulation. The count-up timer, D-pad state and moving platforms freeze together. */
internal class PenguinGame(val levels: List<PenguinLevel>,var muted: Boolean,
                           private val random: Random = Random.Default) {
    var sound: ((PenguinCue) -> Unit)? = null
    var phase = PenguinPhase.READY
        private set
    private var previous = phase
    var page = 0
        private set
    val level get() = levels[page]
    var gifts = level.gifts(random)
        private set
    var menu = 0
        private set
    var exit = false
        private set
    var score = 0
        private set
    private var clock = 0
    val seconds get() = clock / 60
    // Keep sub-second precision and the fall penalties already applied to the course clock.
    val timeMs get() = (clock * 1000L / 60).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    var frame = 0
        private set
    var elapsed = 0
        private set
    var x = 0f
    var y = 0f
    var vx = 0f
    var vy = 0f
    var angle = 0f
        private set
    var accelerating = false
        private set
    var ice = false
        private set
    var platform: PenguinItem? = null
        private set
    private var lastFast = -120
    private var lastBump = -20
    private val held = BooleanArray(4)
    private val pressed = BooleanArray(4)
    val motion get() = ((abs(vx)+abs(vy))/1000f).coerceIn(0f,1f)
    val visiblePhase get() = if (phase == PenguinPhase.PAUSE) previous else phase

    init { spawn() }

    // Store the exact course clock including fall penalties. Moving platforms are
    // deterministic from the frame, but the gifts were scattered at random.
    fun save() = GameCheckpoint.save("penguin1") { out ->
        out.writeBoolean(muted)
        out.writeUTF(phase.name)
        out.writeUTF(previous.name)
        out.writeInt(page)
        out.writeInt(menu)
        out.writeInt(score)
        out.writeInt(clock)
        out.writeInt(frame)
        out.writeInt(elapsed)
        out.writeInt(lastFast)
        out.writeInt(lastBump)
        out.writeFloat(x)
        out.writeFloat(y)
        out.writeFloat(vx)
        out.writeFloat(vy)
        out.writeFloat(angle)
        out.writeBoolean(accelerating)
        out.writeBoolean(ice)
        out.writeInt(level.platforms.indexOfFirst { it === platform })
        out.writeInt(gifts.size)
        for (gift in gifts) {
            out.writeUTF(gift.sprite)
            out.writeFloat(gift.x)
            out.writeFloat(gift.y)
            out.writeFloat(gift.w)
            out.writeFloat(gift.h)
            out.writeBoolean(gift.collected)
        }
    }

    companion object {
        fun restore(data: ByteArray?, levels: List<PenguinLevel>) =
            GameCheckpoint.read(data, "penguin1") { input ->
                PenguinGame(levels, input.readBoolean()).apply {
                    phase = PenguinPhase.valueOf(input.readUTF())
                    previous = PenguinPhase.valueOf(input.readUTF())
                    page = input.readInt().also { require(it in levels.indices) }
                    menu = input.readInt()
                    score = input.readInt()
                    clock = input.readInt()
                    frame = input.readInt()
                    elapsed = input.readInt()
                    lastFast = input.readInt()
                    lastBump = input.readInt()
                    x = input.readFloat()
                    y = input.readFloat()
                    vx = input.readFloat()
                    vy = input.readFloat()
                    angle = input.readFloat()
                    accelerating = input.readBoolean()
                    ice = input.readBoolean()
                    level.platforms.forEach { it.move(frame) }
                    platform = level.platforms.getOrNull(input.readInt())
                    val count = input.readInt()
                    require(count == (level.snow.size + level.fast.size) / 2)
                    gifts = List(count) {
                        PenguinGift(input.readUTF(), input.readFloat(), input.readFloat(),
                            input.readFloat(), input.readFloat()).also { it.collected = input.readBoolean() }
                    }
                    pause()
                }
            }
    }

    private fun transition(next: PenguinPhase) {
        held.fill(false)
        pressed.fill(false)
        elapsed = 0
        phase = next
    }

    private fun spawn() {
        x = level.start.x + 107.5f
        y = level.start.y + 107.5f
        angle = level.heading
        vx = 0f
        vy = 0f
        ice = false
        accelerating = false
        platform = null
        level.platforms.forEach { it.move(frame) }
    }

    private fun start() {
        clock = 0
        frame = 0
        lastFast = -120
        lastBump = -20
        page = 0
        score = 0
        gifts = level.gifts(random)
        spawn()
        transition(PenguinPhase.PLAY)
    }

    private fun advance() {
        page++
        gifts = level.gifts(random)
        spawn()
        transition(PenguinPhase.PLAY)
        sound?.invoke(PenguinCue.RESTART)
    }

    fun pause() {
        if (phase == PenguinPhase.PLAY || phase == PenguinPhase.FALL || phase == PenguinPhase.NEXT) {
            previous = phase
            phase = PenguinPhase.PAUSE
            held.fill(false)
            pressed.fill(false)
            menu = 0
        }
    }

    fun key(key: PenguinKey,down: Boolean = true,repeat: Int = 0) {
        val direction = key.ordinal < 4
        if (direction && phase == PenguinPhase.PLAY) {
            held[key.ordinal] = down
            // A TV remote can deliver both events in the same display frame.
            if (down && repeat == 0) pressed[key.ordinal] = true
            return
        }
        if (!down || repeat != 0) return
        val step = if (key == PenguinKey.LEFT || key == PenguinKey.UP) -1 else 1
        when (phase) {
            PenguinPhase.READY -> when (key) {
                PenguinKey.OK -> start()
                PenguinKey.BACK -> exit = true
                else -> Unit
            }
            PenguinPhase.PAUSE -> when {
                direction -> menu = (menu+4+step)%4
                key != PenguinKey.OK || menu == 0 -> phase = previous
                menu == 1 -> start()
                menu == 2 -> muted = !muted
                else -> exit = true
            }
            PenguinPhase.RESULT -> when {
                direction -> menu = 1-menu
                key == PenguinKey.OK && menu == 0 -> start()
                key == PenguinKey.BACK || key == PenguinKey.OK -> exit = true
            }
            PenguinPhase.NEXT -> if (key == PenguinKey.OK) advance() else if (!direction) pause()
            else -> if (!direction) pause()
        }
    }

    fun step() {
        when (phase) {
            PenguinPhase.READY, PenguinPhase.RESULT, PenguinPhase.PAUSE -> return
            PenguinPhase.NEXT -> {
                if (++elapsed >= 110) advance()
                return
            }
            else -> Unit
        }
        frame++
        clock++
        elapsed++
        val riding = platform
        for (p in level.platforms) {
            val oldX = p.x
            val oldY = p.y
            p.move(frame)
            if (p === riding) {
                x += p.x - oldX
                y += p.y - oldY
            }
        }
        if (phase == PenguinPhase.FALL) {
            vx *= .93f
            vy *= .93f
            x += vx/60
            y += vy/60
            if (elapsed == 30) sound?.invoke(PenguinCue.FALL)
            if (elapsed >= 150) {
                clock += 20*60
                spawn()
                transition(PenguinPhase.PLAY)
                sound?.invoke(PenguinCue.RESTART)
            }
            return
        }
        fun down(key: PenguinKey) = held[key.ordinal] || pressed[key.ordinal]
        val dx = if (down(PenguinKey.LEFT)) -1 else if (down(PenguinKey.RIGHT)) 1 else 0
        val dy = if (down(PenguinKey.UP)) -1 else if (down(PenguinKey.DOWN)) 1 else 0
        pressed.fill(false)
        accelerating = dx != 0 || dy != 0
        if (!ice) { vx *= .98f; vy *= .98f }
        val force = if (ice) 20f else 10f
        vx = (vx+dx*force).coerceIn(-10000f,10000f)
        vy = (vy+dy*force).coerceIn(-10000f,10000f)
        if (abs(vx)+abs(vy) > .01f) {
            val goal = atan2(vy,vx) * (180f/PI.toFloat())
            angle = (angle+((goal-angle+540f)%360f-180f)/8f+360f)%360f
        }
        // Substeps prevent crossing small posts or skipping a strip of water on fast ice.
        val steps = max(1,ceil(max(abs(vx),abs(vy))/(60f*16f)).toInt())
        repeat(steps) {
            move(true,vx/(60*steps))
            move(false,vy/(60*steps))
            contacts()
            if (phase != PenguinPhase.PLAY) return
        }
    }

    // 66 x 66 Arcade body. Local origin is its center, independently of sprite rotation.
    private fun overlaps(left: Float,top: Float,w: Float,h: Float) =
        x+33 > left && x-33 < left+w && y+33 > top && y-33 < top+h

    private fun move(horizontal: Boolean,delta: Float) {
        if (delta == 0f) return
        if (horizontal) x += delta else y += delta
        val outside = if (horizontal) x < 33 || x > 3967 else y < 33 || y > 2967
        var hit = outside
        if (outside) {
            x = x.coerceIn(33f,3967f)
            y = y.coerceIn(33f,2967f)
        }
        for (block in level.blocks) {
            if (!overlaps(block.x,block.y,block.w,block.h)) continue
            if (horizontal) x = if (delta > 0) block.x-33 else block.x+block.w+33
            else y = if (delta > 0) block.y-33 else block.y+block.h+33
            hit = true
        }
        if (hit) {
            if (horizontal) vx *= -.3f else vy *= -.3f
            if (frame-lastBump > 12) {
                sound?.invoke(PenguinCue.BUMP)
                lastBump = frame
            }
        }
    }

    private fun contacts() {
        var supported = false
        for (gift in gifts) {
            if (gift.collected || !overlaps(gift.x,gift.y,gift.w,gift.h)) continue
            gift.collected = true
            supported = true
            score += 10
            sound?.invoke(PenguinCue.GIFT)
        }
        val goal = level.goal
        if (overlaps(goal.x-100,goal.y-100,200f,200f)) {
            if (page == levels.lastIndex) {
                menu = 0
                transition(PenguinPhase.RESULT)
                sound?.invoke(PenguinCue.WIN)
            } else {
                score += 50
                transition(PenguinPhase.NEXT)
                sound?.invoke(PenguinCue.NEXT)
            }
            return
        }
        val wasIce = ice
        ice = false
        platform = null
        for (tile in level.ground) {
            if (!overlaps(tile.x,tile.y,215f,215f)) continue
            supported = true
            if (tile.group == "ice") ice = true
            if (tile.group == "moving" && platform == null) platform = tile
        }
        if (ice && !wasIce) { vx *= 2; vy *= 2 }
        if (ice && frame-lastFast >= 120) {
            lastFast = frame
            sound?.invoke(PenguinCue.FAST)
        }
        if (!supported) {
            transition(PenguinPhase.FALL)
            sound?.invoke(PenguinCue.FREEZE)
        }
    }
}
