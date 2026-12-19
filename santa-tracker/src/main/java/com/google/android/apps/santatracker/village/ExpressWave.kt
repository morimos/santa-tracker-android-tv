/* Google Santa Tracker Elf Express, Copyright 2020 Google LLC.
 * Native Android TV adaptation under Apache-2.0.
 * See assets/legal for original sources, licenses and modifications. */
package com.google.android.apps.santatracker.village

import java.io.Reader
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.Random
import kotlin.math.*

/** Numeric fields exported from constants.js. No scripting engine is needed on the TV. */
internal class ExpressWave private constructor(row: List<Float>) {
    val number = row[0].toInt()
    val floors = row[1].toInt()
    val startFloors = row[2].toInt()
    val target = (row[3] + row[5] + row[7]).toInt()
    val startGap = row[4]
    val endGap = row[8]
    val pairs = row[9].toInt()
    val snowballs = row[10].toInt()
    val gusts = row[11].toInt()
    val gustMul = row[12]
    val sameCat = row[13]
    val teeter = row[17]
    val peakSize = row[18].toInt()
    val beltCap = intArrayOf(4,5,5,6,6,5,5,5)[number-1]
    val snowSlots = when (snowballs) {
        1 -> floatArrayOf(3f)
        2 -> floatArrayOf(2.8f,5.6f)
        3 -> floatArrayOf(2.6f,5.4f,2.8f)
        4 -> floatArrayOf(2.4f,5.2f,2.4f,5.2f)
        else -> floatArrayOf()
    }

    companion object {
        fun read(reader: Reader): List<ExpressWave> = reader.readLines().mapIndexed { index, line ->
            val values = line.split(' ').map(String::toFloat)
            require(values.size == 20 && values[0].toInt() == index+1)
            ExpressWave(values)
        }.also { require(it.size == 8) }
    }
}

/** Schedule a single event ahead. The eight-second curves use nominal time so the paired
 * jitter cancels out even when a belt fills up and delays the next event. */
internal class ExpressFlow(private val random: Random, var floors: Int) {
    private enum class Event { SEED, NORMAL, FIRST, SECOND, PEAK, EXTRA }
    private var event = Event.SEED
    private val beltBag = arrayListOf<Int>()
    private val toyBag = arrayListOf<Int>()
    private var lastBelt = -1
    private var lastCat = 0
    private var beltRun = 0
    private var maxRun = 0
    private var catRun = 0
    private var clock = 0f
    private var build = 0f
    private var cycle = 0
    private var paired = false
    private var pairs = 0
    private var balls = 0
    private var snowBelt = -1
    private var lastSnow = -1
    private var addSnow = false
    private var peak = 0
    private var peakGap = 0f
    private var jitter = 0f
    private var delay = .04f
    private var sent = 0
    private var gustBelt = -1
    var gust = 0f
        private set

    private fun draw(w: ExpressWave, belt: Boolean, anchor: Int, avoid: Int, near: Boolean): Int {
        val bag = if (belt) beltBag else toyBag
        val last = if (belt) lastBelt else lastCat
        val run = if (belt) beltRun else catRun
        val limit = near || w.number <= 2
        fun allowed(value: Int) = run < 2 || last != value
        fun close(value: Int) = !limit || abs(anchor-value) <= 1
        if (bag.isEmpty()) {
            bag.addAll(0 until floors)
            when {
                belt && w.number <= 2 && allowed(anchor) -> bag.add(anchor)
                !belt && allowed(last) && random.nextFloat() < w.sameCat -> bag.add(last)
                !belt && w.number <= 2 && allowed(anchor) && random.nextFloat() < w.sameCat -> bag.add(anchor)
            }
            java.util.Collections.shuffle(bag, random)
            if (belt && maxRun < 2 && beltRun == 1 && bag.remove(last)) bag.add(0,last)
        }
        val pick = when {
            !belt && allowed(last) && random.nextFloat() < w.sameCat && close(last) && last in bag -> last
            else -> bag.firstOrNull { allowed(it) && it != avoid && close(it) }
                ?: bag.firstOrNull { allowed(it) && it != avoid }
        }
        if (pick != null) {
            bag.remove(pick)
            return pick
        }
        val rest = (0 until floors).filter { allowed(it) }
        val possible = rest.filter { it != avoid }.ifEmpty { rest }
        return possible[random.nextInt(possible.size)]
    }

    private fun schedule(w: ExpressWave, goal: Int) {
        if (sent == 1 && w.number > 1) {
            delay = .06f
            return
        }
        if (event == Event.FIRST) {
            event = Event.SECOND
            delay = if (pairs <= w.gusts) .24f else .22f
            clock += delay
            build += delay
            return
        }
        if (peak > 0) {
            event = Event.PEAK
            delay = peakGap
            clock += delay
            peak--
            return
        }
        val hold = if (event == Event.PEAK) 2f else 0f
        if (hold > 0) {
            clock += hold
            cycle++
            build = 0f
            paired = false
            jitter = 0f
        }
        if (sent >= goal) {
            event = Event.EXTRA
            delay = hold+w.endGap
            clock += w.endGap
            return
        }
        val horizon = max(8f, w.target*(w.startGap+w.endGap)/2)
        fun gap() = w.startGap+(w.endGap-w.startGap)*min(1f,clock/horizon)
        val base = gap()
        val left = 8f-build
        addSnow = balls < w.snowballs && snowBelt < 0 && sent+2 <= goal &&
            (cycle > balls/2 || cycle == balls/2 && build >= w.snowSlots[balls] ||
                goal-sent <= (w.snowballs-balls)*2+1)
        if (!paired && snowBelt < 0 && !addSnow && pairs < w.pairs && sent+2 < goal &&
            build >= 1.5f && left >= base*1.45f) {
            event = Event.FIRST
            paired = true
            pairs++
            val step = max(.28f,base-(if (pairs <= w.gusts) .24f else .22f))
            delay = hold+max(.28f,step-jitter)
            jitter = 0f
            clock += step
            build += step
            return
        }
        event = Event.NORMAL
        val finish = left <= base*1.45f
        val step = if (finish) left else base
        val offset = jitter
        jitter = if (offset == 0f && left >= base*2.85f && sent+2 < goal)
            (random.nextFloat()-.5f)*.12f*base else 0f
        delay = hold+step+jitter-offset
        build += step
        clock += step
        if (finish) {
            peak = w.peakSize
            peakGap = round(gap()*500)/1000f
        }
    }

    fun tick(w: ExpressWave, dt: Float, recycled: Int, toys: MutableList<ExpressToy>) {
        gust = max(0f,gust-dt)
        delay = max(0f,delay-dt)
        if (delay > 0 || toys.count { it.active && !it.snow } >= w.beltCap) return
        val goal = w.target+recycled
        val unlock = w.startFloors < w.floors && sent in 0..4 && sent%2 == 0
        if (unlock) floors = min(w.floors,3+sent/2)
        val near = event != Event.NORMAL && event != Event.SEED || sent >= goal-3
        val avoid = when {
            event == Event.SECOND || event == Event.SEED && sent == 1 -> lastBelt
            addSnow -> lastSnow
            else -> -1
        }
        val belt = when {
            unlock -> floors-1
            snowBelt >= 0 -> snowBelt
            else -> draw(w,true,lastCat,avoid,near)
        }
        beltRun = if (belt == lastBelt) beltRun+1 else 1
        maxRun = max(beltRun,maxRun)
        lastBelt = belt
        snowBelt = -1
        val cat = if (event == Event.SECOND && w.number <= 2) lastCat else draw(w,false,belt,-1,near)
        catRun = if (cat == lastCat) catRun+1 else 1
        lastCat = cat
        val wind = event == Event.SECOND && pairs <= w.gusts
        val start = when {
            event == Event.SEED && w.number == 1 -> 78f
            event == Event.SEED -> if (sent == 0) 88f else 32f
            wind -> round(200f-226f*w.gustMul)
            else -> -26f
        }
        val tail = toys.filter { it.floor == belt && it.active }.minByOrNull { it.x }
        val x = if (tail == null) start else min(start,tail.x-(if (tail.snow) 56f else 52f))
        val icon = if (w.number >= 3 && random.nextFloat() < .55f) 1 else 0
        toys.add(ExpressToy(cat,icon,belt,x))
        if (event == Event.FIRST && pairs <= w.gusts) gust = 3.4f
        if (wind) {
            gust = 2.4f
            gustBelt = belt
            toys.filter { it.floor == belt && it.active }.forEach { it.speed = w.gustMul }
        }
        if (addSnow && !unlock) {
            lastSnow = belt
            snowBelt = belt
            balls++
            toys.add(ExpressToy(-1,0,belt,min(-78f,x-56)))
        }
        addSnow = false
        sent++
        if (event == Event.SEED) clock += if (sent == 1) .04f else .06f
        schedule(w,goal)
    }

    fun blown(t: ExpressToy) = gust > 0 && gust <= 2.4f && gustBelt == t.floor &&
        t.x < -160f+1220f*min(1f,(2.4f-gust)/.55f)

    fun save(out: DataOutputStream) = with(out) {
        writeUTF(event.name)
        for (bag in listOf(beltBag,toyBag)) {
            writeInt(bag.size)
            bag.forEach(::writeInt)
        }
        listOf(floors,lastBelt,lastCat,beltRun,maxRun,catRun,cycle,pairs,balls,snowBelt,lastSnow,
            peak,sent,gustBelt).forEach(::writeInt)
        listOf(clock,build,jitter,delay,gust,peakGap).forEach(::writeFloat)
        writeBoolean(paired)
        writeBoolean(addSnow)
    }

    fun restore(input: DataInputStream) = with(input) {
        event = Event.valueOf(readUTF())
        for (bag in listOf(beltBag,toyBag)) repeat(readInt()) { bag.add(readInt()) }
        floors = readInt()
        lastBelt = readInt()
        lastCat = readInt()
        beltRun = readInt()
        maxRun = readInt()
        catRun = readInt()
        cycle = readInt()
        pairs = readInt()
        balls = readInt()
        snowBelt = readInt()
        lastSnow = readInt()
        peak = readInt()
        sent = readInt()
        gustBelt = readInt()
        clock = readFloat()
        build = readFloat()
        jitter = readFloat()
        delay = readFloat()
        gust = readFloat()
        peakGap = readFloat()
        paired = readBoolean()
        addSnow = readBoolean()
    }
}
