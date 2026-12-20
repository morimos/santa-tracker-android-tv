/*
 * Copyright 2020 Google LLC
 * Copyright 2026 Christmas Village TV contributors
 * SPDX-License-Identifier: Apache-2.0
 *
 * Native TV adaptation of the embedded modvil-tracker and its village divider.
 * The TV clock and the bundled itinerary supply all data. See tracker-map.json.
 */
package com.google.android.apps.santatracker.village

import android.animation.ValueAnimator
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import com.google.android.apps.santatracker.tracker.JourneyFrame
import com.google.android.apps.santatracker.tracker.JourneyMailbox
import java.time.Instant

/** An open letter is the only reader state that survives releasing the preview. */
internal data class VillageLetter(val stop: Int, val flipped: Boolean)

/** Attached only while the flight is visible. The village supplies the bottom of the screen. */
@android.annotation.SuppressLint("ViewConstructor")
internal class VillageJourneyView(
    activity: VillageScreen, private val nav: VillageJourneyNav, restored: VillageLetter?
) : View(activity) {
    private val departure = Instant.ofEpochSecond(nav.departure)
    private val route = JourneyData.route(activity)
    private val places = JourneyPlaces(activity.ui.locale, activity.ui["journey_pole"], activity.ui["journey_local"])
    private val mail = JourneyMailbox(route, activity.assets.open("tracker/postcards/index.tsv"))
    private val map = VillageJourneyMap(activity, route)
    private val arrival = VillageArrival(activity, route)
    private val panel = VillageJourneyPanel(activity, route, mail, places, departure, nav.lastPicture)
    private val reader = lazy { TrackerMailbox(activity, route, mail, places, departure) }
    private val anchor = PointF()
    private val divider = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        val image = activity.assets.open("tracker/map/divider-tracker.png").use {
            requireNotNull(BitmapFactory.decodeStream(it))
        }
        shader = BitmapShader(image, Shader.TileMode.REPEAT, Shader.TileMode.CLAMP)
    }

    val letter get() = if (mail.open) VillageLetter(mail.selected, mail.flipped) else null

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        if (restored != null) {
            mail.update(sample())
            nav.updateSelection(mail.deliveredThrough, SystemClock.uptimeMillis(), reading = true)
            if (nav.selectedIndex != null) mail.showDelivered(restored.stop, restored.flipped)
            else if (nav.mailboxFocused) mail.show(restored.stop, restored.flipped)
        }
    }

    private fun elapsed() = JourneyTime.now().toEpochMilli() - departure.toEpochMilli()
    private fun sample() = route.at(elapsed())

    private fun sync(frame: JourneyFrame, now: Long) {
        val pin = nav.selectedIndex
        val letter = mail.selected
        mail.update(frame)
        // When the clock rewinds, do not silently replace a pin's letter with another picture.
        if (pin != null && mail.open && (!mail.delivered(pin) || !mail.delivered(letter))) mail.close()
        nav.updateSelection(mail.deliveredThrough, now, mail.open)
    }

    fun closeLetter(): Boolean {
        if (!mail.open) return false
        val now = SystemClock.uptimeMillis()
        nav.updateSelection(mail.deliveredThrough, now, reading = true)
        mail.close()
        if (reader.isInitialized()) reader.value.update(sample(), inspecting = true, now)
        invalidate()
        return true
    }

    fun move(way: Way) {
        val now = SystemClock.uptimeMillis()
        sync(sample(), now)
        if (mail.open) {
            if (way == Way.LEFT) mail.step(-1)
            if (way == Way.RIGHT) mail.step(1)
        } else nav.move(way, mail.deliveredThrough, now)
        invalidate()
    }

    fun openOrFlip() {
        val pin = nav.selectedIndex
        sync(sample(), SystemClock.uptimeMillis())
        when {
            mail.open -> mail.flip()
            pin == null -> mail.show()
            pin == nav.selectedIndex -> mail.showDelivered(pin)
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val elapsedMs = elapsed()
        val frame = route.at(elapsedMs)
        // The village clock removes the whole section at landing. Never preview a future trip.
        if (frame.finished || frame.stopIndex == 0) return
        val now = SystemClock.uptimeMillis()
        val effects = JourneyTime.rate == 1 && ValueAnimator.areAnimatorsEnabled()
        sync(frame, now)
        val pin = nav.selectedIndex
        canvas.save()
        canvas.scale(width.toFloat() / VW, height.toFloat() / VH)
        map.draw(canvas, frame, now, effects, anchor, pin)
        panel.draw(canvas, frame, now, nav.mailboxFocused, arrival.estimate(elapsedMs, frame),
            effects && !mail.open && pin == null, anchor, pin)
        nav.lastPicture = mail.latestPicture
        canvas.save()
        canvas.translate(0f, 642f)
        canvas.drawRect(0f, 0f, VW.toFloat(), 72f, divider)
        canvas.restore()
        if (mail.open) {
            reader.value.update(frame, inspecting = true, now)
            reader.value.draw(canvas, anchor, now)
        }
        canvas.restore()
        val label = if (mail.open) reader.value.description else panel.description
        if (contentDescription != label) contentDescription = label
        postInvalidateDelayed(30L)
    }

    override fun onDetachedFromWindow() {
        if (reader.isInitialized()) reader.value.close()
        panel.close()
        map.close()
        super.onDetachedFromWindow()
    }
}
