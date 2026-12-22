// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

import java.util.concurrent.Executor

/** Map coverage in unrotated logical coordinates, including the tilted camera's corners. */
internal class AtlasArea(view: JourneyProjection) {
    val width = if (view.transformed) ORBIT_SIDE else 1984
    val height = if (view.transformed) ORBIT_SIDE else 1280
    val lng = longitudeNear(view.lng + (view.pivotX - view.anchorX) / view.scale, 0.0)
    val lat = view.lat - (view.pivotY - 440f) / view.scale
    val scale = scaleFor(view)

    fun margin(view: JourneyProjection): Float {
        val x = view.x(lng)
        val y = view.y(lat)
        val ratio = view.scale / scale
        return minOf(width * ratio / 2f - maxOf(x - view.left, view.right - x),
            height * ratio / 2f - maxOf(y - view.top, view.bottom - y))
    }

    fun usable(view: JourneyProjection?) = view != null &&
        scaleFor(view) <= scale * MAX_MAGNIFICATION && margin(view) >= 0f

    companion object {
        const val OVERVIEW_SCALE = 2048f / 360
        const val MAX_MAGNIFICATION = 1.32f
        private const val ORBIT_SIDE = 1584
        fun scaleFor(view: JourneyProjection) = if (!view.transformed) view.scale else
            view.scale * (ORBIT_SIDE / 2f) / (view.radius + 160f)
    }
}

/** At most one render is queued or running. A completed page only replaces the
 * visible one on a draw that can actually use it. Display lists may still own
 * older images, so never overwrite or recycle them. */
internal class AtlasDetail<T : Any>(
    private val worker: Executor, private val render: (AtlasArea, () -> Boolean) -> T?
) {
    class Page<T>(val area: AtlasArea, val image: T)
    private var current: Page<T>? = null
    private var previousMargin = 0f
    private var previousScale = 0f
    @Volatile private var wanted: JourneyProjection? = null
    private var running = false
    private var ready: Page<T>? = null
    val loading get() = wanted != null

    @Synchronized fun release() {
        wanted = null
        current = null
        ready = null
        previousScale = 0f
    }

    @Synchronized fun frame(view: JourneyProjection): Page<T>? {
        val scale = AtlasArea.scaleFor(view)
        if (scale <= AtlasArea.OVERVIEW_SCALE) {
            release()
            return null
        }
        val fresh = ready
        ready = null
        if (fresh != null && fresh.area.usable(view)) {
            current = fresh
            previousMargin = 0f
        }
        val page = current
        val margin = page?.area?.margin(view) ?: -1f
        // Look ahead up to five frames at the current speed. A slow pan can
        // use more of the existing page before allocating another one.
        val reserve = ((previousMargin - margin) * 5f).coerceIn(16f, 64f)
        previousMargin = margin
        val limit = if (previousScale == scale) 1.01f else AtlasArea.MAX_MAGNIFICATION
        previousScale = scale
        wanted = if (page == null || margin < reserve || scale > page.area.scale * limit) view else null
        if (wanted != null && !running) {
            running = true
            worker.execute {
                var completed: Page<T>? = null
                try {
                    // Read the latest projection *after* waiting for the worker.
                    val area = wanted?.let { AtlasArea(it) } ?: return@execute
                    val image = render(area) { area.usable(wanted) } ?: return@execute
                    completed = Page(area, image)
                } finally {
                    synchronized(this) {
                        ready = completed?.takeIf { it.area.usable(wanted) }
                        running = false
                    }
                }
            }
        }
        return if (margin >= 0f) page else null
    }
}
