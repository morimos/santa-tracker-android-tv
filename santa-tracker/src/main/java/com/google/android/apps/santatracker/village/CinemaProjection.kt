// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.view.View
import java.util.concurrent.Executor
import kotlin.math.roundToInt

/** A bounded working set, including the outgoing artwork during a transition. */
@android.annotation.SuppressLint("ViewConstructor")
internal class CinemaProjection(
    private val host: VillageScreen,
    private val reel: CinemaReel,
    private val pictures: Map<Long, Picture>,
    private val worker: Executor,
    private val ready: () -> Unit,
    private val unavailable: (Long) -> Unit
) : View(host) {
    private val scene: CinemaScene = when (reel.program) {
        CinemaProgram.PREMIERE -> CinemaPremiere(host)
        CinemaProgram.HEARTH -> CinemaFireplace(host)
        CinemaProgram.ELVES -> CinemaElves(host)
    }
    private val cache = mutableMapOf<Long, Drawable>()
    private val frame = CinemaFrame(reel, cache)
    private var lastTick = 0L
    private var loaded = false
    private var focused = false
    @Volatile private var generation = 0

    fun prepare() {
        val wanted = reel.window()
        val ticket = ++generation
        val iter = cache.entries.iterator()
        while (iter.hasNext()) {
            val entry = iter.next()
            if (entry.key !in wanted) {
                release(entry.value)
                iter.remove()
            }
        }
        val missing = wanted.filterNot(cache::containsKey)
        // Never interrupt the visible slide to decode a future neighbour.
        val visible = if (reel.program == CinemaProgram.ELVES) listOf(reel.id(), reel.id(-1), reel.id(1))
            else listOf(reel.id())
        loaded = visible.all { it in cache }
        if (missing.isNotEmpty()) worker.execute {
            for (id in missing) {
                if (ticket != generation) return@execute
                val result = decode(pictures.getValue(id))
                host.mainExecutor.execute commit@{
                    if (ticket != generation) return@commit
                    if (result == null) {
                        unavailable(id)
                        return@commit
                    }
                    result.setBounds(0, 0, result.intrinsicWidth, result.intrinsicHeight)
                    result.callback = this
                    cache[id] = result
                    if (!loaded && visible.all { it in cache }) {
                        loaded = true
                        sync(focused)
                        ready()
                    }
                }
            }
        }
        sync(focused)
        if (loaded) ready()
    }

    private fun decode(picture: Picture): Drawable? = try {
        val width = when (reel.program) {
            CinemaProgram.PREMIERE -> 1920
            CinemaProgram.HEARTH -> 1080
            CinemaProgram.ELVES -> 800
        }
        val source = ImageDecoder.createSource(context.contentResolver, picture.uri)
        ImageDecoder.decodeDrawable(source) { decoder, info, _ ->
            val size = info.size
            val scale = minOf(width.toFloat() / size.width, minOf(1080, width).toFloat() / size.height)
            if (scale < 1f) decoder.setTargetSize(
                (size.width * scale).roundToInt().coerceAtLeast(1),
                (size.height * scale).roundToInt().coerceAtLeast(1)
            )
        }.takeIf { it.intrinsicWidth > 0 && it.intrinsicHeight > 0 }
    } catch (_: Exception) { null }

    override fun verifyDrawable(who: Drawable) = super.verifyDrawable(who) || cache.containsValue(who)

    fun sync(active: Boolean) {
        focused = active
        lastTick = 0L
        val run = loaded && focused && !reel.paused
        keepScreenOn = run
        for ((id, item) in cache) {
            if (item !is AnimatedImageDrawable) continue
            val shown = id == reel.id() || (reel.program == CinemaProgram.ELVES &&
                (id == reel.id(1) || id == reel.id(-1)))
            if (run && shown) {
                item.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                if (!item.isRunning) item.start()
            } else if (item.isRunning) item.stop()
        }
        invalidate()
    }

    private fun release(image: Drawable) {
        (image as? AnimatedImageDrawable)?.stop()
        unscheduleDrawable(image)
        image.callback = null
    }

    fun close() {
        generation++
        loaded = false
        focused = false
        keepScreenOn = false
        cache.values.forEach(::release)
        cache.clear()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.BLACK)
        if (!loaded) return
        val now = SystemClock.uptimeMillis()
        if (focused && !reel.paused) {
            val previous = reel.index
            if (lastTick != 0L) reel.advance(now - lastTick)
            lastTick = now
            if (previous != reel.index) {
                prepare()
                if (!loaded) return
            }
        }
        val scale = minOf(width / VW.toFloat(), height / VH.toFloat())
        canvas.save()
        canvas.translate((width - scale * VW) / 2f, (height - scale * VH) / 2f)
        canvas.scale(scale, scale)
        canvas.clipRect(0, 0, VW, VH)
        scene.draw(canvas, frame)
        canvas.restore()
        if (focused && !reel.paused) postInvalidateDelayed(33L)
    }
}
