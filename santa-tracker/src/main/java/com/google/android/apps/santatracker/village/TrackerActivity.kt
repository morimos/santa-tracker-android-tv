/*
 * Copyright 2019. Google LLC
 * Licensed under the Apache License, Version 2.0. See LICENSE.
 * TV adaptation of tracker/ui/TrackerActivity with local data and D-pad controls.
 */
package com.google.android.apps.santatracker.village

import android.animation.ValueAnimator
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.OnBackPressedCallback
import com.google.android.apps.santatracker.tracker.GeoPoint
import com.google.android.apps.santatracker.tracker.JourneyCameraMode
import com.google.android.apps.santatracker.tracker.JourneyControls
import com.google.android.apps.santatracker.tracker.JourneyDataMode
import com.google.android.apps.santatracker.tracker.JourneyExplorer
import com.google.android.apps.santatracker.tracker.JourneyFacts
import com.google.android.apps.santatracker.tracker.JourneyForecast
import com.google.android.apps.santatracker.tracker.JourneyFrame
import com.google.android.apps.santatracker.tracker.JourneyJournal
import com.google.android.apps.santatracker.tracker.JourneyMailbox
import com.google.android.apps.santatracker.tracker.JourneyReview
import com.google.android.apps.santatracker.tracker.JourneySchedule
import com.google.android.apps.santatracker.tracker.JourneyTargets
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
    private val explorer = JourneyExplorer()
    private val targets by lazy { JourneyTargets(route) }
    private lateinit var mail: JourneyMailbox
    private val postcardPress = PostcardPress()
    private val mapPress by lazy {
        RemoteOkPress(screen, {
            resumed && !isFinishing && options == null && !picker.showing &&
                explorer.open && !mail.open && !journal.open && !facts.open &&
                (ending?.let { !it.automatic } ?: controls.exploring)
        }, { inspectMap(); refresh() }, ::zoomMenu)
    }
    private lateinit var journal: JourneyJournal
    private lateinit var facts: JourneyFacts
    private val review by lazy { JourneyReview(route, journal, mail, explorer, facts) }
    private var flightShown = false
    private var ending: Homecoming? = null
    private lateinit var picker: HomePicker
    private lateinit var forecast: JourneyForecast
    private val cameraSettings by lazy { getSharedPreferences("journey_camera", MODE_PRIVATE) }
    private val dataSettings by lazy { getSharedPreferences("journey_data", MODE_PRIVATE) }
    private val screenTimer by lazy { JourneyScreenTimer(window) }
    private var muted = true
    private var resumed = false
    private var options: AlertDialog? = null
    private var zoomUntil = 0L
    private var fromVillageMap = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val now = JourneyTime.now()
        val clock = VillageCountdown.at(now)
        val transition = savedInstanceState?.takeIf { it.containsKey("departure") }?.let {
            clock.restoreTracker(it.getLong("departure"), it.getLong("session") == JourneyTime.session,
                it.getBoolean("waiting"), it.containsKey("review"))
        }
        if (transition == TrackerRestore.EXIT) {
            finish()
            return
        }
        departure = clock.departure
        route = JourneyData.route(this)
        // Never carry the preflight camera into a newly started flight.
        val restored = savedInstanceState?.takeIf { transition == TrackerRestore.KEEP }
        controls = JourneyControls(
            restored?.getInt("stop", -1)?.takeIf { it >= 0 },
            restored?.getInt("zoom") ?: if (clock.waiting || JourneyTime.rate > 1) 0 else 2,
            waiting = clock.waiting
        )
        controls.dataMode = JourneyDataMode.fromSaved(dataSettings.getString("mode", null))
        controls.selectCamera(JourneyCameraMode.fromSaved(
            cameraSettings.getString("mode", null), cameraSettings.getBoolean("automatic", true)
        ))
        if (clock.flying) {
            val initial = VillageMapPosition.read(intent.extras, departure.epochSecond)
            // A recreated activity may already have returned to following the sleigh.
            if (restored?.containsKey("mapLat") == true && !restored.containsKey("review")) {
                explorer.show(GeoPoint(restored.getDouble("mapLat"), restored.getDouble("mapLng")))
                controls.explore(SystemClock.uptimeMillis(), restored.getInt("mapZoom"))
                fromVillageMap = initial != null && restored.getBoolean("inlineMap")
            } else if (savedInstanceState == null && initial != null) {
                explorer.show(initial.center)
                controls.explore(SystemClock.uptimeMillis(), initial.zoom)
                fromVillageMap = true
            }
        }
        muted = savedInstanceState?.getBoolean("muted") ?: intent.getBooleanExtra("muted", true)
        sound = TrackerSound(this, route)
        mail = JourneyMailbox(route, assets.open("tracker/postcards/index.tsv"))
        val frame = route.at(now.toEpochMilli() - departure.toEpochMilli())
        mail.update(frame)
        val countries = Tradition.read(assets.open("traditions/countries.txt")).map { it.id }.toSet()
        journal = JourneyJournal(route, countries)
        facts = JourneyFacts(route, countries)
        forecast = JourneyForecast(route)
        screen = TrackerView(this, route, controls, mail, journal, facts, departure, forecast)
        picker = HomePicker(this, route, screen.places, screen.map, departure) { city ->
            screen.selectHome(city)
            refresh()
        }
        // The home choice determines which messages exist before we restore a selection.
        screen.selectHome(forecast.find(picker.savedId()))
        // Leave ending unset on LAND so the first resumed tick starts the same timed
        // finale as a live arrival. A fresh visit from the clock has no deadline.
        if (clock.reviewAvailable && transition != TrackerRestore.LAND) {
            val saved = restored?.takeIf { it.containsKey("review") }
            ending = Homecoming(saved?.takeIf { it.containsKey("landing") }?.getLong("landing"))
            if (saved == null) review.start(frame)
            else {
                val center = if (saved.containsKey("mapLat"))
                    GeoPoint(saved.getDouble("mapLat"), saved.getDouble("mapLng")) else null
                review.restore(frame, saved.getInt("review"), saved.getInt("zoom"),
                    saved.getInt("journal"), center, saved.getInt("letter"), saved.getBoolean("flipped"),
                    saved.getString("fact"), saved.getString("journalKey"), saved.getBoolean("news"))
            }
        } else if (clock.flying && restored != null && !restored.containsKey("review")) {
            if (restored.containsKey("journalKey") || restored.getInt("journal") > 0) {
                journal.show(frame, restored.getInt("journal"), key = restored.getString("journalKey"),
                    readingNews = restored.getBoolean("news"))
            }
            if (restored.getBoolean("reading")) mail.show(restored.getInt("letter"), restored.getBoolean("flipped"))
            facts.update(frame, SystemClock.uptimeMillis(), allowPreview = false)
            if (restored.containsKey("fact")) facts.show(restored.getString("fact"))
        }
        if (facts.open && facts.selected == restored?.getString("fact")) {
            screen.factPanel.scroll = restored?.getInt("factScroll") ?: 0
        }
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
            val now = JourneyTime.now()
            val elapsed = now.toEpochMilli() - departure.toEpochMilli()
            screenTimer.visible(ending == null && elapsed in 0L until JourneySchedule.DURATION_MS)
            if (ending != null || elapsed >= JourneySchedule.DURATION_MS) {
                renderReview(now)
                return
            }
            if (elapsed < 0 && !controls.waiting) {
                finish()
                options?.dismiss()
                picker.dismiss()
                return
            }
            if (elapsed >= 0) controls.takeOff()
            val visible = hasWindowFocus() && options == null && !picker.showing
            val frame = route.at(elapsed)
            mail.update(frame)
            journal.update(frame)
            val uptime = SystemClock.uptimeMillis()
            if (!visible) postcardPress.cancel()
            else if (postcardPress.tick(uptime, mail)) controls.cancelOrbit()
            val greet = controls.updateOrbit(uptime, visible)
            val mapActive = visible && !mail.open && !journal.open && !facts.open
            controls.updateIdle(uptime, mapActive)
            // The first onResume can precede window focus. After that, consume hidden
            // arrivals too so coming back never replays a queue of country cards.
            if (visible) flightShown = true
            if (flightShown) facts.update(frame, uptime, allowPreview = mapActive &&
                controls.canOrbit && !controls.orbiting && JourneyTime.rate == 1)
            if (!controls.exploring && explorer.open) {
                explorer.close()
                fromVillageMap = false
            }
            screen.returnToVillageMap = fromVillageMap
            if (visible) screen.display(frame, muted, elapsed, explorer.center, nearby(frame))
            sound.sync(visible && JourneyTime.rate == 1, muted, frame, elapsed, manualGreeting = greet)
            // Before the finale the overview is still. Wake for each second or zoom,
            // then draw at flight cadence and schedule the last tick at takeoff.
            val delay = when {
                !visible -> 250L
                elapsed < -LAUNCH_WINDOW_MS && uptime >= zoomUntil -> 1_000L - Math.floorMod(elapsed, 1_000L)
                elapsed < 0L -> minOf(33L, -elapsed)
                else -> 33L
            }
            screen.postDelayed(this, delay)
        }
    }

    private fun renderReview(now: Instant) {
        val time = SystemClock.elapsedRealtime()
        val frame = route.at(JourneySchedule.DURATION_MS)
        val finale = ending ?: Homecoming(time).also {
            mapPress.cancel()
            postcardPress.cancel()
            ending = it
            sound.sync(false, muted, null, 0L)
            controls.cancelOrbit()
            controls.cancelReturn()
            review.start(frame)
            options?.dismiss()
            picker.dismiss()
        }
        if (finale.shouldClose(VillageCountdown.at(now), departure, time)) {
            finish()
            options?.dismiss()
            return
        }
        val visible = hasWindowFocus() && options == null
        val progress = finale.progress(time, JourneyTime.rate == 1 && ValueAnimator.areAnimatorsEnabled())
        if (visible) screen.displayReview(frame, review, finale.automatic, progress,
            explorer.center, nearby(frame), now)
        // Check the season even behind dialogs. Allow time for the atlas and thumbnails to load.
        val delay = when {
            !visible -> 250L
            progress < 1f || mail.open || journal.open -> 33L
            else -> 200L
        }
        screen.postDelayed(tick, delay)
    }

    private fun refresh() {
        if (!::screen.isInitialized) return
        screen.removeCallbacks(tick)
        if (resumed && !isFinishing) tick.run() else {
            controls.updateIdle(SystemClock.uptimeMillis(), false)
            sound.sync(false, muted, null, 0L)
        }
    }

    override fun onResume() { super.onResume(); resumed = true; refresh() }
    override fun onUserInteraction() {
        super.onUserInteraction()
        screenTimer.interact()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus && ::screen.isInitialized) mapPress.cancel()
        refresh()
    }
    override fun onPause() {
        if (::screen.isInitialized) mapPress.cancel()
        postcardPress.cancel()
        resumed = false
        screenTimer.visible(false)
        if (::controls.isInitialized) controls.cancelOrbit()
        refresh()
        super.onPause()
    }

    override fun onDestroy() {
        screenTimer.close()
        options?.dismiss()
        if (::picker.isInitialized) picker.dismiss()
        if (::sound.isInitialized) sound.close()
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (::controls.isInitialized) {
            outState.putBoolean("waiting", controls.waiting)
            outState.putBoolean("inlineMap", fromVillageMap)
            outState.putLong("departure", departure.epochSecond)
            outState.putLong("session", JourneyTime.session)
            outState.putInt("stop", controls.selected ?: -1)
            ending?.let { finale ->
                outState.putInt("review", review.focus)
                finale.startedAt?.let { outState.putLong("landing", it) }
            }
            outState.putInt("zoom", if (ending != null) review.zoom else controls.baseZoom)
            explorer.center?.takeIf { ending != null || controls.exploring }?.let {
                outState.putDouble("mapLat", it.lat)
                outState.putDouble("mapLng", it.lng)
                outState.putInt("mapZoom", controls.zoom)
            }
            outState.putBoolean("muted", muted)
            outState.putInt("journal", journal.selected)
            journal.entry?.let { outState.putString("journalKey", it.key) }
            outState.putBoolean("news", journal.newsOpen)
            outState.putBoolean("reading", mail.open)
            outState.putInt("letter", if (mail.open) mail.selected else 0)
            outState.putBoolean("flipped", mail.flipped)
            if (facts.open) {
                outState.putString("fact", facts.selected.orEmpty())
                outState.putInt("factScroll", screen.factPanel.scroll)
            }
        }
        super.onSaveInstanceState(outState)
    }

    private fun back() {
        mapPress.cancel()
        postcardPress.cancel()
        when {
            ending != null -> if (!review.back()) return finish()
            facts.open -> facts.close()
            journal.newsOpen -> journal.closeNews()
            controls.orbiting -> controls.cancelOrbit()
            mail.open -> {
                mail.close()
                if (controls.exploring || controls.selected != null) controls.interact(SystemClock.uptimeMillis())
            }
            journal.open -> {
                journal.close()
                controls.follow()
            }
            fromVillageMap && controls.exploring -> {
                explorer.center?.let {
                    val position = VillageMapPosition(it, controls.zoom)
                    setResult(RESULT_OK, Intent().putExtra(VillageMapPosition.KEY, position.bundle(departure.epochSecond)))
                }
                return finish()
            }
            !controls.follow() -> return finish()
        }
        refresh()
    }

    private fun menu() {
        if (options != null || picker.showing || isFinishing) return
        controls.cancelOrbit()
        controls.cancelReturn()
        if (controls.exploring) return zoomMenu()
        mail.update(route.at(elapsed()))
        val items = mutableListOf<Pair<String, () -> Unit>>()
        fun item(title: String, action: () -> Unit) { items.add(title to action) }
        if (!controls.waiting) {
            item(ui["postcard_mailbox_label"] + "  ·  " + mail.count) { mail.show(controls.selected ?: 0) }
        }
        item(ui["home_location"]) {
            picker.show(forecast.suggest(ZoneId.systemDefault(), departure), screen.homeIndex)
        }
        screen.homeIndex?.let { city ->
            if (mail.delivered(city)) {
                val type = ui[if (mail.picture(city) == null) "home_note" else "home_postcard"]
                item(type + "  ·  " + screen.places.name(route.stops[city])) { mail.show(city) }
            }
        }
        if (!controls.waiting) {
            item(ui["journey_journal"]) { journal.show(route.at(elapsed()), controls.selected) }
            item(ui["tracker_world_facts"] + "  ·  ${facts.count}/${facts.total}") {
                screen.factPanel.scroll = 0
                facts.show()
            }
            item(ui["journey_explore"]) {
                explorer.start(route, controls.selected, route.at(elapsed()))
                controls.explore(SystemClock.uptimeMillis(), screen.zoomLevel)
            }
            if (controls.canOrbit && JourneyTime.rate == 1) {
                item(ui["journey_orbit"]) { controls.requestOrbit() }
            }
            item(ui["tracker_track"]) { controls.follow() }
        }
        item(ui["journey_data"] + " · " + dataLabel(controls.dataMode), ::dataMenu)
        if (!controls.waiting) {
            item(cameraLabel(), ::cameraMenu)
        }
        item(ui[if (muted) "unmute_sound" else "mute_sound"]) { muted = !muted }
        item(ui["gotovillage"]) { finish() }
        choose(ui["santatracker"], items.map { it.first }) { items[it].second() }
    }

    private fun cameraLabel() = ui["journey_camera"] + " · " + ui["journey_camera_" + controls.cameraMode.id]

    private fun dataLabel(mode: JourneyDataMode) =
        ui[if (mode == JourneyDataMode.CHRONICLE) "journey_chronicle" else "journey_data_" + mode.id]

    private fun dataMenu() {
        val modes = JourneyDataMode.entries
        val current = controls.dataMode.ordinal
        val labels = modes.map(::dataLabel).toTypedArray()
        val dialog = AlertDialog.Builder(this).setTitle(ui["journey_data"])
            .setSingleChoiceItems(labels, current) { picker, index ->
                if (!isFinishing && ending == null) {
                    controls.dataMode = modes[index]
                    dataSettings.edit().putString("mode", controls.dataMode.id).apply()
                }
                picker.dismiss()
            }
            .setNegativeButton(ui["back"], null).create()
        showOptions(dialog, current)
    }

    private fun cameraMenu() {
        val modes = JourneyCameraMode.entries
        val labels = modes.map { ui["journey_camera_" + it.id] }.toTypedArray()
        val current = controls.cameraMode.ordinal
        val dialog = AlertDialog.Builder(this).setTitle(ui["journey_camera"])
            .setSingleChoiceItems(labels, current) { picker, index ->
                if (!isFinishing) {
                    val mode = modes[index]
                    controls.selectCamera(mode, screen.zoomLevel)
                    cameraSettings.edit().putString("mode", mode.id).apply()
                }
                picker.dismiss()
            }
            .setNegativeButton(ui["back"], null).create()
        showOptions(dialog, current)
    }

    private fun showOptions(dialog: AlertDialog, initial: Int? = null) {
        options = dialog
        // A dialog dispatches remote events through its own window.
        dialog.setOnKeyListener { _, _, event ->
            if (event.action == KeyEvent.ACTION_DOWN) screenTimer.interact()
            false
        }
        dialog.setOnDismissListener {
            // A choice may already have opened arrival details or the camera menu.
            if (options === dialog) {
                options = null
                if (ending == null && controls.exploring) controls.interact(SystemClock.uptimeMillis())
                refresh()
            }
        }
        dialog.show()
        if (initial != null) {
            dialog.listView.requestFocus()
            dialog.listView.setSelection(initial)
        }
    }

    private fun choose(title: String, labels: List<String>, initial: Int = 0, select: (Int) -> Unit) {
        val dialog = AlertDialog.Builder(this).setTitle(title)
            .setItems(labels.toTypedArray()) { _, i -> if (!isFinishing) select(i) }
            .setNegativeButton(ui["back"], null).create()
        showOptions(dialog, initial)
    }

    private fun zoomMenu() {
        val levels = (1..5).map { ui["box_zoom"] + "  ·  $it / 5" }
        if (ending != null) {
            choose(ui["journey_explore"], levels + ui["journey_review"], review.zoom) {
                if (it in levels.indices) review.zoomBy(it - review.zoom) else review.back()
            }
            return
        }
        choose(ui["journey_explore"], levels + cameraLabel() + ui["journey_return"], controls.zoom) {
            when (it) {
                in levels.indices -> controls.zoomBy(it - controls.zoom)
                levels.size -> cameraMenu()
                else -> controls.follow()
            }
        }
    }

    private fun nearby(frame: JourneyFrame) =
        explorer.center?.let {
            if (ending != null) targets.nearby(it, review.zoom, frame, review = true)
            else targets.nearby(it, controls.zoom, frame)
        }.orEmpty()

    private fun inspectMap() {
        if (ending == null) controls.interact(SystemClock.uptimeMillis())
        val cities = nearby(route.at(elapsed()))
        when (cities.size) {
            0 -> zoomMenu()
            1 -> inspectCity(cities.first())
            else -> {
                val names = cities.map {
                    val stop = route.stops[it]
                    screen.places.name(stop) + "  ·  " + screen.places.country(stop)
                }
                choose(ui["home_choose"], names) { inspectCity(cities[it]) }
            }
        }
    }

    private fun inspectCity(index: Int) {
        // The sleigh may have landed while the picker was open. Never open fallback mail.
        val frame = route.at(elapsed())
        mail.update(frame)
        if (mail.delivered(index)) {
            mail.show(index)
        } else if (index == frame.stopIndex) {
            val stop = route.stops[index]
            val arrival = departure.plusMillis(stop.arrival)
            showOptions(AlertDialog.Builder(this).setTitle(screen.places.name(stop))
                .setMessage(screen.places.country(stop) + "\n" + ui["tracker_arrival"] + "  ·  " +
                    screen.places.clock(stop, arrival))
                .setPositiveButton(ui["back"], null).create())
        }
    }

    private fun finishPostcardPress(event: KeyEvent) {
        val time = elapsed()
        if (event.isCanceled || !resumed || !hasWindowFocus() || isFinishing ||
            time !in 0L until JourneySchedule.DURATION_MS) {
            postcardPress.cancel()
            return
        }
        mail.update(route.at(time))
        when (postcardPress.finish(event.eventTime, mail, event.isLongPress)) {
            PostcardPress.Action.MENU -> menu()
            PostcardPress.Action.OPENED -> controls.cancelOrbit()
            PostcardPress.Action.NONE -> Unit
        }
        refresh()
    }

    override fun onKeyUp(code: Int, event: KeyEvent): Boolean {
        if (::screen.isInitialized && mapPress.release(event)) return true
        if (!postcardPress.matches(code, event.deviceId)) return super.onKeyUp(code, event)
        finishPostcardPress(event)
        return true
    }

    override fun onKeyDown(code: Int, event: KeyEvent): Boolean {
        if (!::screen.isInitialized || isFinishing) return super.onKeyDown(code, event)
        if (mapPress.repeat(event)) return true
        mapPress.cancel()
        if (postcardPress.matches(code, event.deviceId) && event.repeatCount > 0) {
            if (event.isLongPress) finishPostcardPress(event)
            return true
        }
        postcardPress.cancel()
        if (facts.open) {
            val first = event.repeatCount == 0
            when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> if (event.repeatCount % 4 == 0) {
                    val previous = facts.selected
                    val step = if (code == KeyEvent.KEYCODE_DPAD_LEFT) -1 else 1
                    if (ending == null) facts.step(step) else review.move(step, 0)
                    if (facts.selected != previous) screen.factPanel.scroll = 0
                }
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> if (event.repeatCount % 3 == 0) {
                    screen.factPanel.move(if (code == KeyEvent.KEYCODE_DPAD_UP) -3 else 3)
                }
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_MENU,
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                    if (first) back()
                    return true
                }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE -> return true
                else -> return super.onKeyDown(code, event)
            }
            refresh()
            return true
        }
        ending?.let { return reviewKey(it, code, event) }
        // Mail keeps its normal flip and carousel controls in both browsing modes.
        if (controls.exploring && !mail.open) {
            val dx = when (code) { KeyEvent.KEYCODE_DPAD_LEFT -> -1; KeyEvent.KEYCODE_DPAD_RIGHT -> 1; else -> 0 }
            val dy = when (code) { KeyEvent.KEYCODE_DPAD_UP -> -1; KeyEvent.KEYCODE_DPAD_DOWN -> 1; else -> 0 }
            if (dx != 0 || dy != 0) {
                controls.interact(SystemClock.uptimeMillis())
                explorer.move(dx, dy, event.repeatCount, controls.zoom)
                refresh()
                return true
            }
        }
        if (journal.open && !mail.open) {
            val rows = when (code) {
                KeyEvent.KEYCODE_DPAD_UP -> -1
                KeyEvent.KEYCODE_DPAD_DOWN -> 1
                KeyEvent.KEYCODE_DPAD_LEFT -> -10
                KeyEvent.KEYCODE_DPAD_RIGHT -> 10
                else -> 0
            }
            if (rows != 0) {
                if (event.repeatCount % 4 == 0) journal.move(rows)
                refresh()
                return true
            }
        }
        when (code) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (controls.waiting) return true
                if (!mail.open) controls.interact(SystemClock.uptimeMillis(), screen.zoomLevel)
                if (event.repeatCount % 4 == 0) {
                    val direction = if (code == KeyEvent.KEYCODE_DPAD_LEFT) -1 else 1
                    if (mail.open) mail.step(direction) else controls.browse(route.at(elapsed()), direction)
                }
            }
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (!mail.open) controls.interact(SystemClock.uptimeMillis(), screen.zoomLevel)
                if (!mail.open && event.repeatCount % 5 == 0) {
                    if (controls.waiting) zoomUntil = SystemClock.uptimeMillis() + 1_000L
                    controls.zoomBy(if (code == KeyEvent.KEYCODE_DPAD_UP) 1 else -1)
                }
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE ->
                if (event.repeatCount == 0) {
                    when {
                        mail.open -> mail.flip()
                        controls.exploring -> {
                            controls.interact(SystemClock.uptimeMillis())
                            mapPress.begin(event)
                        }
                        journal.open -> {
                            // Sample all unlocks together, including arrivals between two frames.
                            val frame = route.at(elapsed())
                            mail.update(frame)
                            journal.update(frame)
                            facts.update(frame, SystemClock.uptimeMillis(), allowPreview = false)
                            journal.confirm(mail, facts)
                            if (facts.open) screen.factPanel.scroll = 0
                        }
                        controls.selected == 0 -> controls.follow()
                        controls.selected != null -> mail.show(requireNotNull(controls.selected))
                        else -> {
                            val stop = screen.previewStop
                            if (stop != null && controls.canOrbit && JourneyTime.rate == 1) {
                                postcardPress.begin(code, event.deviceId, event.downTime, stop)
                            } else menu()
                        }
                    }
                }
            KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ->
                if (event.repeatCount == 0) {
                    if (mail.open || journal.open) back() else menu()
                }
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> if (event.repeatCount == 0) back()
            else -> return super.onKeyDown(code, event)
        }
        refresh()
        return true
    }

    private fun reviewKey(finale: Homecoming, code: Int, event: KeyEvent): Boolean {
        val repeat = event.repeatCount
        when (code) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (finale.automatic) return true
                val dx = when (code) { KeyEvent.KEYCODE_DPAD_LEFT -> -1; KeyEvent.KEYCODE_DPAD_RIGHT -> 1; else -> 0 }
                val dy = when (code) { KeyEvent.KEYCODE_DPAD_UP -> -1; KeyEvent.KEYCODE_DPAD_DOWN -> 1; else -> 0 }
                review.move(dx, dy, repeat)
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE -> if (repeat == 0) {
                if (finale.automatic) finale.stay() else if (!review.confirm()) mapPress.begin(event)
                else if (facts.open) screen.factPanel.scroll = 0
            }
            KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ->
                if (repeat == 0) {
                    if (mail.open || journal.open) review.back() else if (explorer.open) zoomMenu()
                }
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> if (repeat == 0) back()
            else -> return super.onKeyDown(code, event)
        }
        refresh()
        return true
    }
}
