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
import android.app.AlertDialog
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.Shader
import android.os.SystemClock
import android.view.KeyEvent
import android.widget.FrameLayout
import com.google.android.apps.santatracker.tracker.JourneyFrame
import com.google.android.apps.santatracker.tracker.JourneyMailbox
import com.google.android.apps.santatracker.tracker.JourneyTargets
import java.time.Instant

/** An open letter is the only reader state that survives releasing the preview. */
internal data class VillageLetter(val stop: Int, val flipped: Boolean)

/** The North Pole preview and flight share the map above the village. */
@android.annotation.SuppressLint("ViewConstructor")
internal class VillageJourneyView(
    private val activity: VillageScreen, private val nav: VillageJourneyNav, restored: VillageLetter?,
    private val fullscreen: () -> Unit
) : FrameLayout(activity) {
    private val departure = Instant.ofEpochSecond(nav.departure)
    private val route = JourneyData.route(activity)
    private val places = JourneyPlaces(activity.ui.locale, activity.ui["journey_pole"], activity.ui["journey_local"])
    private val mail = JourneyMailbox(route, activity.assets.open("tracker/postcards/index.tsv"))
    private val map = VillageJourneyMap(activity, route, places)
    private val targets = JourneyTargets(route)
    private val ui = activity.ui
    private val launch = MapCountdownView(activity, departure, 40f)
    private var dialog: AlertDialog? = null
    val showingDialog get() = dialog != null
    val exploring get() = nav.center != null && !mail.open
    private val press = VillageMapPress()
    private val hold = Runnable { if (press.hold() && exploring && hasWindowFocus()) mapOptions() }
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
        setWillNotDraw(false)
        addView(launch)
        if (restored != null) {
            mail.update(sample())
            nav.updateSelection(mail.deliveredThrough, SystemClock.uptimeMillis(), reading = true)
            if (nav.selectedIndex != null || nav.center != null) mail.showDelivered(restored.stop, restored.flipped)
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
        if (mail.open && (pin != null || nav.center != null) &&
            ((pin != null && !mail.delivered(pin)) || !mail.delivered(letter))) mail.close()
        nav.updateSelection(mail.deliveredThrough, now, mail.open || showingDialog || !hasWindowFocus())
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

    fun move(way: Way, repeat: Int) {
        cancelPress()
        val now = SystemClock.uptimeMillis()
        sync(sample(), now)
        if (mail.open) {
            if (way == Way.LEFT) mail.step(-1)
            if (way == Way.RIGHT) mail.step(1)
        } else nav.move(way, mail.deliveredThrough, now, repeat)
        invalidate()
    }

    fun openOrFlip() {
        val pin = nav.selectedIndex
        val frame = sample()
        val now = SystemClock.uptimeMillis()
        sync(frame, now)
        when {
            mail.open -> mail.flip()
            pin == null && nav.exploreFocused -> nav.explore(frame.position, map.zoomLevel, now)
            pin == null -> mail.show()
            pin == nav.selectedIndex -> mail.showDelivered(pin)
        }
        invalidate()
    }

    private fun nearby(frame: JourneyFrame) =
        nav.center?.let { targets.nearby(it, nav.zoom, frame) }.orEmpty()

    private fun cancelPress() {
        removeCallbacks(hold)
        press.cancel()
    }

    fun mapPress(event: KeyEvent) {
        if (event.repeatCount == 0) {
            cancelPress()
            nav.interact(SystemClock.uptimeMillis())
            press.begin(event.keyCode, event.deviceId, event.downTime)
            postDelayed(hold, (event.downTime + VillageMapPress.HOLD_MS - SystemClock.uptimeMillis()).coerceAtLeast(0))
        } else if (event.isLongPress && press.matches(event.keyCode, event.deviceId)) {
            hold.run()
        }
    }

    fun mapRelease(event: KeyEvent): Boolean {
        if (!press.matches(event.keyCode, event.deviceId)) return false
        removeCallbacks(hold)
        val held = press.release(event.eventTime)
        if (!exploring || !hasWindowFocus() || event.isCanceled) return true
        if (held) mapOptions() else {
            val hits = nearby(sample())
            when (hits.size) {
                0 -> mapOptions()
                1 -> inspect(hits.first())
                else -> choose(ui["home_choose"], hits.map {
                    val stop = route.stops[it]
                    places.name(stop) + "  ·  " + places.country(stop)
                }, 0) { inspect(hits[it]) }
            }
        }
        return true
    }

    /** Recheck delivery after the chooser closes, even if the sleigh moved or time rewound. */
    private fun inspect(index: Int) {
        val frame = sample()
        mail.update(frame)
        if (frame.finished || index !in nearby(frame)) return
        if (mail.delivered(index)) {
            mail.showDelivered(index)
        } else if (index == frame.stopIndex) {
            val stop = route.stops[index]
            show(AlertDialog.Builder(activity).setTitle(places.name(stop))
                .setMessage(places.country(stop) + "\n" + ui["tracker_arrival"] + "  ·  " +
                    places.clock(stop, departure.plusMillis(stop.arrival)))
                .setPositiveButton(ui["back"], null).create())
        }
    }

    fun mapOptions() {
        cancelPress()
        if (!exploring || showingDialog) return
        val levels = (1..5).map { ui["box_zoom"] + "  ·  $it / 5" }
        choose(ui["journey_explore"], levels + ui["fullscreen"] + ui["journey_return"], nav.zoom) {
            when (it) {
                in levels.indices -> nav.setZoom(it, SystemClock.uptimeMillis())
                levels.size -> fullscreen()
                else -> nav.leaveSelection()
            }
        }
    }

    private fun choose(title: String, items: List<String>, initial: Int, action: (Int) -> Unit) {
        val window = AlertDialog.Builder(activity).setTitle(title)
            .setItems(items.toTypedArray()) { _, i ->
                if (isAttachedToWindow && exploring && !activity.isFinishing) action(i)
            }.setNegativeButton(ui["back"], null).create()
        show(window)
        window.listView.requestFocus()
        window.listView.setSelection(initial)
    }

    private fun show(window: AlertDialog) {
        dialog = window
        window.setOnDismissListener {
            if (dialog === window) {
                dialog = null
                nav.interact(SystemClock.uptimeMillis())
            }
        }
        window.show()
    }

    override fun onDraw(canvas: Canvas) {
        val elapsedMs = elapsed()
        val frame = route.at(elapsedMs)
        val waiting = frame.stopIndex == 0
        launch.update(if (waiting && nav.waiting) frame.remainingMs else 0L)
        // The activity owns the one-time handoff to Fullscreen and removes the map at landing.
        if (frame.finished || (waiting && !nav.waiting)) return
        val now = SystemClock.uptimeMillis()
        val effects = JourneyTime.rate == 1 && ValueAnimator.areAnimatorsEnabled()
        canvas.save()
        canvas.scale(width.toFloat() / VW, height.toFloat() / VH)
        if (waiting) {
            map.draw(canvas, frame, now, effects, anchor)
            panel.drawPole(canvas, frame.remainingMs <= LAUNCH_WINDOW_MS)
        } else {
            sync(frame, now)
            val pin = nav.selectedIndex
            val hits = nearby(frame)
            map.draw(canvas, frame, now, effects, anchor, pin, nav.center, nav.zoom, hits)
            panel.draw(canvas, frame, now, nav, arrival.estimate(elapsedMs, frame),
                effects && !mail.open && pin == null && nav.center == null, anchor, hits)
            nav.lastPicture = mail.latestPicture
        }
        canvas.save()
        canvas.translate(0f, 642f)
        canvas.drawRect(0f, 0f, VW.toFloat(), 72f, divider)
        canvas.restore()
        if (!waiting && mail.open) {
            reader.value.update(frame, inspecting = true, now)
            reader.value.draw(canvas, anchor, now)
        }
        canvas.restore()
        val label = when {
            waiting -> ui["journey_pole"] + " · " + ui["countdown"] + " " + launch.description +
                " · OK · " + ui["fullscreen"] + " · ↓ " + ui["explore"]
            mail.open -> reader.value.description
            else -> panel.description
        }
        if (contentDescription != label) contentDescription = label
        val delay = if (waiting && frame.remainingMs > LAUNCH_WINDOW_MS)
            (frame.remainingMs - 1L) % 1_000L + 1L else 30L
        postInvalidateDelayed(delay)
    }

    override fun onDetachedFromWindow() {
        cancelPress()
        dialog?.dismiss()
        dialog = null
        if (reader.isInitialized()) reader.value.close()
        panel.close()
        map.close()
        super.onDetachedFromWindow()
    }
}
