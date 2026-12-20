/* Apache-2.0. Native TV adaptation of the Google Santa Tracker Web countdown.
 * Copyright 2020 Google LLC. See static/src/elements/santa-countdown.js, its
 * stylesheet and static/src/lib/time.js. Drawn with Canvas on the TV. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.view.animation.PathInterpolator
import com.google.android.apps.santatracker.R
import kotlin.math.roundToInt

internal const val LAUNCH_WINDOW_MS = 10_000L

/** Both phases follow the deadline, even after skipped frames or resuming in mid-countdown. */
internal data class LaunchMoment(val seconds: Int, val entrance: Float, val roll: Float)

internal fun launchMoment(remainingMs: Long, fromClock: Boolean, animate: Boolean): LaunchMoment? {
    if (remainingMs !in 1..LAUNCH_WINDOW_MS) return null
    val elapsed = LAUNCH_WINDOW_MS - remainingMs
    val seconds = ((remainingMs + 999) / 1000).toInt()
    val duration = when {
        !animate -> 150f
        fromClock -> 580f
        else -> 450f
    }
    // Enter on 10, never roll an 11 into the large sign.
    val roll = if (animate && seconds < 10) (elapsed % 1000 / 600f).coerceAtMost(1f) else 1f
    return LaunchMoment(seconds, (elapsed / duration).coerceAtMost(1f), roll)
}

/** Shared non-interactive finale on the village and tracker 1600 × 900 canvases. */
internal class LaunchFinale(context: Context, ui: TvText) {
    var clockFocused = false
    private val enter = PathInterpolator(.22f, 1f, .36f, 1f)
    private val fade = PathInterpolator(0f, 0f, .58f, 1f)
    private val step = PathInterpolator(.25f, .1f, .25f, 1f)
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG)
    private val seconds = ui["countdown_seconds"].uppercase(ui.locale)
    private val numbers = Array(11) { it.toString().padStart(2, '0') }
    private val digits = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = context.resources.getFont(R.font.lobster)
        textLocale = ui.locale
        textAlign = Paint.Align.CENTER
        textSize = 259.2f
        color = Color.WHITE
    }
    private val caption = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(context.resources.getFont(R.font.sans), 600, false)
        textLocale = ui.locale
        textAlign = Paint.Align.CENTER
        textSize = 50.4f
        letterSpacing = .057f
        fitLabel(seconds, 308f)
        color = Color.WHITE
    }
    private val numberY = -43.2f - center(digits, "08")
    private val captionY = 205.2f - center(caption, seconds)

    // A continuous silhouette with two mirrored flourishes. 64vmin is 576 TV units.
    private val ribbon = Path().apply {
        moveTo(-144f, -288f)
        lineTo(144f, -288f)
        cubicTo(225f, -284f, 238f, -221f, 230f, -146f)
        cubicTo(223f, -74f, 218f, -13f, 288f, 0f)
        cubicTo(218f, 13f, 223f, 74f, 230f, 146f)
        cubicTo(238f, 221f, 225f, 284f, 144f, 288f)
        lineTo(-144f, 288f)
        cubicTo(-225f, 284f, -238f, 221f, -230f, 146f)
        cubicTo(-223f, 74f, -218f, 13f, -288f, 0f)
        cubicTo(-218f, -13f, -223f, -74f, -230f, -146f)
        cubicTo(-238f, -221f, -225f, -284f, -144f, -288f)
        close()
    }

    /** True replaces the compact clock. [origin] is the clock's unscaled on-screen rectangle. */
    fun draw(c: Canvas, remainingMs: Long, origin: RectF?, animate: Boolean): Boolean {
        val source = origin?.takeUnless { it.isEmpty }
        val moment = launchMoment(remainingMs, source != null, animate) ?: return false
        val progress = (if (animate) enter else fade).getInterpolation(moment.entrance)
        val from = if (animate) source else null
        val opacity = if (from != null) .75f + .25f * progress else progress
        val startScale = when {
            from != null -> from.height() / 576f
            animate -> .85f
            else -> 1f
        }
        val scale = startScale + (1f - startScale) * progress
        c.save()
        c.translate(800f, 450f)
        if (from != null) {
            c.translate((from.centerX() - 800f) * (1f - progress), (from.centerY() - 450f) * (1f - progress))
        }
        c.scale(scale, scale)
        c.save()
        c.translate(10.8f, 21.6f)
        ink.color = Color.BLACK
        ink.alpha = (38 * opacity).roundToInt()
        c.drawPath(ribbon, ink)
        c.restore()
        ink.color = 0xffff3333.toInt()
        ink.alpha = (255 * opacity).roundToInt()
        c.drawPath(ribbon, ink)
        if (clockFocused) {
            ink.style = Paint.Style.STROKE
            ink.strokeWidth = 6f
            ink.color = Color.WHITE
            ink.alpha = (255 * opacity).roundToInt()
            c.drawPath(ribbon, ink)
            ink.style = Paint.Style.FILL
        }
        // Keep the rolling numbers clear of the localized caption.
        c.save()
        c.clipRect(-216f, -288f, 216f, 164f)
        val roll = step.getInterpolation(moment.roll)
        if (roll < 1f) {
            digits.alpha = (255 * opacity * (1f - roll)).roundToInt()
            c.drawText(numbers[moment.seconds + 1], 0f, numberY - 288f * roll, digits)
        }
        digits.alpha = (255 * opacity * roll).roundToInt()
        c.drawText(numbers[moment.seconds], 0f, numberY + 288f * (1f - roll), digits)
        c.restore()
        caption.alpha = (204 * opacity).roundToInt()
        c.drawText(seconds, 0f, captionY, caption)
        c.restore()
        return true
    }

    private fun center(font: Paint, text: String): Float {
        val bounds = Rect()
        font.getTextBounds(text, 0, text.length, bounds)
        return bounds.exactCenterY()
    }
}
