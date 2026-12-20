/* Licensed under Apache-2.0. Copyright 2020 Google LLC.
 * TV adaptation of Santa Tracker Web's santa-weather.js and modvil village elf.
 * The native simulation uses the village clock instead of a separate timer. */
package com.google.android.apps.santatracker.village

import kotlin.random.Random

/** Coordinates use the 1600 × 1050 entrance, including the parts hidden by buildings. */
internal class VillageSky(private val random: Random = Random.Default) {
    class Flake {
        var x = 0f
        var y = 0f
        var radius = 0f
        var speed = 0f
        var alpha = 0
    }

    class Cloud {
        var x = 0f
        var y = 0f
        var width = 0f
        var alpha = 0
        var image = 0
    }

    val flakes = Array(40) { Flake().apply { placeFlake(this, initial = true) } }
    val clouds = Array(6) { Cloud().apply { placeCloud(this, initial = true) } }
    var wind = 0f
        private set
    private var targetWind = 0f
    private var windTicks = 0
    private var lastTime = -1L
    private var fraction = 0

    /** Reproduce the Web increments at 60 Hz even on slower TVs. Do not replay invisible frames. */
    fun advance(timeMs: Long, animate: Boolean) {
        val elapsed = timeMs - lastTime
        val first = lastTime < 0
        lastTime = timeMs
        if (!animate || first || elapsed !in 0L..100L) {
            fraction = 0
            return
        }
        fraction += elapsed.toInt() * 60
        while (fraction >= 1000) {
            fraction -= 1000
            tick()
        }
    }

    private fun tick() {
        if (windTicks == 0) {
            targetWind = .25f - random.nextFloat() * .5f
            windTicks = random.nextInt(1, 901)
        }
        windTicks--
        for (f in flakes) {
            f.x += .01f * WIDTH * wind / f.radius
            f.y += .0002f * HEIGHT * f.radius * f.speed
            if (f.y > HEIGHT || f.x < -WIDTH * .1f || f.x > WIDTH * 1.1f) placeFlake(f)
        }
        for (c in clouds) {
            c.x += .001f * WIDTH * wind * (4f - c.width / 50f)
            if ((targetWind > 0f && c.x > WIDTH + c.width) ||
                (targetWind < 0f && c.x < -c.width)) placeCloud(c)
        }
        wind += (targetWind - wind) / 200f
    }

    private fun placeFlake(f: Flake, initial: Boolean = false) {
        // After the initial scatter, snow enters from either side or the top.
        val side = if (initial) 0 else random.nextInt(-1, 2)
        f.x = when (side) {
            -1 -> -WIDTH * .1f
            1 -> WIDTH * 1.1f
            else -> random.nextFloat() * WIDTH
        }
        f.y = if (initial || side != 0) random.nextFloat() * HEIGHT else 0f
        f.speed = .5f + random.nextFloat()
        f.radius = 2f + random.nextFloat() * 2f
        f.alpha = random.nextInt(153, 256)
    }

    private fun placeCloud(c: Cloud, initial: Boolean = false) {
        c.width = 50f + random.nextFloat() * 100f
        c.x = when {
            initial -> random.nextFloat() * WIDTH
            targetWind > 0f -> -c.width / 2f
            else -> WIDTH + c.width / 2f
        }
        c.y = random.nextFloat() * HEIGHT * .4f
        c.alpha = random.nextInt(51, 230)
        c.image = random.nextInt(3)
    }

    companion object {
        const val WIDTH = 1600f
        const val HEIGHT = 1050f
        // The imported sky.webp is fully opaque below the skyline.
        const val HORIZON = 324f
    }
}

/** The Web elf alternates 3 s sweeps for 5 s, then rests for 10 s. No flash layer on TV. */
internal fun villageElfPhase(timeMs: Long, animate: Boolean): Float {
    val t = timeMs % 15_000L
    return if (!animate || t >= 5_000L) -1f else minOf(t, 6_000L - t) / 30f
}

/** Triples are percentages of animation time and the two vertical clip edges, from layer3.scss. */
internal class ElfBand(val dx: Float, val dy: Float, private vararg val keys: Int) {
    var top = 0f
        private set
    var bottom = 0f
        private set

    fun sample(phase: Float) {
        var i = 0
        while (i + 6 < keys.size && keys[i + 3] < phase) i += 3
        val weight = (phase - keys[i]) / (keys[i + 3] - keys[i])
        val a = keys[i + 1] + (keys[i + 4] - keys[i + 1]) * weight
        val b = keys[i + 2] + (keys[i + 5] - keys[i + 2]) * weight
        top = minOf(a, b) / 100f
        bottom = maxOf(a, b) / 100f
    }
}

internal fun villageElfBands() = arrayOf(
    ElfBand(3f, 0f,
        0,2,5, 10,15,15, 20,10,20, 30,1,2, 40,33,33, 50,44,44, 60,50,20, 70,70,70, 80,80,80, 90,50,55, 100,70,80),
    ElfBand(-3f, 0f,
        0,25,30, 15,3,3, 22,5,20, 31,20,20, 45,40,40, 51,52,59, 63,60,60, 76,75,75, 81,65,40, 94,45,50, 100,14,33),
    ElfBand(0f, -7f,
        0,1,3, 5,10,9, 10,5,6, 25,20,20, 27,10,10, 30,30,25, 33,15,16, 37,40,39, 40,20,21, 45,60,55,
        50,30,31, 53,70,69, 57,40,41, 60,80,75, 65,50,51, 70,90,90, 73,60,60, 80,100,99, 100,70,71)
)
