/*
 * Copyright 2026 Google LLC, Apache License 2.0. See LICENSE.
 * TV adaptation of modvil-tracker-mailbox.js and its stylesheet.
 * Replaces mouse events with map inspection, focus-safe delivery and remote navigation.
 */
package com.google.android.apps.santatracker.village

import android.animation.ValueAnimator
import android.graphics.*
import android.view.animation.PathInterpolator
import com.google.android.apps.santatracker.R
import com.google.android.apps.santatracker.tracker.*
import java.time.Instant

internal class TrackerMailbox(
    activity: VillageScreen, private val route: SantaRoute, private val mail: JourneyMailbox,
    private val places: JourneyPlaces, departure: Instant
) {
    private val ui = activity.ui
    private val images = PostcardImages(activity.assets)
    private val box = images.image("mailbox.png")
    private val script = activity.resources.getFont(R.font.lobster)
    private val art = PostcardArt(ui, route, places, departure, mail, images,
        activity.resources.getFont(R.font.sans), script)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val delivery = PostcardDelivery()
    private val arrive = PathInterpolator(.16f, 1f, .3f, 1f)
    private val leave = PathInterpolator(.32f, 0f, .2f, 1f)
    private val turn = PathInterpolator(.22f, 1f, .36f, 1f)
    private val camera = Camera().apply { setLocation(0f, 0f, -20f) }
    private val seam = DashPathEffect(floatArrayOf(8f, 6f), 0f)
    private val arrow = Path().apply {
        moveTo(-7f, -19f)
        lineTo(12f, 0f)
        lineTo(-7f, 19f)
    }
    private val red = 0xffdc1e23.toInt()
    private val edge = 0xff9b1519.toInt()
    private var reading = -1
    private var back = false
    private var turnAt = 0L
    private var from = 0f
    private var angle = 0f
    private var total = ""
    private var number = ""
    private var count = -1
    private var motion = true
    var description = ""
        private set

    fun close() = images.close()

    fun update(frame: JourneyFrame, inspecting: Boolean, now: Long, countryPreview: Boolean = false) {
        val changed = count != mail.count
        if (changed) {
            count = mail.count
            total = count.toString()
        }
        delivery.update(frame, now, !mail.open && !inspecting && JourneyTime.rate == 1, countryPreview)
        val index = if (mail.open) mail.selected else delivery.stop
        val key = mail.picture(index)
        images.request(key)
        if (!mail.open) {
            reading = -1
            if (key != null) art.prepare(index)
            return
        }
        if (reading == index && back == mail.flipped && !changed) return
        art.prepare(index)
        if (reading != index) {
            angle = if (mail.flipped) 180f else 0f
            from = angle
            turnAt = 0
        } else if (back != mail.flipped) {
            turnAt = now
            from = angle
        }
        back = mail.flipped
        reading = index
        number = if (key == null) "" else "  ·  ${mail.position} / $count"
        description = if (key == null || back) art.description else
            places.name(route.stops[index]) + " · " + ui["postcard_flip_to_back"]
    }

    fun draw(c: Canvas, anchor: PointF, now: Long) {
        motion = ValueAnimator.areAnimatorsEnabled()
        if (mail.open) {
            gallery(c, now)
            return
        }
        val key = mail.picture(delivery.stop)
        if (key != null && delivery.arriving(now) > 0f && images.get(key) != null) {
            preview(c, key, anchor, now)
        }
        art.bitmap(c, box, 1431f, 128f, 98f)
        if (count > 0) {
            paint.color = Color.WHITE
            c.drawCircle(1513f, 144f, 27f, paint)
            paint.color = 0xff00785a.toInt()
            c.drawCircle(1513f, 144f, 23f, paint)
            art.label(c, total, 1513f, 144f, 38f, 21f)
        }
    }

    private fun preview(c: Canvas, key: String, anchor: PointF, now: Long) {
        val enter = if (motion) arrive.getInterpolation(delivery.arriving(now)) else 1f
        val exit = if (motion) leave.getInterpolation(delivery.leaving(now))
            else if (delivery.leaving(now) > 0f) 1f else 0f
        val x = anchor.x + (1374f - anchor.x) * enter + 90f * exit
        val y = anchor.y + (376f - anchor.y) * enter - 168f * enter * (1f - enter) - 194f * exit
        val scale = .362f * (.1f + .9f * enter) * (1f - exit)
        c.save()
        c.translate(x, y)
        c.rotate(-14f + 15f * enter + 8f * exit)
        c.scale(scale, scale)
        c.translate(-432f, -324f)
        frame(c)
        art.front(c, key)
        c.restore()
    }

    private fun frame(c: Canvas) {
        paint.color = 0x46000000
        c.drawRoundRect(-6f, -3f, 884f, 673f, 18f, 18f, paint)
        paint.color = edge
        c.drawRoundRect(-12f, -6f, 876f, 667f, 16f, 16f, paint)
        paint.color = red
        c.drawRoundRect(-12f, -12f, 876f, 660f, 16f, 16f, paint)
    }

    private fun tab(c: Canvas, x: Float, direction: Float) {
        c.save()
        c.translate(x, 324f)
        c.scale(direction, 1f)
        paint.color = edge
        c.drawRoundRect(-60f, -66f, 48f, 78f, 42f, 42f, paint)
        paint.color = red
        c.drawRoundRect(-60f, -72f, 48f, 72f, 42f, 42f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = 0xbbffffff.toInt()
        paint.pathEffect = seam
        c.drawRoundRect(-54f, -65f, 41f, 65f, 36f, 36f, paint)
        paint.pathEffect = null
        paint.strokeWidth = 9f
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        paint.color = Color.WHITE
        c.drawPath(arrow, paint)
        paint.style = Paint.Style.FILL
        c.restore()
    }

    private fun gallery(c: Canvas, now: Long) {
        c.drawColor(0xb4072133.toInt())
        art.label(c, ui["postcard_mailbox_label"] + number, 800f, 62f, 1340f, 41f, Color.WHITE, script)
        c.save()
        c.translate(368f, 109f)
        if (mail.canStep) {
            tab(c, -48f, -1f)
            tab(c, 912f, 1f)
        }
        val end = if (back) 180f else 0f
        val t = ((now - turnAt) / 650f).coerceIn(0f, 1f)
        angle = if (!motion || t == 1f) end else from + (end - from) * turn.getInterpolation(t)
        val key = mail.picture(reading)
        if (angle != end) {
            c.translate(432f, 324f)
            camera.save()
            camera.rotateY(if (angle < 90f) -angle else 180f - angle)
            camera.applyToCanvas(c)
            camera.restore()
            c.translate(-432f, -324f)
        }
        frame(c)
        if (key != null && angle < 90f) art.front(c, key) else art.back(c)
        c.restore()
        if (mail.canStep) {
            art.label(c, "←  " + ui["postcard_previous"], 268f, 823f, 396f, 25f)
            art.label(c, ui["postcard_next"] + "  →", 1332f, 823f, 396f, 25f)
        }
        if (key != null) {
            paint.color = edge
            c.drawRoundRect(544f, 785f, 1056f, 837f, 26f, 26f, paint)
            paint.color = red
            c.drawRoundRect(544f, 780f, 1056f, 832f, 26f, 26f, paint)
            val action = ui[if (back) "postcard_flip_to_front" else "postcard_flip_to_back"]
            art.label(c, "OK   ·   $action", 800f, 806f, 464f, 26f)
        }
        val y = if (key == null) 823f else 855f
        art.label(c, ui["back"] + "   ·   " + ui["postcard_close_mailbox"], 800f, y, 560f, 21f)
    }
}
