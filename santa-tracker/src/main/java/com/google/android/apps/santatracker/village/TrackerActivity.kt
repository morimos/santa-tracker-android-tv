/*
 * Copyright 2019. Google LLC
 * Licensed under the Apache License, Version 2.0. See LICENSE.
 * TV adaptation of tracker/ui/TrackerActivity with local data and D-pad controls.
 */
package com.google.android.apps.santatracker.village

import android.app.AlertDialog
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.OnBackPressedCallback
import com.google.android.apps.santatracker.tracker.JourneyControls
import com.google.android.apps.santatracker.tracker.JourneyForecast
import com.google.android.apps.santatracker.tracker.JourneyMailbox
import com.google.android.apps.santatracker.tracker.JourneySchedule
import com.google.android.apps.santatracker.tracker.SantaRoute
import com.google.android.apps.santatracker.tracker.TrackerSound
import java.time.Instant
import java.time.ZoneId

class TrackerActivity : VillageScreen() {
    private lateinit var screen: TrackerView
    private lateinit var sound: TrackerSound
    private lateinit var route: SantaRoute
    private lateinit var departure: Instant
    private lateinit var controls: JourneyControls
    private lateinit var mail: JourneyMailbox
    private lateinit var picker: HomePicker
    private lateinit var forecast: JourneyForecast
    private val cameraSettings by lazy { getSharedPreferences("journey_camera", MODE_PRIVATE) }
    private var muted = true
    private var resumed = false
    private var options: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val clock = VillageCountdown.at(JourneyTime.now())
        if (!clock.flying) { finish(); return }
        departure = clock.departure
        route = JourneyData.route(this)
        controls = JourneyControls(
            savedInstanceState?.getInt("stop", -1)?.takeIf { it >= 0 },
            savedInstanceState?.getInt("zoom") ?: if (JourneyTime.rate > 1) 0 else 2,
            savedInstanceState?.getBoolean("panel") ?: true
        )
        controls.automatic = cameraSettings.getBoolean("automatic", true)
        muted = savedInstanceState?.getBoolean("muted") ?: intent.getBooleanExtra("muted", true)
        sound = TrackerSound(this)
        mail = JourneyMailbox(route, assets.open("tracker/postcards/index.tsv"))
        mail.update(route.at(elapsed()))
        if (savedInstanceState?.getBoolean("reading") == true) {
            mail.show(savedInstanceState.getInt("letter"), savedInstanceState.getBoolean("flipped"))
        }
        forecast = JourneyForecast(route)
        screen = TrackerView(this, route, controls, mail, departure, forecast)
        picker = HomePicker(this, route, screen.places) { city ->
            screen.selectHome(city)
            if (city != null) controls.panel = true
            refresh()
        }
        screen.selectHome(forecast.find(picker.savedId()))
        setContentView(screen)
        screen.requestFocus()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = back()
        })
    }

    private fun elapsed() = JourneyTime.now().toEpochMilli() - departure.toEpochMilli()

    /** Check the clock even while a settings dialog has focus, never while in the background. */
    private val tick = object : Runnable {
        override fun run() {
            if (!resumed || isFinishing) return
            val elapsed = elapsed()
            if (elapsed !in 0L until JourneySchedule.DURATION_MS) {
                finish()
                options?.dismiss()
                picker.dismiss()
                return
            }
            val visible = hasWindowFocus() && options == null && !picker.showing
            val frame = route.at(elapsed)
            mail.update(frame)
            controls.updateIdle(SystemClock.uptimeMillis(), visible && !mail.open)
            if (visible) screen.display(frame, muted, elapsed)
            sound.sync(visible && JourneyTime.rate == 1, muted, frame.visiting)
            screen.postDelayed(this, if (visible) 33L else 250L)
        }
    }

    private fun refresh() {
        if (!::screen.isInitialized) return
        screen.removeCallbacks(tick)
        if (resumed && !isFinishing) tick.run() else {
            controls.updateIdle(SystemClock.uptimeMillis(), false)
            sound.sync(false, muted, false)
        }
    }

    override fun onResume() { super.onResume(); resumed = true; refresh() }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); refresh() }
    override fun onPause() { resumed = false; refresh(); super.onPause() }

    override fun onDestroy() {
        options?.dismiss()
        if (::picker.isInitialized) picker.dismiss()
        if (::sound.isInitialized) sound.close()
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (::controls.isInitialized) {
            outState.putInt("stop", controls.selected ?: -1)
            outState.putInt("zoom", controls.baseZoom)
            outState.putBoolean("panel", controls.panel)
            outState.putBoolean("muted", muted)
            outState.putBoolean("reading", mail.open)
            outState.putInt("letter", mail.selected)
            outState.putBoolean("flipped", mail.flipped)
        }
        super.onSaveInstanceState(outState)
    }

    private fun back() {
        if (mail.open) mail.close()
        else if (!controls.follow()) return finish()
        refresh()
    }

    private fun menu() {
        if (options != null || picker.showing || isFinishing) return
        mail.update(route.at(elapsed()))
        val items = mutableListOf<Pair<String, () -> Unit>>()
        fun item(title: String, action: () -> Unit) { items.add(title to action) }
        item(ui["postcard_mailbox_label"] + "  ·  " + mail.count) { mail.show(controls.selected ?: 0) }
        item(ui["home_location"]) {
            picker.show(forecast.suggest(ZoneId.systemDefault(), departure), screen.homeIndex)
        }
        screen.homeIndex?.let { city ->
            if (mail.delivered(city)) {
                val type = ui[if (mail.picture(city) == null) "home_note" else "home_postcard"]
                item(type + "  ·  " + screen.places.name(route.stops[city])) { mail.show(city) }
            }
        }
        item(ui["tracker_track"]) { controls.follow() }
        item(ui["journey_data"] + " · " + ui[if (controls.panel) "off" else "on"]) {
            controls.panel = !controls.panel
        }
        item(ui["journey_camera"] + " · " + ui[if (controls.automatic) "off" else "on"]) {
            // Turning off automation should leave the visible level in place.
            if (controls.autoFollowing) controls.interact(SystemClock.uptimeMillis(), screen.zoomLevel)
            controls.automatic = !controls.automatic
            cameraSettings.edit().putBoolean("automatic", controls.automatic).apply()
        }
        item(ui[if (muted) "unmute_sound" else "mute_sound"]) { muted = !muted }
        item(ui["gotovillage"]) { finish() }
        options = AlertDialog.Builder(this).setTitle(ui["santatracker"])
            .setItems(items.map { it.first }.toTypedArray()) { _, i -> items[i].second() }
            .setNegativeButton(ui["back"], null)
            .setOnDismissListener { options = null; refresh() }.create()
        options?.show()
        options?.listView?.requestFocus()
        options?.listView?.setSelection(0)
    }

    override fun onKeyDown(code: Int, event: KeyEvent): Boolean {
        if (!::screen.isInitialized || isFinishing) return super.onKeyDown(code, event)
        when (code) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (!mail.open) controls.interact(SystemClock.uptimeMillis(), screen.zoomLevel)
                if (event.repeatCount % 4 == 0) {
                    val direction = if (code == KeyEvent.KEYCODE_DPAD_LEFT) -1 else 1
                    if (mail.open) mail.step(direction) else controls.browse(route.at(elapsed()), direction)
                }
            }
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (!mail.open) controls.interact(SystemClock.uptimeMillis(), screen.zoomLevel)
                if (!mail.open && event.repeatCount % 5 == 0) {
                    controls.zoomBy(if (code == KeyEvent.KEYCODE_DPAD_UP) 1 else -1)
                }
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE ->
                if (event.repeatCount == 0) {
                    when {
                        mail.open -> mail.flip()
                        controls.selected == 0 -> controls.follow()
                        controls.selected != null -> mail.show(requireNotNull(controls.selected))
                        else -> menu()
                    }
                }
            KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ->
                if (event.repeatCount == 0) {
                    if (mail.open) mail.close() else menu()
                }
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> if (event.repeatCount == 0) back()
            else -> return super.onKeyDown(code, event)
        }
        refresh()
        return true
    }
}
