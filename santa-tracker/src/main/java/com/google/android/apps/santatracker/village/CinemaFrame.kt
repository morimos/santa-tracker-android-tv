// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.graphics.Canvas
import android.graphics.RectF
import android.graphics.drawable.Drawable

internal interface CinemaScene {
    fun draw(canvas: Canvas, frame: CinemaFrame)
}

/** The renderer only sees the projection, never file paths, storage or deletion controls. */
internal class CinemaFrame(private val reel: CinemaReel, private val images: Map<Long, Drawable>) {
    val index get() = reel.index
    val timeMs get() = reel.timeMs
    val elapsedMs get() = reel.elapsedMs
    val durationMs get() = reel.durationMs
    val introLeftMs get() = reel.introLeftMs
    val outroMs get() = reel.outroMs
    val direction get() = reel.direction
    val count get() = reel.count
    val animate get() = reel.animate

    fun aspect(offset: Int): Float {
        val image = images[reel.id(offset)] ?: return 1f
        return image.intrinsicWidth.toFloat() / image.intrinsicHeight
    }

    fun picture(canvas: Canvas, offset: Int, bounds: RectF, alpha: Int = 255) {
        if (alpha <= 0 || bounds.isEmpty) return
        val image = images[reel.id(offset)] ?: return
        val w = image.intrinsicWidth
        val h = image.intrinsicHeight
        val scale = minOf(bounds.width() / w, bounds.height() / h)
        canvas.save()
        canvas.translate(bounds.centerX() - w * scale / 2f, bounds.centerY() - h * scale / 2f)
        canvas.scale(scale, scale)
        image.alpha = alpha.coerceIn(0, 255)
        image.draw(canvas)
        canvas.restore()
    }
}
