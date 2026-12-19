/*
 * Copyright 2019. Google LLC
 * Licensed under the Apache License, Version 2.0. See LICENSE.
 * TV adaptation of tracker/ui/TrackerActivity with local data and D-pad controls.
 */
package com.google.android.apps.santatracker.village

import android.app.AlertDialog
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.OnBackPressedCallback
import com.google.android.apps.santatracker.tracker.JourneyControls
import com.google.android.apps.santatracker.tracker.JourneySchedule
import com.google.android.apps.santatracker.tracker.SantaRoute
import com.google.android.apps.santatracker.tracker.TrackerSound
import java.time.Instant

class TrackerActivity : VillageScreen() {
    private lateinit var screen: TrackerView
    private lateinit var sound: TrackerSound
    private lateinit var route: SantaRoute
    private lateinit var departure: Instant
    private lateinit var controls: JourneyControls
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
        muted = savedInstanceState?.getBoolean("muted") ?: intent.getBooleanExtra("muted", true)
        sound = TrackerSound(this)
        screen = TrackerView(this, route, controls)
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
                options?.dismiss()
                finish()
                return
            }
            val visible = hasWindowFocus() && options == null
            val frame = route.at(elapsed)
            if (visible) screen.display(frame, muted)
            sound.sync(visible && JourneyTime.rate == 1, muted, frame.visiting)
            screen.postDelayed(this, if (visible) 33L else 250L)
        }
    }

    private fun refresh() {
        if (!::screen.isInitialized) return
        screen.removeCallbacks(tick)
        if (resumed && !isFinishing) tick.run() else sound.sync(false, muted, false)
    }

    override fun onResume() { super.onResume(); resumed = true; refresh() }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); refresh() }
    override fun onPause() { resumed = false; refresh(); super.onPause() }

    override fun onDestroy() {
        options?.dismiss()
        if (::sound.isInitialized) sound.close()
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (::controls.isInitialized) {
            outState.putInt("stop", controls.selected ?: -1)
            outState.putInt("zoom", controls.zoom)
            outState.putBoolean("panel", controls.panel)
            outState.putBoolean("muted", muted)
        }
        super.onSaveInstanceState(outState)
    }

    private fun back() {
        if (controls.follow()) refresh() else finish()
    }

    private fun menu() {
        if (options != null || isFinishing) return
        val items = listOf(
            ui["tracker_track"],
            ui["journey_data"] + " · " + ui[if (controls.panel) "off" else "on"],
            ui[if (muted) "unmute_sound" else "mute_sound"],
            ui["gotovillage"]
        )
        options = AlertDialog.Builder(this).setTitle(ui["santatracker"])
            .setItems(items.toTypedArray()) { _, i ->
                when (i) {
                    0 -> controls.follow()
                    1 -> controls.panel = !controls.panel
                    2 -> muted = !muted
                    3 -> finish()
                }
            }.setNegativeButton(ui["back"], null)
            .setOnDismissListener { options = null; refresh() }.create()
        options?.show()
    }

    override fun onKeyDown(code: Int, event: KeyEvent): Boolean {
        if (!::screen.isInitialized || isFinishing) return super.onKeyDown(code, event)
        when (code) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (event.repeatCount % 4 == 0) controls.browse(route.at(elapsed()),
                    if (code == KeyEvent.KEYCODE_DPAD_LEFT) -1 else 1)
            }
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (event.repeatCount % 5 == 0) controls.zoomBy(if (code == KeyEvent.KEYCODE_DPAD_UP) 1 else -1)
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE ->
                if (event.repeatCount == 0 && !controls.follow()) menu()
            KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ->
                if (event.repeatCount == 0) menu()
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> if (event.repeatCount == 0) back()
            else -> return super.onKeyDown(code, event)
        }
        refresh()
        return true
    }
}
