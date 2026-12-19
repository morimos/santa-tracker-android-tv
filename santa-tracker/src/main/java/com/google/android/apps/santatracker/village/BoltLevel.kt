/* Google Santa Tracker Build & Bolt, Copyright 2020 Google LLC.
 * Native TV adaptation under Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.InputStream

/** Coordinates use the Web board's 28 by 16 grid. An elf occupies one cell. */
internal data class BoltRect(val x: Float, val y: Float, val w: Float, val h: Float) {
    fun contains(px: Float, py: Float) = px >= x && px < x + w && py >= y && py < y + h
    fun near(elf: BoltElf) = elf.x in (x - 1.15f)..(x + w + .15f) &&
        elf.y in (y - 1.15f)..(y + h + .15f)
}

internal data class BoltTable(val area: BoltRect, val style: Int, val part: Int)
internal data class BoltBox(val area: BoltRect, val owner: Int, val side: Boolean,
                            val middle: Boolean, val flipped: Boolean)
internal data class BoltTrack(val area: BoltRect, val vertical: Boolean, val length: Float,
                              val speed: Float, val penguin: Boolean)

internal class BoltLevel private constructor(header: List<String>) {
    val toy = header[1]
    val parts = when (toy) { "car" -> 2; "teddy", "robot" -> 3; "rocket" -> 4; else -> error(toy) }
    val capacity = header[2].toInt()
    val seconds = header[3].toInt()
    val hurry = header[4].toInt()
    val starts = List(2) { header[5 + 2 * it].toFloat() to header[6 + 2 * it].toFloat() }
    val walls = mutableListOf<BoltRect>()
    val pits = mutableListOf<BoltRect>()
    val ice = mutableListOf<BoltRect>()
    val fences = mutableSetOf<BoltRect>()
    val tables = mutableListOf<BoltTable>()
    val boxes = mutableListOf<BoltBox>()
    val tracks = mutableListOf<BoltTrack>()

    private fun add(f: List<String>) {
        val x = f[1].toFloat()
        val y = f[2].toFloat()
        fun area() = BoltRect(x, y, f[3].toFloat(), f[4].toFloat())
        when (f[0]) {
            "wall" -> walls.add(area())
            "pit" -> pits.add(area())
            "ice" -> ice.add(area())
            "platform", "penguin" -> tracks.add(BoltTrack(area(), f[5] == "1",
                f[6].toFloat(), f[7].toFloat(), f[0] == "penguin"))
            "table" -> tables.add(BoltTable(if (f[3] == "1") BoltRect(x,y,2f,3f)
                else BoltRect(x,y,3f,2f), f[4].toInt(), f[5].toInt()))
            "box" -> boxes.add(BoltBox(BoltRect(x,y,2f,2f), if (f[3] == "a") 0 else 1,
                f[4] == "1", f[5] == "1", f[6] == "1"))
            "fence" -> fences.add(when (f[3]) {
                "left" -> BoltRect(x,y,0f,1f)
                "right" -> BoltRect(x+1,y,0f,1f)
                "top" -> BoltRect(x,y,1f,0f)
                "bottom" -> BoltRect(x,y+1,1f,0f)
                else -> error(f[3])
            })
            else -> error(f[0])
        }
    }

    companion object {
        fun read(input: InputStream): List<BoltLevel> {
            val levels = mutableListOf<BoltLevel>()
            input.bufferedReader().forEachLine { row ->
                val fields = row.split(' ')
                if (fields[0] == "level") levels.add(BoltLevel(fields))
                else levels.last().add(fields)
            }
            return levels
        }
    }
}

/** Integrate the original per-frame speeds at 60 Hz even on 30 Hz displays. */
internal class BoltSlider(val track: BoltTrack) {
    private var offset = 0f
    var reversing = false
        private set
    val x get() = track.area.x + if (track.vertical) 0f else offset
    val y get() = track.area.y + if (track.vertical) offset else 0f
    val distance get() = offset
    fun restore(distance: Float, reverse: Boolean) {
        offset = distance
        reversing = reverse
    }
    fun carries(e: BoltElf) = !track.penguin && e.x + .5f >= x && e.x + .5f < x + track.area.w &&
        e.y + .5f >= y && e.y + .5f < y + track.area.h

    fun step() {
        offset = (offset + if (reversing) -track.speed else track.speed).coerceIn(0f, track.length)
        if (offset == 0f || offset == track.length) reversing = !reversing
    }
}
