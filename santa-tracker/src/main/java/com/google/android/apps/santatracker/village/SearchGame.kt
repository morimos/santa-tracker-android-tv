/* Copyright 2015 Google Inc. All rights reserved. Copyright 2020 Google LLC.
 * Apache-2.0. Native TV adaptation of Santa Search. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.InputStream
import kotlin.math.*
import kotlin.random.Random

internal data class SearchFrame(
    val id: String, val offset: Int, val length: Int, val x: Int, val y: Int, val w: Int, val h: Int
) {
    val cx get() = x + w / 2f
    val cy get() = y + h / 2f

    companion object {
        fun read(input: InputStream) = input.bufferedReader().useLines { lines ->
            lines.map { line ->
                val t = line.split('\t')
                SearchFrame(t[0],t[1].toInt(),t[2].toInt(),t[3].toInt(),t[4].toInt(),t[5].toInt(),t[6].toInt())
            }.toList()
        }
    }
}

internal class SearchMap(val id: String, frames: List<SearchFrame>) {
    val base = frames.single { it.id == "base" }
    val tiles = frames.filter { it.id.startsWith("tile-") }
    // Some original maps omit numbered groups. Only actual visible spots enter the draw.
    val options = people.map { person ->
        val prefix = person.replace("-","").uppercase()+"-"
        frames.filter { it.id.startsWith(prefix) }.also { require(it.isNotEmpty()) }
    }
    companion object {
        val maps = listOf("museum","secretlab","mountains","beach")
        val people = listOf("santa","penguin","gingerbread-man","reindeer","pegman","mrs-claus")
        fun read(source: (String) -> InputStream) = maps.map { SearchMap(it,SearchFrame.read(source("$it.tsv"))) }
    }
}

internal enum class SearchMode { CHOOSE, FIND, TOOLS, RESULT }
internal enum class SearchAction { RESUME, ZOOM, HINT, RESTART, MAPS, SOUND, EXIT }
internal enum class SearchInput(val dx: Int = 0, val dy: Int = 0) {
    UP(dy=-1), DOWN(dy=1), LEFT(dx=-1), RIGHT(dx=1), OK, BACK, MENU, LONG_OK
}
internal enum class SearchEffect { MOVE, OPEN, CLOSE, FOUND, MISS, HINT, ZOOM, SOUND, EXIT }

internal class SearchGame(val maps: List<SearchMap>, var muted: Boolean,
                          private val random: Random = Random.Default, initialMap: Int = 0) {
    companion object {
        const val WIDTH = 5120
        const val HEIGHT = 2880
        const val SCALE = 1440f / WIDTH
    }
    var mode = SearchMode.CHOOSE
        private set
    var choice = initialMap.takeIf { it in maps.indices } ?: 0
        private set
    var action = SearchAction.ZOOM
        private set
    var result = 0
        private set
    var focused = 0
        private set
    var lastFound = -1
        private set
    private var mask = 0
    private val indices = IntArray(6)
    val map get() = maps[choice]
    val score get() = mask.countOneBits()
    var elapsedMs = 0
        private set
    private var runningSince = -1L

    // Sample at input and visibility changes. A stationary cursor often needs no redraws.
    fun syncClock(nowMs: Long, visible: Boolean) {
        if (runningSince >= 0L && nowMs > runningSince && elapsedMs >= 0) {
            elapsedMs = (elapsedMs + (nowMs - runningSince)).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        }
        runningSince = if (visible && mode == SearchMode.FIND) nowMs else -1L
    }

    fun found(i: Int) = mask and (1 shl i) != 0
    fun spot(i: Int) = map.options[i][indices[i]]

    var zoom = 1
        private set
    var cx = WIDTH/2f
        private set
    var cy = HEIGHT/2f
        private set
    var x = cx
        private set
    var y = cy
        private set

    private fun start(): SearchEffect {
        elapsedMs = 0
        runningSince = -1L
        for (i in indices.indices) indices[i] = random.nextInt(map.options[i].size)
        focused = 0
        mask = 0
        lastFound = -1
        x = WIDTH/2f
        y = HEIGHT/2f
        setZoom(1)
        mode = SearchMode.FIND
        return SearchEffect.OPEN
    }
    private fun choose(): SearchEffect {
        mode = SearchMode.CHOOSE
        return SearchEffect.CLOSE
    }
    private fun center(px: Float, py: Float) {
        val w = WIDTH/(2f*zoom)
        val h = HEIGHT/(2f*zoom)
        cx = px.coerceIn(w,WIDTH-w)
        cy = py.coerceIn(h,HEIGHT-h)
    }
    private fun setZoom(value: Int): SearchEffect {
        zoom = value.coerceIn(1,4)
        center(x,y)
        return SearchEffect.ZOOM
    }

    /** Keep taps precise at all zoom levels. Near an edge the camera follows the cursor. */
    fun move(dx: Float, dy: Float) {
        if (mode != SearchMode.FIND) return
        x = (x + dx/(SCALE*zoom)).coerceIn(0f,WIDTH.toFloat())
        y = (y + dy/(SCALE*zoom)).coerceIn(0f,HEIGHT.toFloat())
        val limitX = .415f*WIDTH/zoom
        val limitY = .415f*HEIGHT/zoom
        center(cx.coerceIn(x-limitX,x+limitX),cy.coerceIn(y-limitY,y+limitY))
    }
    private fun hint(): SearchEffect {
        zoom = 2
        val target = spot(focused)
        fun offset() = (7.5f-random.nextInt(15)) / 100
        center(target.cx + WIDTH*offset(), target.cy + HEIGHT*offset())
        x = cx
        y = cy
        mode = SearchMode.FIND
        return SearchEffect.HINT
    }
    private fun checkTarget(): SearchEffect {
        // A small fixed screen-space allowance keeps the smallest partial figures reachable.
        val tolerance = 7f / (SCALE*zoom)
        val index = indices.indices.filter { !found(it) }.filter { i ->
            val t = spot(i)
            abs(x-t.cx) <= t.w/2f+tolerance && abs(y-t.cy) <= t.h/2f+tolerance
        }.minByOrNull { i -> hypot(x-spot(i).cx,y-spot(i).cy) } ?: return SearchEffect.MISS
        lastFound = index
        mask = mask or (1 shl index)
        if (score == indices.size) {
            mode = SearchMode.RESULT
            result = 0
        } else if (found(focused)) focused = indices.indices.first { !found(it) }
        return SearchEffect.FOUND
    }

    fun key(key: SearchInput): SearchEffect {
        val dx = key.dx
        val dy = key.dy
        val ok = key == SearchInput.OK
        val back = key == SearchInput.BACK
        val menu = key == SearchInput.MENU
        when (mode) {
            SearchMode.CHOOSE -> when {
                ok -> return start()
                back -> return SearchEffect.EXIT
                else -> choice = (choice+dx+dy).mod(maps.size)
            }
            SearchMode.FIND -> when {
                ok -> return checkTarget()
                key == SearchInput.LONG_OK -> return setZoom(zoom%4+1)
                back || menu -> { action = SearchAction.ZOOM; mode = SearchMode.TOOLS }
                else -> move(dx*11f,dy*11f)
            }
            SearchMode.TOOLS -> when {
                back || menu -> mode = SearchMode.FIND
                dy != 0 -> action = SearchAction.values()[(action.ordinal+dy).mod(SearchAction.values().size)]
                dx != 0 -> when (action) {
                    SearchAction.ZOOM -> return setZoom(zoom+dx)
                    SearchAction.HINT -> do { focused = (focused+dx).mod(indices.size) } while (found(focused))
                    else -> Unit
                }
                ok -> when (action) {
                    SearchAction.ZOOM, SearchAction.RESUME -> mode = SearchMode.FIND
                    SearchAction.HINT -> return hint()
                    SearchAction.RESTART -> return start()
                    SearchAction.MAPS -> return choose()
                    SearchAction.SOUND -> { muted = !muted; return SearchEffect.SOUND }
                    SearchAction.EXIT -> return SearchEffect.EXIT
                }
            }
            SearchMode.RESULT -> when {
                back -> return choose()
                ok -> return when (result) {
                    0 -> start()
                    1 -> choose()
                    else -> SearchEffect.EXIT
                }
                else -> result = (result + dx + dy).mod(3)
            }
        }
        return SearchEffect.MOVE
    }

    /** Retain the selected SVG groups, camera and active time, never an uptime timestamp. */
    fun save() = intArrayOf(choice,mode.ordinal,action.ordinal,result,focused,mask,zoom,
        x.toBits(),y.toBits(),cx.toBits(),cy.toBits(),if (muted) 1 else 0,*indices,elapsedMs)
    fun restore(state: IntArray) {
        if (state.size !in 18..19 || state[0] !in maps.indices || state[1] !in SearchMode.values().indices ||
            state[2] !in SearchAction.values().indices || state[3] !in 0..2 || state[4] !in indices.indices ||
            state[5] !in 0..63 || state[6] !in 1..4) return
        val phase = SearchMode.values()[state[1]]
        if (phase != SearchMode.CHOOSE) {
            if (indices.indices.any { state[12+it] !in maps[state[0]].options[it].indices }) return
            if (phase != SearchMode.RESULT && state[5] and (1 shl state[4]) != 0) return
        }
        choice = state[0]
        mode = phase
        action = SearchAction.values()[state[2]]
        result = state[3]
        focused = state[4]
        mask = state[5]
        zoom = state[6]
        x = Float.fromBits(state[7])
        y = Float.fromBits(state[8])
        cx = Float.fromBits(state[9])
        cy = Float.fromBits(state[10])
        muted = state[11] == 1
        // Older saved rounds have no start time and cannot set a record.
        elapsedMs = state.getOrNull(18) ?: -1
        runningSince = -1L
        if (phase != SearchMode.CHOOSE) state.copyInto(indices,0,12,18)
    }
}
