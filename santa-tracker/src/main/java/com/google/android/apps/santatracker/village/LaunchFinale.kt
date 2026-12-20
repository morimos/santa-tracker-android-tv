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

/** The village and both map sizes use the same right-anchored Web ribbon. */
internal class LaunchClock(
    context: Context, ui: TvText, top: Float, right: Float = 1540f, height: Float = 108f
) {
    private val bounds = RectF(right, top, right, top + height)
    private val roll = CountdownRoll()
    private val finale = LaunchFinale(context, ui)
    private val step = PathInterpolator(.25f, .1f, .25f, 1f)
    private val ribbon = Path()
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeJoin = Paint.Join.ROUND }
    // Scale the desktop measurements from santa-countdown.scss to the TV canvas.
    private val unit = height / 60f
    private val digits = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = context.resources.getFont(R.font.lobster)
        textLocale = ui.locale
        textAlign = Paint.Align.CENTER
        color = Color.WHITE
        textSize = 27f * unit
        letterSpacing = -.035f
    }
    private val numberY = 25.5f * unit - center(digits, "08")
    private val caption = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(context.resources.getFont(R.font.sans), 700, false)
        textLocale = ui.locale
        textAlign = Paint.Align.CENTER
        letterSpacing = .06f
        color = 0xccffffff.toInt()
    }
    private val units = listOf("days", "hours", "minutes", "seconds").map {
        ui["countdown_$it"].uppercase(ui.locale)
    }
    private val captionSizes = FloatArray(units.size) {
        caption.textSize = 9.6f * unit
        caption.fitLabel(units[it], 40f * unit)
        caption.textSize
    }
    var description = ""
        private set

    fun reset() = roll.reset()

    fun update(remainingMs: Long): Boolean {
        if (!roll.update(remainingMs)) return false
        description = roll.visible.joinToString(" ") { roll.parts[it] + " " + units[it] }
        // 44 per field, a 1px separator, and 8px of flourish at either end.
        // One seconds field is exactly square, matching the first frame of the finale.
        val count = roll.visible.count()
        val extra = if (roll.parts[0].length > 2) 8 else 0
        val width = if (count == 0) 0f else (45 * count + 15 + extra) * unit
        val left = bounds.right - width
        if (left != bounds.left) {
            bounds.left = left
            ribbon.shape(width, bounds.height())
        }
        return true
    }

    /** True requests another ribbon frame. The final ten seconds use the existing launch loop. */
    fun draw(c: Canvas, remainingMs: Long, animate: Boolean, focused: Boolean = false,
             expand: Boolean = true): Boolean {
        update(remainingMs)
        if (bounds.isEmpty) return false
        finale.clockFocused = focused
        if (expand && finale.draw(c, remainingMs, bounds, animate)) return false
        val progress = if (animate) roll.progress(remainingMs) else 1f
        val eased = step.getInterpolation(progress)
        c.save()
        c.translate(bounds.centerX(), bounds.centerY())
        c.save()
        c.translate(3f * unit, 8f * unit)
        ink.color = 0x1a000000
        c.drawPath(ribbon, ink)
        c.restore()
        if (focused) {
            ink.style = Paint.Style.STROKE
            ink.strokeWidth = 11f * unit
            ink.color = 0xaa073661.toInt()
            c.drawPath(ribbon, ink)
            ink.strokeWidth = 6f * unit
            ink.color = Color.WHITE
            c.drawPath(ribbon, ink)
            ink.style = Paint.Style.FILL
        }
        ink.color = 0xffff3333.toInt()
        c.drawPath(ribbon, ink)

        c.translate(-bounds.width() / 2f, -bounds.height() / 2f)
        var left = 8f * unit
        ink.color = 0x40000000
        for (i in roll.visible.first..roll.visible.last) {
            if (i != roll.visible.first) {
                c.drawRect(left, 7f * unit, left + unit, 53f * unit, ink)
                left += unit
            }
            val slot = (if (roll.parts[i].length > 2) 52f else 44f) * unit
            val x = left + slot / 2f
            if (progress < 1f && roll.changed(i)) {
                c.save()
                c.clipRect(left, 0f, left + slot, 40f * unit)
                digits.alpha = (255 * (1f - eased)).roundToInt()
                c.drawText(roll.previous[i], x, numberY - 30f * unit * eased, digits)
                digits.alpha = (255 * eased).roundToInt()
                c.drawText(roll.parts[i], x, numberY + 30f * unit * (1f - eased), digits)
                digits.alpha = 255
                c.restore()
            } else {
                c.drawText(roll.parts[i], x, numberY, digits)
            }
            caption.textSize = captionSizes[i]
            c.drawText(units[i], x, 48f * unit - (caption.ascent() + caption.descent()) / 2f, caption)
            left += slot
        }
        c.restore()
        return progress < 1f
    }
}

/** Join the two 11 × 44 SVG flourishes into one seamless path for shadow, focus and fill. */
private fun Path.shape(width: Float, height: Float) {
    rewind()
    val end = width / 2f
    val scale = height / 44f
    fun edge(x: Float, s: Float) {
        cubicTo(x + 9.19f*s, -21.87f*s, x + 7.51f*s, -21.40f*s, x + 6.24f*s, -20f*s)
        cubicTo(x + 3.69f*s, -17.81f*s, x + 4.09f*s, -14.15f*s, x + 4.43f*s, -11.22f*s)
        cubicTo(x + 4.56f*s, -9.75f*s, x + 4.70f*s, -8.22f*s, x + 4.63f*s, -6.56f*s)
        cubicTo(x + 4.56f*s, -2.63f*s, x + 2.82f*s, -.50f*s, x, 0f)
        cubicTo(x + 2.82f*s, .57f*s, x + 4.56f*s, 2.70f*s, x + 4.63f*s, 6.62f*s)
        cubicTo(x + 4.70f*s, 8.29f*s, x + 4.56f*s, 9.82f*s, x + 4.43f*s, 11.22f*s)
        cubicTo(x + 4.09f*s, 14.15f*s, x + 3.76f*s, 17.81f*s, x + 6.24f*s, 20f*s)
        cubicTo(x + 7.51f*s, 21.40f*s, x + 9.19f*s, 21.93f*s, x + 11f*s, 22f*s)
    }
    moveTo(-end + 11f * scale, -height / 2f)
    edge(-end, scale)
    lineTo(end - 11f * scale, height / 2f)
    edge(end, -scale)
    close()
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

    private val ribbon = Path().apply { shape(576f, 576f) }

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

}

private fun center(font: Paint, text: String): Float {
    val bounds = Rect()
    font.getTextBounds(text, 0, text.length, bounds)
    return bounds.exactCenterY()
}
