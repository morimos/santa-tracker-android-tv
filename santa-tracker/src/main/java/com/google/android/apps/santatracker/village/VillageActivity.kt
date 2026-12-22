/* Licensed under Apache-2.0.
 * Native TV adaptation of Google Santa Tracker Web, Copyright 2020 Google LLC.
 * Original sources, modifications and credits are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.animation.ValueAnimator
import android.app.ActivityOptions
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.KeyEvent
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts

class VillageActivity : VillageScreen() {
    private lateinit var village:DorfView
    private lateinit var audio:DorfAudio
    private val model=VillageModel()
    private val journey = VillageJourneyNav()
    private val mapFullscreen = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) {
            journey.sync(VillageCountdown.at(JourneyTime.now()))
            restoreMap(it.data?.extras)
        }
    }
    private var preview: VillageJourneyView? = null
    private var menuView: VillageMenu? = null
    private var leaderboard: RecordGallery? = null
    // Both entry points share the last board, never a reset selection.
    private var recordPage = 0
    private var family: FamilyGuideView? = null
    private var letter: VillageLetter? = null
    private var foreground=false
    private var curtain: VillageCurtain? = null
    private var launched = false
    internal val openingGame get() = curtain != null || launched

    private fun cancelCurtain() {
        curtain?.dismiss()
        curtain = null
    }

    private var entry = JourneyEntry()
    private var journeyOffer: AlertDialog? = null
    private val picks by lazy { getSharedPreferences("village-picks", MODE_PRIVATE) }
    private lateinit var recommendations: VillageRecommendations
    private var calendarDay: java.time.LocalDate? = null
    private var calendarSession = Long.MIN_VALUE
    private var previewPlayed: String? = null

    private fun updateCalendar(now: java.time.Instant, state: Bundle? = null) {
        val today = now.atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        val session = JourneyTime.session
        if (today == calendarDay && calendarSession == session) return
        val date = today.toString()
        // The simulated day may match the real one. Keep its Play state local to that preview.
        if (calendarSession != session) {
            calendarSession = session
            val saved = state?.takeIf { it.getLong("calendarSession") == session }
            previewPlayed = saved?.getString("previewPlayed")
            val recent = saved?.getStringArray("recent").orEmpty().map { Stop.valueOf(it) }
            val play = saved?.takeIf { it.getString("day") == date }?.getString("play")?.let(Stop::valueOf)
            recommendations = VillageRecommendations(recent = recent, initialPlay = play)
        }
        calendarDay = today
        val played = if (JourneyTime.preview) previewPlayed else picks.getString("played", null)
        recommendations.update(today, played == date)
        village.suggestions(recommendations.featured, recommendations.play)
    }

    private val clockTick = object : Runnable {
        override fun run() {
            val now = JourneyTime.now()
            updateCalendar(now)
            val clock = VillageCountdown.at(now)
            syncJourney(clock)
            village.showCountdown(clock)
            menuView?.syncHeader()
            if (journeyOffer != null && !entry.offers(clock, JourneyTime.session)) dismissJourneyOffer()
            val interactive = foreground && !openingGame && hasWindowFocus() && !village.lab &&
                menuView == null && family == null && leaderboard == null && journeyOffer == null && !isFinishing
            when (entry.step(now, JourneyTime.session, interactive)) {
                JourneyEntry.Action.OPEN -> openJourney(clock)
                JourneyEntry.Action.OFFER -> offerJourney()
                JourneyEntry.Action.NONE -> Unit
            }
            village.postDelayed(this, 1_000L - Math.floorMod(now.toEpochMilli(), 1_000L))
        }
    }

    override fun onStart() {
        super.onStart()
        entry.resumed(JourneyTime.now())
        menuView?.cover(family != null || leaderboard != null)
        clockTick.run()
    }

    override fun onStop() {
        cancelCurtain()
        entry.covered(JourneyTime.now(), JourneyTime.session)
        village.removeCallbacks(clockTick)
        menuView?.cover(true)
        super.onStop()
    }

    private fun offerJourney() {
        val offer = AlertDialog.Builder(this)
            .setTitle(ui["voyage"]).setMessage(ui["journey_label"])
            .setPositiveButton(ui["tracker_track"]) { source, _ ->
                val clock = VillageCountdown.at(JourneyTime.now())
                if (source === journeyOffer && foreground && !isFinishing &&
                    entry.offers(clock, JourneyTime.session)) openJourney(clock)
            }
            .setNegativeButton(ui["village"], null).create()
        journeyOffer = offer
        offer.setOnDismissListener {
            if (journeyOffer === it) {
                journeyOffer = null
                // Choosing the village or pressing Back counts as a decision too.
                entry.answer(VillageCountdown.at(JourneyTime.now()), JourneyTime.session)
            }
        }
        offer.show()
    }

    private fun dismissJourneyOffer() {
        val old = journeyOffer
        journeyOffer = null
        old?.dismiss()
    }

    private fun restoreMap(state: Bundle?) {
        val view = VillageMapPosition.read(state, journey.departure) ?: return
        journey.explore(view.center, view.zoom, SystemClock.uptimeMillis())
    }

    private fun openJourney(clock: VillageCountdown) {
        launched = true
        entry.mark(clock, JourneyTime.session)
        val tracker = Intent(this, TrackerActivity::class.java).putExtra("muted", audio.muted)
        val center = journey.center
        // Release the small map before TrackerActivity builds the full-screen map.
        releasePreview()
        village.trimForTracker()
        if (center != null && clock.flying && clock.departure.epochSecond == journey.departure) {
            val position = VillageMapPosition(center, journey.zoom)
            tracker.putExtra(VillageMapPosition.KEY, position.bundle(journey.departure))
            // If Fullscreen resumes following the sleigh, discard the previous free view.
            journey.leaveSelection()
            mapFullscreen.launch(tracker)
        } else startActivity(tracker)
    }

    private fun showDeparture() = openJourney(VillageCountdown.at(JourneyTime.now()))

    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        savedInstanceState?.let {
            entry = JourneyEntry(it.getString("handledJourney"), it.getString("pendingJourney"))
            model.column=it.getInt("column",1)
            model.playroomInner=it.getInt("playroomInner",1).coerceIn(1,2)
            model.page=it.getInt("page")
            model.select(Stop.valueOf(it.getString("focus") ?: "PLAY"))
            journey.restore(model.focus, VillageCountdown.at(JourneyTime.now()),
                it.getLong("inlineDeparture"), it.getBoolean("inlineMailbox"), it.getInt("inlinePicture"),
                it.getInt("inlineStop"), SystemClock.uptimeMillis(), it.getBoolean("inlineExplore"))
            restoreMap(it)
            if (journey.open && !journey.waiting && it.containsKey("inlineLetter")) {
                letter = VillageLetter(it.getInt("inlineLetter"), it.getBoolean("inlineFlipped"))
            }
        }
        audio=DorfAudio(this)
        village=DorfView(this,model,audio,::activate)
        val stage=FrameLayout(this)
        stage.setBackgroundColor(Color.BLACK)
        val area=windowManager.currentWindowMetrics.bounds
        val w=minOf(area.width(),area.height()*VW/VH)
        stage.addView(village, FrameLayout.LayoutParams(w,w*VH/VW,Gravity.CENTER))
        updateCalendar(JourneyTime.now(), savedInstanceState)
        setContentView(stage)
        village.choose(model.focus,false)
        savedInstanceState?.getBundle("menu")?.let(::openMenu)
        savedInstanceState?.getBundle("family")?.let(::showFamily)
        recordPage = savedInstanceState?.getInt("recordPage") ?: 0
        savedInstanceState?.getInt("records", -1)?.takeIf { it >= 0 }?.let(::showRecords)
        onBackPressedDispatcher.addCallback(this,object:OnBackPressedCallback(true){
            override fun handleOnBackPressed() {
                if (openingGame) {
                    if (!launched) cancelCurtain()
                    return
                }
                audio.cancelFocusSound()
                if (leaderboard != null) backRecords()
                else if (family != null) closeFamily()
                else if (menuView != null) closeMenu()
                else if (journey.open) {
                    if (preview?.closeLetter() != true && !journey.leaveSelection()) leaveJourney()
                } else if(village.lab) village.exitLab()
                else model.back()?.let { village.choose(it) } ?: finish()
            }
        })
    }

    override fun onSaveInstanceState(outState:Bundle) {
        outState.putString("day", calendarDay.toString())
        outState.putString("play", recommendations.play.name)
        outState.putStringArray("recent", recommendations.recent.map { it.name }.toTypedArray())
        outState.putLong("calendarSession", calendarSession)
        outState.putString("previewPlayed", previewPlayed)
        outState.putString("handledJourney", entry.handled)
        outState.putString("pendingJourney", entry.pending)
        menuView?.let { outState.putBundle("menu", it.save()) }
        outState.putInt("recordPage", recordPage)
        leaderboard?.let { outState.putInt("records", it.pageIndex) }
        family?.let { outState.putBundle("family", it.save()) }
        outState.putString("focus",model.focus.name)
        outState.putInt("page",model.page)
        outState.putInt("column",model.column)
        outState.putInt("playroomInner",model.playroomInner)
        outState.putLong("inlineDeparture", journey.departure)
        outState.putBoolean("inlineMailbox", journey.mailboxFocused)
        outState.putBoolean("inlineExplore", journey.exploreFocused)
        journey.center?.let {
            outState.putBundle(VillageMapPosition.KEY, VillageMapPosition(it, journey.zoom).bundle(journey.departure))
        }
        outState.putInt("inlinePicture", journey.lastPicture)
        journey.selectedIndex?.let { outState.putInt("inlineStop", it) }
        (preview?.letter ?: letter)?.let {
            outState.putInt("inlineLetter", it.stop)
            outState.putBoolean("inlineFlipped", it.flipped)
        }
        super.onSaveInstanceState(outState)
    }
    override fun onResume() {
        super.onResume()
        launched = false
        leaderboard?.refresh()
        cancelCurtain()
        foreground = true
        refresh()
    }

    override fun onPause() {
        foreground = false
        if (!launched) cancelCurtain()
        refresh()
        super.onPause()
    }
    override fun onDestroy() {
        dismissJourneyOffer()
        releasePreview()
        audio.close()
        super.onDestroy()
    }
    override fun onWindowFocusChanged(hasFocus:Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus && !launched) cancelCurtain()
        refresh()
    }
    private fun refresh() {
        if(!::village.isInitialized)return
        val show=foreground && hasWindowFocus()
        if (journey.open) journey.sync(VillageCountdown.at(JourneyTime.now()))
        if (!journey.open || !foreground || (!show && preview?.showingDialog != true)) releasePreview()
        if (!journey.open) letter = null
        val covered = menuView != null || family != null || leaderboard != null
        village.playing(show && !journey.open && !covered)
        village.showOverlay(journey.open, covered)
        if (show && journey.open && preview == null) {
            journey.interact(SystemClock.uptimeMillis())
            val surface = VillageJourneyView(this, journey, letter) {
                val clock = VillageCountdown.at(JourneyTime.now())
                syncJourney(clock)
                if (journey.center != null) openJourney(clock)
            }
            letter = null
            preview = surface
            (village.parent as FrameLayout).addView(surface, FrameLayout.LayoutParams(village.layoutParams).apply {
                gravity = Gravity.CENTER
            })
            surface.requestFocus()
        }
        audio.visible(show)
    }

    private fun releasePreview() {
        val surface = preview ?: return
        letter = surface.letter
        preview = null
        (surface.parent as? FrameLayout)?.removeView(surface)
    }

    private fun syncJourney(clock: VillageCountdown) {
        if (!journey.open) return
        journey.sync(clock)
        if (!journey.open) refresh()
    }

    private fun leaveJourney() {
        journey.close()
        refresh()
    }

    override fun onKeyDown(code:Int,event:KeyEvent):Boolean {
        if (openingGame && (KeyEvent.isGamepadButton(code) || code in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_CENTER ||
            code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER ||
            code == KeyEvent.KEYCODE_MENU || code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)) return true
        village.stopPreview()
        val way=when(code) {
            KeyEvent.KEYCODE_DPAD_LEFT -> Way.LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> Way.RIGHT
            KeyEvent.KEYCODE_DPAD_UP -> Way.UP
            KeyEvent.KEYCODE_DPAD_DOWN -> Way.DOWN
            else -> null
        }
        leaderboard?.let { gallery ->
            when {
                way != null -> if (event.repeatCount % 4 == 0 && gallery.move(way)) audio.focus(gallery.selected)
                code == KeyEvent.KEYCODE_BUTTON_B || code == KeyEvent.KEYCODE_ESCAPE -> Unit
                code == KeyEvent.KEYCODE_MENU || code == KeyEvent.KEYCODE_BUTTON_START ->
                    if (event.repeatCount == 0) backRecords()
                code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_BUTTON_A ||
                    code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER ||
                    code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ->
                    if (event.repeatCount == 0) gallery.confirm(::activate)
                else -> return super.onKeyDown(code, event)
            }
            return true
        }
        family?.let { guide ->
            when {
                way != null -> if (event.repeatCount % 4 == 0 && guide.move(way)) audio.focus(guide.selected)
                code == KeyEvent.KEYCODE_BUTTON_B || code == KeyEvent.KEYCODE_ESCAPE -> Unit
                code == KeyEvent.KEYCODE_MENU || code == KeyEvent.KEYCODE_BUTTON_START ->
                    if (event.repeatCount == 0) closeFamily()
                code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_BUTTON_A ||
                    code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER ||
                    code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> if (event.repeatCount == 0) {
                        val target = guide.selected
                        if (target != null) activate(target) else {
                            audio.click()
                            menuMessage(ui["help"], ui("guide", ui["buildandbolt-player-two-label"]), ui["read_ok"])
                        }
                    }
                else -> return super.onKeyDown(code, event)
            }
            return true
        }
        if (way!=null) {
            if (journey.open) {
                // A held vertical key must not skip the preview actions on the way in or out.
                val horizontal = way == Way.LEFT || way == Way.RIGHT
                if (event.repeatCount == 0 || preview?.exploring == true || (horizontal && event.repeatCount % 4 == 0)) {
                    preview?.move(way, event.repeatCount)
                    if (!journey.open) refresh()
                }
            } else if(village.lab) {
                village.labStep(if(way==Way.UP||way==Way.LEFT) -.08f else .08f)
            } else if (way == Way.UP && event.repeatCount == 0 &&
                journey.enter(model.focus, VillageCountdown.at(JourneyTime.now()))) {
                audio.click()
                refresh()
            } else if(event.repeatCount==0 || event.repeatCount%4==0) {
                val k=model.move(way, recommendations.featured != null)
                if (k != model.focus) {
                    audio.focus(k)
                    village.choose(k)
                }
            }
            return true
        }
        if(code==KeyEvent.KEYCODE_MENU || code==KeyEvent.KEYCODE_BUTTON_START) {
            if(event.repeatCount==0 && !village.lab) {
                if (preview?.exploring == true) {
                    preview?.mapOptions()
                    return true
                }
                if (journey.open) leaveJourney()
                village.press(Stop.MENU)
                menu()
            }
            return true
        }
        if(code in listOf(KeyEvent.KEYCODE_BUTTON_A,KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                KeyEvent.KEYCODE_DPAD_CENTER,KeyEvent.KEYCODE_ENTER,KeyEvent.KEYCODE_NUMPAD_ENTER)){
            if (preview?.exploring == true) {
                preview?.mapPress(event)
                return true
            }
            if(event.repeatCount==0) {
                when {
                    journey.open -> {
                        val clock = VillageCountdown.at(JourneyTime.now())
                        syncJourney(clock)
                        if (journey.open) {
                            if (journey.selectedIndex != null || journey.mailboxFocused || journey.exploreFocused) {
                                preview?.openOrFlip()
                            } else openJourney(clock)
                        }
                    }
                    village.lab -> village.labRun()
                    else -> activate(model.focus)
                }
            }
            return true
        }
        return super.onKeyDown(code,event)
    }
    override fun onKeyUp(code: Int, event: KeyEvent): Boolean {
        // Keep the overlay until release so the same key cannot also close the menu below it.
        if ((code == KeyEvent.KEYCODE_BUTTON_B || code == KeyEvent.KEYCODE_ESCAPE) &&
            (leaderboard != null || family != null)) {
            if (!event.isCanceled) {
                if (leaderboard != null) backRecords() else closeFamily()
            }
            return true
        }
        if (preview?.mapRelease(event) == true) return true
        return super.onKeyUp(code, event)
    }
    private fun activate(request: Stop) {
        if (openingGame || !foreground) return
        val pressedAt = JourneyTime.now()
        village.stopPreview()
        updateCalendar(pressedAt)
        val stop = when (request) {
            Stop.PLAY -> recommendations.play
            Stop.PICK -> recommendations.featured ?: return
            else -> request
        }
        val onLaunch = entry.onLaunch(pressedAt, JourneyTime.session)
        village.press(request)
        audio.click()
        val screen = when (stop) {
            Stop.MENU -> return menu()
            Stop.CLOCK -> return showDeparture()
            Stop.SOUND -> {
                audio.toggle()
                village.syncLabels()
                menuView?.syncHeader()
                return
            }
            Stop.FAMILY -> return guide()
            Stop.PICTURES -> {
                onLaunch()
                launched = true
                return openPictureGallery()
            }
            Stop.RECORDS -> return showRecords(recordPage)
            Stop.TOP -> return village.choose(Stop.PLAY)
            Stop.LIGHT, Stop.LOG, Stop.PENGUIN -> {
                onLaunch()
                launched = true
                return startActivity(Intent(this, PictureShowActivity::class.java)
                    .putExtra("show", stop.name).putExtra("muted", audio.muted))
            }
            Stop.ELF, Stop.SELFIE, Stop.POSTCARD, Stop.CANVAS, Stop.GIVING, Stop.SNOWBOX ->
                pictureStudios.getValue(stop)
            Stop.PLAY, Stop.PICK -> return
            Stop.RAILROAD -> RailroadActivity::class.java
            Stop.CODE -> CodeLabActivity::class.java
            Stop.GUMBALL -> GumballActivity::class.java
            Stop.BOATLOAD -> BoatloadActivity::class.java
            Stop.MATCHING -> MatchingActivity::class.java
            Stop.LATLONG -> LatLongActivity::class.java
            Stop.PRESENT -> BounceActivity::class.java
            Stop.EXPRESS -> ExpressActivity::class.java
            Stop.SNOWBALL -> SnowActivity::class.java
            Stop.TRADITIONS -> TraditionsActivity::class.java
            Stop.TRANSLATIONS -> TranslationsActivity::class.java
            Stop.BUILD -> BuildBoltActivity::class.java
            Stop.SKETCH -> SketchActivity::class.java
            Stop.SKI -> SkiActivity::class.java
            Stop.RACER -> RacerActivity::class.java
            Stop.BOOGIE -> BoogieActivity::class.java
            Stop.JAM -> JamActivity::class.java
            Stop.BATTLE -> BattleActivity::class.java
            Stop.MERCATOR -> MercatorActivity::class.java
            Stop.GLIDER -> GliderActivity::class.java
            Stop.DODGE -> DodgeActivity::class.java
            Stop.DROP -> PresentDropActivity::class.java
            Stop.RUNNER -> RunnerActivity::class.java
            Stop.JETPACK -> JetpackActivity::class.java
            Stop.SEARCH -> SearchActivity::class.java
            Stop.DASH -> PenguinActivity::class.java
            Stop.BOOK -> BookActivity::class.java
        }
        val origin = GameReturn.from(request, leaderboard != null, family != null, menuView != null)
        val intent = Intent(this, screen).putExtra("muted", audio.muted)
            .putExtra(GameReturn.EXTRA, origin.name)
        leaderboard?.takeIf { it.selected == stop }?.launchVariant?.let {
            intent.putExtra(RecordGallery.EXTRA_VARIANT, it)
        }
        fun launch(animated: Boolean) {
            onLaunch()
            startGame(stop, intent, animated)
        }
        if (!ValueAnimator.areAnimatorsEnabled()) {
            launch(false)
            return
        }
        audio.curtain()
        curtain = VillageCurtain(this, opening = false) {
            if (foreground && hasWindowFocus() && !isFinishing && !launched) {
                launch(true)
            } else cancelCurtain()
        }.also { it.show() }
    }

    private fun startGame(stop: Stop, intent: Intent, animated: Boolean) {
        launched = true
        if (animated) {
            intent.putExtra(VillageCurtain.REVEAL, true).putExtra(VillageCurtain.SOUND, audio.audible)
            startActivity(intent, ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle())
        } else startActivity(intent)

        if (recommendations.launched(stop)) {
            if (JourneyTime.preview) previewPlayed = calendarDay.toString()
            else picks.edit().putString("played", calendarDay.toString()).apply()
        }
        village.suggestions(recommendations.featured, recommendations.play)
    }

    private fun menu() {
        if (menuView == null) openMenu() else closeMenu()
    }

    private fun openMenu(saved: Bundle? = null) {
        audio.cancelFocusSound()
        val surface = VillageMenu(this, village, saved, ::activate, ::options, ::tools, ::footerAction)
        menuView = surface
        refresh()
        // Select before attaching. Otherwise Android can focus the first poster on restore.
        surface.focusSelection()
        (village.parent as FrameLayout).addView(surface, FrameLayout.LayoutParams(village.layoutParams).apply {
            gravity = Gravity.CENTER
        })
    }

    private fun closeMenu() {
        audio.cancelFocusSound()
        val surface = menuView ?: return
        menuView = null
        (village.parent as FrameLayout).removeView(surface)
        refresh()
    }

    private fun footerAction(action: VillageMenuAction) {
        audio.click()
        when (action) {
            VillageMenuAction.LANGUAGE -> chooseLanguage()
            VillageMenuAction.FAMILY -> guide()
            VillageMenuAction.CREDITS -> credits()
        }
    }

    private fun options() {
        val language = if (ui.locale.language == "en") ui["language"] else ui["select_language"]
        val choices = VillageMenuAction.entries.map {
            when (it) {
                VillageMenuAction.LANGUAGE -> language
                VillageMenuAction.FAMILY -> ui["scene_family"]
                VillageMenuAction.CREDITS -> ui["credits"]
            }
        }
        menuChoices(ui["menu_options"], choices) { index ->
            footerAction(VillageMenuAction.entries[index])
        }
    }

    private fun tools() {
        if (!JourneyTime.hasControls) return
        val tools = listOf(ui["greenhouse_name"], ui["graphics"], ui["journey_simulate"])
        menuChoices(ui["technical"], tools) {
            when (it) {
                0 -> { closeMenu(); village.enterLab() }
                1 -> startActivity(Intent(this,GraphicsActivity::class.java))
                2 -> { closeMenu(); JourneyTime.configure(this) }
            }
        }
    }

    private fun showRecords(page: Int) {
        audio.cancelFocusSound()
        val surface = RecordGallery(this, page)
        leaderboard = surface
        menuView?.cover(true)
        refresh()
        (village.parent as FrameLayout).addView(surface, FrameLayout.LayoutParams(village.layoutParams).apply {
            gravity = Gravity.CENTER
        })
        surface.requestFocus()
        menuView?.visibility = android.view.View.INVISIBLE
    }

    private fun backRecords() {
        val surface = leaderboard ?: return
        if (surface.back()) return
        leaderboard = null
        recordPage = surface.pageIndex
        menuView?.run {
            visibility = android.view.View.VISIBLE
            focusSelection()
            cover(false)
        }
        (village.parent as FrameLayout).removeView(surface)
        refresh()
    }

    private fun guide() = showFamily(null)

    private fun showFamily(saved: Bundle?) {
        audio.cancelFocusSound()
        val surface = FamilyGuideView(this, saved)
        family = surface
        menuView?.cover(true)
        refresh()
        (village.parent as FrameLayout).addView(surface, FrameLayout.LayoutParams(village.layoutParams).apply {
            gravity = Gravity.CENTER
        })
        surface.requestFocus()
        menuView?.visibility = android.view.View.INVISIBLE
    }

    private fun closeFamily() {
        audio.cancelFocusSound()
        val surface = family ?: return
        family = null
        // Transfer focus while the guide still owns it. Removing it first makes
        // Android select the first poster and overwrites the saved menu position.
        menuView?.run {
            visibility = android.view.View.VISIBLE
            focusSelection()
            cover(false)
        }
        (village.parent as FrameLayout).removeView(surface)
        refresh()
    }

    private fun credits() {
        val sources=listOf("NOTICE.txt","Google-Santa-Tracker-Web.txt","Google-Santa-Tracker.txt",
            "lobster-OFL.txt","googlesans-OFL.txt","googlesans-TRADEMARKS.md",
            "libraries.txt","boost-LICENSE.txt","village-sources.json","railroad-sources.json","elfmaker-sources.json","selfie-sources.json","storybook-sources.json","codelab-sources.json",
            "gumball-sources.json","presentbounce-sources.json","elfexpress-sources.json","snowball-sources.json","jbox2d-LICENSE.txt","languages-sources.json",
            "traditions-sources.json","translations-sources.json","buildandbolt-sources.json",
            "nursery-sources.json","speedsketch-sources.json","santascanvas-sources.json","snowbox-sources.json",
            "greenhouse-sources.json","jetpack-sources.json","santasearch-sources.json","penguindash-sources.json",
            "wrapping-sources.json","elfski-sources.json","seasonofgiving-sources.json","racer-sources.json",
            "disco-sources.json","codeboogie-sources.json","jamband-sources.json","wrapbattle-sources.json",
            "gym-sources.json","mercator-sources.json","glider-sources.json","runner-sources.json",
            "footer-sources.json","snowdodgeball-sources.json","presentdrop-sources.json",
            "playroom-sources.json","boatload-sources.json","matching-sources.json","postcard-sources.json","latlong-sources.json",
            "tracker-route.json","tracker-art.json","tracker-map.json","village-details-sources.json","family-guide-sources.json","village-focus-sources.json","cinema-sources.json",
            "collection-sources.json")
        menuChoices(ui["credits"],listOf(ui["notices"],"Google Santa Tracker Web",
            "Google Santa Tracker Android","Lobster","Google Sans",ui["trademarks"],
            ui["libraries"],ui["boost"],ui["files"],ui["scene_railroad"],ui["scene_elfmaker"],ui["scene_santaselfie"],ui["scene_ollieundersea"],ui["scene_codelab"],
            ui["scene_gumball"],ui["scene_presentbounce"],ui["scene_elfexpress"],ui["scene_snowball"],ui["jbox"],ui["language"],ui["scene_traditions"],ui["scene_translations"],ui["scene_build"],
            ui["nursery"],ui["scene_quickdraw"],ui["scene_canvas"],ui["scene_snowbox"],
            ui["greenhouse"],ui["scene_jetpack"],ui["scene_santasearch"],ui["scene_dash"],
            ui["wrapping"],ui["scene_elfski"],ui["scene_seasonofgiving"],ui["scene_racer"],
            ui["disco"],ui["scene_codeboogie"],ui["scene_jamband"],ui["scene_wrap"],
            ui["gym"],ui["scene_mercator"],ui["scene_glider"],ui["scene_runner"],
            ui["footer"],ui["scene_snowdodgeball"],ui["scene_presentdrop"],
            ui["playroom"],ui["scene_boatload"],ui["scene_matching"],ui["scene_postcard"],ui["scene_latlong"],
            ui["journey_label"],ui["santatracker"],ui["santatracker"] + " · Web",ui["village"] + " · Web",ui["scene_family"],ui["village"] + " · MP3",ui["cinema"],
            ui["gallery_title"] + " · " + ui["records_title"]),
            pageJump = true, keepList = true) { i ->
            val content=assets.open("legal/"+sources[i]).bufferedReader().use {it.readText()}
            menuMessage(sources[i],content,ui["back"])
        }
    }
}
