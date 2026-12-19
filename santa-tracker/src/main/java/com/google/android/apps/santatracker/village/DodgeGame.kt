/* Google Santa Tracker Snow Dodgeball, Copyright 2025 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.*
import kotlin.random.Random

internal enum class DodgeKey { UP, DOWN, LEFT, RIGHT, OK, BACK, MENU }
internal enum class DodgePhase { INTRO, PLAY, PAUSE, RESULT, EXIT }
internal enum class DodgeCue { THROW, HIT }
internal enum class DodgeFace { FRONT, BACK, SIDE }

internal class DodgeElf(val id: Int) {
    val opponent = id < 3
    var x = 500f + id % 3 * 100f
    var y = 450f + (if (opponent) -1 else 1) * (if (id % 3 == 1) 150 else 100)
    var tx = x
    var ty = y
    var face = DodgeFace.FRONT
    var flip = false
    var moving = false
    var holding = false
    var walk = 0
    var wander = 0
    var seek = 0
    var delay = 0
    var dodge = 0
    var hit = 0
    var throwing = 0
    val handX get() = x + if (face != DodgeFace.SIDE) 0 else if (flip) -12 else 12
    val handY get() = y + when (face) {
        DodgeFace.FRONT -> 10
        DodgeFace.BACK -> -5
        DodgeFace.SIDE -> 5
    }
    val frame get() = (if (holding) 40 else 0) + if (moving) 10 + walk / 3 % 21 else 0

    fun distance2(px: Float, py: Float) = (x - px) * (x - px) + (y - py) * (y - py)

    fun move() {
        val dx = tx - x
        val dy = ty - y
        val distance = sqrt(dx * dx + dy * dy)
        if (distance > 1f) {
            val step = min(1f, 200f / 60 / distance)
            x += dx * step
            y += dy * step
        }
        // Opponents approach within pickup range of the line, without crossing it.
        if (opponent) { y = min(y,410f); ty = min(ty,410f) }
        else { y = max(y,450f); ty = max(ty,450f) }
        moving = abs(tx - x) > 1 || abs(ty - y) > 1
        if (moving) {
            val next = when {
                abs(ty - y) <= abs(tx - x) -> DodgeFace.SIDE
                ty > y -> DodgeFace.FRONT
                else -> DodgeFace.BACK
            }
            walk = if (next != face) 0 else walk + 1
            face = next
            flip = face == DodgeFace.SIDE && tx < x
        } else walk = 0
    }
}

internal class DodgeBall(var x: Float, var y: Float, val dropped: Boolean = false,
                         val from: Int = -1, val vx: Float = 0f, val vy: Float = 0f) {
    val flying get() = from >= 0
}

/** One human commands the lower trio. All six elves move and collect snowballs on their own. */
internal class DodgeGame(var muted: Boolean, private var seed: Int = Random.nextInt(),
                         private val play: (DodgeCue) -> Unit = {}) {
    private companion object {
        const val FPS = 60
        val SEEK = floatArrayOf(.2f,.6f,.9f)
    }

    var phase = DodgePhase.INTRO
        private set
    var focus = 0
        private set
    var level = 1
        private set
    var thrown = 0
        private set
    var hits = 0
        private set
    var taken = 0
        private set
    var selected = 1
        private set
    var blocked = 0
        private set
    val elves = Array(6, ::DodgeElf)
    val balls = mutableListOf<DodgeBall>()
    val active get() = phase == DodgePhase.PLAY
    val won get() = hits >= 5 && taken < 5
    val nextLevel get() = won && level < 3
    val accuracy get() = if (thrown == 0) 0 else (hits * 100.0 / thrown).roundToInt()
    val attacking get() = selected < 3
    val ammo get() = elves.count { !it.opponent && it.holding }
    private var target = 1
    private var teammate = 4
    private val respawn = IntArray(5)
    private var bank = 0.0

    // A repeatable stream also saves the next AI decision across activity recreation.
    private fun random(): Float {
        seed = seed * 1664525 + 1013904223
        return (seed ushr 8) / 16777216f
    }

    private fun start(number: Int) {
        level = number
        phase = DodgePhase.PLAY
        focus = 0
        thrown = 0
        hits = 0
        taken = 0
        target = 1
        teammate = 4
        selected = target
        blocked = 0
        bank = 0.0
        for (i in elves.indices) elves[i] = DodgeElf(i)
        balls.clear()
        respawn.fill(0)
        for (i in 1..5) balls.add(DodgeBall(i * 200f,450f))
    }

    fun pause() {
        if (active) {
            phase = DodgePhase.PAUSE
            focus = 0
        }
    }

    fun key(key: DodgeKey) {
        val ok = key == DodgeKey.OK
        val back = key == DodgeKey.BACK
        val step = when (key) {
            DodgeKey.LEFT, DodgeKey.UP -> -1
            DodgeKey.RIGHT, DodgeKey.DOWN -> 1
            else -> 0
        }
        when (phase) {
            DodgePhase.INTRO -> if (ok) start(1) else if (back) phase = DodgePhase.EXIT
            DodgePhase.PLAY -> when (key) {
                DodgeKey.BACK, DodgeKey.MENU -> pause()
                DodgeKey.OK -> act()
                else -> {
                    blocked = 0
                    selected = when (key) {
                        DodgeKey.UP -> target
                        DodgeKey.DOWN -> teammate
                        else -> {
                            // Navigate in current screen order. The ring follows the same elf
                            // while it moves and remembers each team's last selection.
                            val group = elves.filter { it.opponent == attacking }.sortedBy { it.x }
                            val index = group.indexOf(elves[selected])
                            group[(index + step + 3) % 3].id
                        }
                    }
                    if (attacking) target = selected else teammate = selected
                }
            }
            DodgePhase.PAUSE -> when {
                back || key == DodgeKey.MENU -> phase = DodgePhase.PLAY
                ok -> when (focus) {
                    0 -> phase = DodgePhase.PLAY
                    1 -> start(1)
                    2 -> muted = !muted
                    3 -> phase = DodgePhase.EXIT
                }
                else -> focus = (focus + step + 4) % 4
            }
            DodgePhase.RESULT -> when {
                back || ok && focus == 1 -> phase = DodgePhase.EXIT
                ok -> start(if (nextLevel) level + 1 else 1)
                else -> focus = (focus + step + 2) % 2
            }
            DodgePhase.EXIT -> Unit
        }
    }

    private fun act() {
        val elf = elves[selected]
        blocked = 0
        if (attacking) {
            val ready = elves.filter { !it.opponent && it.holding }
            if (ready.isEmpty()) { blocked = 15; return }
            toss(ready[(random() * ready.size).toInt()],elf.x,elf.y)
        } else {
            if (elf.dodge > 0) { blocked = 10; return }
            val sign = when {
                abs(elf.tx - elf.x) > 5 -> sign(elf.tx - elf.x)
                elf.x < 100f -> 1f
                elf.x > 1100f || random() < .5f -> -1f
                else -> 1f
            }
            elf.x = (elf.x + 70f * sign).coerceIn(30f,1170f)
            elf.tx = elf.x
            elf.dodge = 30
        }
    }

    private fun toss(elf: DodgeElf, x: Float, y: Float) {
        val dx = x - elf.handX
        val dy = y - elf.handY
        val speed = 500f / max(.001f,sqrt(dx * dx + dy * dy))
        balls.add(DodgeBall(elf.handX,elf.handY,false,elf.id,dx * speed,dy * speed))
        elf.holding = false
        elf.throwing = 18
        if (!elf.opponent) thrown++
        if (!muted) play(DodgeCue.THROW)
    }

    private fun think(elf: DodgeElf) = with(elf) {
        if (wander > 0) wander--
        if (seek > 0) seek--
        if (delay > 0) delay--
        if (hit > 0) hit--
        if (throwing > 0) throwing--
        if (dodge > 0) dodge--
        if (dodge > 18) return@with
        if (holding && opponent && delay == 0) {
            var nearest = elves[3]
            for (i in 4..5) if (distance2(elves[i].x,elves[i].y) < distance2(nearest.x,nearest.y)) {
                nearest = elves[i]
            }
            // Web elf.js and game.js use OpponentAI's ±40 spread and 1.5 s delay
            // in every level. Level overrides affect seeking, not throws.
            toss(this,nearest.x + random() * 80 - 40,nearest.y + random() * 80 - 40)
            return@with
        }
        if (!holding && seek == 0) {
            var nearest: DodgeBall? = null
            var best = Float.MAX_VALUE
            for (ball in balls) if (!ball.flying) {
                val dist = distance2(ball.x,ball.y)
                if (dist < best) { nearest = ball; best = dist }
            }
            val base = if (opponent) (4 - level) * FPS else 3 * FPS
            if (nearest != null && random() < if (opponent) SEEK[level - 1] else .7f) {
                tx = nearest.x.coerceIn(30f,1170f)
                ty = nearest.y.coerceIn(30f,870f)
                val extra = if (!opponent) 120 else if (level == 1) 60 else 0
                seek = base + (random() * extra).toInt()
                wander = 2 * FPS
                return@with
            }
            seek = if (opponent) base else 90
        }
        if (holding && (if (opponent) ty >= 450 else ty <= 450)) wander = 0
        if (wander == 0 || distance2(tx,ty) < 25f) {
            wander = 2 * FPS + (random() * FPS).toInt()
            tx = 30f + random() * 1140
            ty = (if (opponent) 30f else 480f) + random() * 390
        }
    }

    private fun strike(elf: DodgeElf) {
        if (elf.opponent) hits++ else taken++
        elf.hit = 24
        if (elf.holding) {
            val x = elf.handX + if (elf.face != DodgeFace.SIDE) 0 else if (elf.flip) -100 else 100
            val y = elf.handY + when (elf.face) {
                DodgeFace.FRONT -> 100
                DodgeFace.BACK -> -100
                DodgeFace.SIDE -> 0
            }
            // Keep a dropped ball reachable even if the elf faces the outer wall.
            balls.add(DodgeBall(x.coerceIn(10f,1190f),y.coerceIn(10f,890f),true))
            elf.holding = false
        }
        if (!muted) play(DodgeCue.HIT)
    }

    private fun step() {
        if (blocked > 0) blocked--
        for (i in 3..5) think(elves[i])
        for (i in 0..2) think(elves[i])
        for (elf in elves) elf.move()
        for (i in balls.lastIndex downTo 0) {
            val ball = balls[i]
            if (!ball.flying) continue
            ball.x += ball.vx / FPS
            ball.y += ball.vy / FPS
            val victim = elves.firstOrNull {
                it.opponent != elves[ball.from].opponent && it.distance2(ball.x,ball.y) < 900f
            }
            if (victim != null) strike(victim)
            if (victim != null || ball.x !in -50f..1250f || ball.y !in -50f..950f) balls.removeAt(i)
        }
        for (i in respawn.indices) {
            val x = (i + 1) * 200f
            if (balls.any { !it.flying && abs(it.x - x) < 5 && abs(it.y - 450) < 5 }) respawn[i] = 0
            else if (respawn[i] == 0) respawn[i] = 4 * FPS
            else if (--respawn[i] == 0) balls.add(DodgeBall(x,450f))
        }
        for (elf in elves) if (!elf.holding) {
            val index = balls.indexOfFirst {
                val radius = if (it.dropped) 70 else if (elf.opponent) 60 else 30
                !it.flying && elf.distance2(it.x,it.y) < radius * radius
            }
            if (index >= 0) {
                balls.removeAt(index)
                elf.holding = true
                elf.delay = 90
            }
        }
        if (taken >= 5 || hits >= 5) { phase = DodgePhase.RESULT; focus = 0 }
    }

    fun advance(seconds: Double) {
        if (!active) return
        bank += seconds * FPS
        while (active && bank >= 1.0) { bank--; step() }
    }

    fun save(): ByteArray {
        val data = ByteArrayOutputStream()
        DataOutputStream(data).use { out ->
            out.writeBoolean(muted)
            out.writeDouble(bank)
            for (v in intArrayOf(phase.ordinal,seed,focus,level,thrown,hits,taken,selected,target,teammate,blocked)) {
                out.writeInt(v)
            }
            for (v in respawn) out.writeInt(v)
            for (e in elves) {
                for (v in floatArrayOf(e.x,e.y,e.tx,e.ty)) out.writeFloat(v)
                for (v in intArrayOf(e.face.ordinal,e.walk,e.wander,e.seek,e.delay,e.dodge,e.hit,e.throwing)) out.writeInt(v)
                out.writeBoolean(e.flip); out.writeBoolean(e.moving); out.writeBoolean(e.holding)
            }
            out.writeInt(balls.size)
            for (b in balls) {
                out.writeFloat(b.x); out.writeFloat(b.y); out.writeBoolean(b.dropped)
                out.writeInt(b.from); out.writeFloat(b.vx); out.writeFloat(b.vy)
            }
        }
        return data.toByteArray()
    }

    fun restore(data: ByteArray) {
        DataInputStream(data.inputStream()).use { input ->
            muted = input.readBoolean()
            bank = input.readDouble()
            phase = DodgePhase.entries[input.readInt()]
            seed = input.readInt(); focus = input.readInt(); level = input.readInt()
            thrown = input.readInt(); hits = input.readInt(); taken = input.readInt()
            selected = input.readInt(); target = input.readInt(); teammate = input.readInt(); blocked = input.readInt()
            for (i in respawn.indices) respawn[i] = input.readInt()
            for (e in elves) {
                e.x = input.readFloat(); e.y = input.readFloat(); e.tx = input.readFloat(); e.ty = input.readFloat()
                e.face = DodgeFace.entries[input.readInt()]
                e.walk = input.readInt(); e.wander = input.readInt(); e.seek = input.readInt()
                e.delay = input.readInt(); e.dodge = input.readInt(); e.hit = input.readInt(); e.throwing = input.readInt()
                e.flip = input.readBoolean(); e.moving = input.readBoolean(); e.holding = input.readBoolean()
            }
            balls.clear()
            repeat(input.readInt()) {
                balls.add(DodgeBall(input.readFloat(),input.readFloat(),input.readBoolean(),
                    input.readInt(),input.readFloat(),input.readFloat()))
            }
        }
        pause()
    }
}
