/* Google Santa Tracker Snowball Storm, Copyright 2020 Google LLC.
 * Native Android TV adaptation under Apache-2.0.
 * See assets/legal for original sources, licenses and modifications. */
package com.google.android.apps.santatracker.village


import kotlin.math.*

internal data class SnowRules(val maximum: Int, val bots: Int, val density: Double,
                              val width: Int, val height: Int, val interval: Int) {
    val quick get() = maximum == 25
    companion object {
        fun read(lines: List<String>) = lines.map {
            val a = it.split(' ')
            SnowRules(a[0].toInt(), a[1].toInt(), a[2].toDouble(), a[3].toInt(), a[4].toInt(), a[5].toInt())
        }
    }
}

/** Same wrapping 32-bit operations and separate erosion stream as SeedRandom. */
internal class SnowRandom(private var s: Int) {
    fun state() = s
    fun restore(state: Int) { s = state }

    fun next(): Double {
        s = (s + 0x7ed55d16) + (s shl 12)
        s = (s xor 0xc761c23c.toInt()) xor (s ushr 19)
        s = (s + 0x165667b1) + (s shl 5)
        s = (s + 0xd3a2646c.toInt()) xor (s shl 9)
        s = (s + 0xfd7046c5.toInt()) + (s shl 3)
        s = (s xor 0xb55a4f09.toInt()) xor (s ushr 16)
        return (s and 0xfffffff) / 268435456.0
    }
    fun int(n: Int) = (next() * n).toInt()
}

/** Flat-topped odd-q hexes. World Y increases towards the viewer. */
internal class SnowIsland(val rules: SnowRules, seed: Int) {
    private val w = rules.width
    private val h = rules.height
    val area = w * h
    val random = SnowRandom(seed)
    private val erosion = SnowRandom(seed)
    val x = FloatArray(area) { (it / h) * 48f }
    val y = FloatArray(area) { (it % h + (it / h % 2) * .5f) * 55.425625f }
    val state = IntArray(area)
    val tree = IntArray(area) { -1 }
    val changed = IntArray(area)
    private val rings = mutableListOf<MutableList<Int>>()
    private val mainland = BooleanArray(area)
    private val near = Array(area) {
        val q = it / h
        val r = it % h
        val b = r + q % 2
        intArrayOf(index(q+1,b), index(q+1,b-1), index(q,r-1), index(q-1,b-1), index(q-1,b), index(q,r+1))
    }
    private val queue = IntArray(area)
    private val parent = IntArray(area)
    val initial: Int
    var remaining = 0
        private set

    init {
        val radius = hypot(w / 2.0, h / 2.0) * .65
        for (i in state.indices) {
            val distance = hypot(i / h - w / 2.0, i % h - h / 2.0)
            val water = distance > radius && random.next() < .5 + (distance - radius) / radius
            if (random.next() < rules.density) tree[i] = random.int(4)
            if (water) continue
            while (rings.size <= distance.toInt()) rings.add(mutableListOf())
            rings[distance.toInt()].add(i)
            state[i] = ICE
            remaining++
        }
        initial = remaining
        raiseCliffs()
        val center = state.indices.filter(::open).minBy { hypot(it / h - w / 2.0, it % h - h / 2.0) }
        search(center, -1)
        for (i in parent.indices) mainland[i] = parent[i] != -1
    }

    private fun raiseCliffs() {
        val stack = ArrayDeque<Int>()
        repeat(area / 64) {
            var attempts = 10
            var start: Int
            do {
                start = random.int(area)
                if (--attempts == 0) return
            } while (state[start] != ICE)
            var size = 0
            stack.addLast(start)
            while (stack.isNotEmpty() && size < 5) {
                val i = stack.removeLast()
                if (random.next() > .5 && open(i)) {
                    state[i] = CLIFF
                    size++
                    for (n in near[i]) stack.addLast(n)
                }
            }
            while (stack.size > 1) stack.removeFirst()
        }
    }

    fun erode(tick: Int) {
        repeat(erosion.int((rings.size + 4) / 5 * 3)) {
            val ring = rings.lastOrNull() ?: return
            if (ring.isNotEmpty()) {
                val at = erosion.int(ring.size)
                val tile = ring[at]
                changed[tile] = tick
                if (state[tile] == SHAKE) {
                    ring.removeAt(at)
                    state[tile] = SINK
                } else {
                    if (state[tile] == ICE) remaining--
                    state[tile] = SHAKE
                }
            }
            if (ring.isEmpty()) rings.removeAt(rings.lastIndex)
        }
    }

    fun spawn(occupied: (Int) -> Boolean): Int {
        val start = rings.size / 4
        val count = max(2, rings.size - 10) - start
        repeat(64) {
            val ring = rings.getOrNull(start + random.int(count))
            if (!ring.isNullOrEmpty()) {
                val i = ring[random.int(ring.size)]
                if (open(i) && mainland[i] && !occupied(i)) return i
            }
        }
        return state.indices.firstOrNull { open(it) && mainland[it] && !occupied(it) } ?: -1
    }

    fun open(i: Int) = i >= 0 && state[i] == ICE && tree[i] < 0

    private fun index(q: Int, r: Int) = if (q in 0 until w && r in 0 until h) q*h+r else -1

    fun at(px: Float, py: Float): Int {
        val q = floor(px / 48f).toInt()
        var best = -1
        var distance = 32f * 32f + 1
        for (c in q..q+1) {
            val i = index(c, (py / 55.425625f - (c and 1)*.5f).roundToInt())
            if (i < 0) continue
            val dx = x[i] - px
            val dy = y[i] - py
            val d = dx*dx + dy*dy
            if (d < distance) { best = i; distance = d }
        }
        return best
    }

    fun blocked(px: Float, py: Float, radius: Float): Boolean {
        // Big snowballs can brush a tree or a cliff in the neighbouring hex.
        val q = (px / 48f).roundToInt()
        for (c in q-1..q+1) {
            val r = (py / 55.425625f - (c and 1)*.5f).roundToInt()
            for (row in r-1..r+1) {
                val i = index(c,row)
                if (i < 0 || state[i] == 0 || state[i] == SINK) continue
                val dx = px-x[i]
                val dy = py-y[i]
                if (tree[i] >= 0 && hypot(dx,dy-17f) <= radius+14) return true
                if (state[i] == CLIFF && hypot(dx,dy) <= radius+27.712812f) return true
            }
        }
        return false
    }

    // Minimise sideways drift as horizontal input alternates between staggered rows.
    fun walk(i: Int, dx: Float, dy: Float, line: Float): Int {
        var best = -1
        var score = Float.NEGATIVE_INFINITY
        for (n in near[i]) {
            if (!open(n)) continue
            val advance = (dx*(x[n]-x[i]) + dy*(y[n]-y[i])) / 55.425625f
            if (advance <= .1f) continue
            val value = advance - .35f*min(3f, abs(x[n]*dy-y[n]*dx-line)/55.425625f)
            if (value > score) { best = n; score = value }
        }
        return best
    }

    private fun search(from: Int, to: Int): Boolean {
        parent.fill(-1)
        parent[from] = from
        queue[0] = from
        var head = 0
        var end = 1
        while (head < end) {
            val i = queue[head++]
            for (n in near[i]) {
                if (!open(n) || parent[n] >= 0) continue
                parent[n] = i
                if (n == to) return true
                queue[end++] = n
            }
        }
        return false
    }

    fun path(from: Int, to: Int, steps: ArrayDeque<Int>) {
        steps.clear()
        if (from != to && open(to) && search(from, to)) {
            var n = to
            while (n != from) {
                steps.addFirst(n)
                n = parent[n]
            }
        }
    }

    fun wander(from: Int): Int {
        var n = from
        repeat(1 + random.int(5)) {
            val i = near[n][random.int(6)]
            if (open(i)) n = i
        }
        return n
    }

    companion object {
        const val ICE = 1
        const val SHAKE = 3
        const val SINK = 4
        const val CLIFF = 5
    }
}


/** Match the Web quadtree's lookup for bots. A 200 × 200 search box that
 * crosses a split sees objects held at that split and its ancestors only.
 * Counts down the possible paths avoid allocating a new tree every frame. */
internal class SnowSight(private val map: SnowIsland) {
    private val width = map.rules.width*48f+16f
    private val height = (map.rules.height+.5f)*55.425625f
    private val fixed = IntArray(5461) // 1 + 4 + ... + 4^6
    private val counts = IntArray(fixed.size)
    private val bucket = IntArray(map.rules.maximum)

    init {
        for (i in map.state.indices) {
            if (map.state[i] == 0) continue
            if (map.tree[i] >= 0) path(map.x[i], map.y[i]+17f, 14f, 14f, fixed, 1)
            else if (map.state[i] == SnowIsland.CLIFF) path(map.x[i], map.y[i], 27.71f, 27.71f, fixed, 1)
        }
    }

    private fun path(x: Float, y: Float, rx: Float, ry: Float, add: IntArray? = null, delta: Int = 0): Int {
        var node = 0
        var w = width/2
        var h = height/2
        var cx = w-32
        var cy = h-32
        for (depth in 0..6) {
            if (add != null) add[node] += delta
            else if (counts[node] <= 10) break
            if (depth == 6 || abs(x-cx) < rx || abs(y-cy) < ry) break
            w *= .5f
            h *= .5f
            node = node*4+1 + (if (x > cx) 2 else 0) + (if (y > cy) 1 else 0)
            cx += if (x > cx) w else -w
            cy += if (y > cy) h else -h
        }
        return node
    }

    fun refresh(elves: List<SnowElf>, tick: Int) {
        fixed.copyInto(counts)
        for (e in elves) if (e.alive && e.landing <= tick) path(e.x,e.y,7.5f,22.5f,counts,1)
        for (e in elves) if (e.alive && e.landing <= tick) bucket[e.id] = path(e.x,e.y,7.5f,22.5f)
    }

    fun view(e: SnowElf) = path(e.x,e.y,100f,100f)

    fun sees(view: Int, target: SnowElf): Boolean {
        var node = view
        val id = bucket[target.id]
        while (node > id) node = (node-1)/4
        return node == id
    }
}
