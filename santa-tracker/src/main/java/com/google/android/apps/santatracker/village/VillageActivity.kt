/* Licensed under Apache-2.0.
 * Native TV adaptation of Google Santa Tracker Web, Copyright 2020 Google LLC.
 * Original sources, modifications and credits are listed in assets/legal. */
package com.google.android.apps.santatracker.village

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
    private var letter: VillageLetter? = null
    private var foreground=false
    private var entry = JourneyEntry()
    private val clockTick = object : Runnable {
        override fun run() {
            val now = JourneyTime.now()
            val clock = VillageCountdown.at(now)
            syncJourney(clock)
            village.showCountdown(clock)
            menuView?.syncHeader()
            val interactive = foreground && hasWindowFocus() && !village.lab && menuView == null && !isFinishing
            when (entry.step(now, JourneyTime.session, interactive)) {
                JourneyEntry.Action.OPEN -> openJourney(clock)
                JourneyEntry.Action.OFFER -> AlertDialog.Builder(this@VillageActivity)
                    .setTitle(ui["voyage"]).setMessage(ui["journey_label"])
                    .setPositiveButton(ui["tracker_track"]) { _, _ -> showDeparture() }
                    .setNegativeButton(ui["village"], null).show()
                JourneyEntry.Action.NONE -> Unit
            }
            village.postDelayed(this, 1_000L - Math.floorMod(now.toEpochMilli(), 1_000L))
        }
    }

    override fun onStart() {
        super.onStart()
        entry.resumed(JourneyTime.now())
        menuView?.cover(false)
        clockTick.run()
    }

    override fun onStop() {
        entry.covered(JourneyTime.now(), JourneyTime.session)
        village.removeCallbacks(clockTick)
        menuView?.cover(true)
        super.onStop()
    }

    private fun restoreMap(state: Bundle?) {
        val view = VillageMapPosition.read(state, journey.departure) ?: return
        journey.explore(view.center, view.zoom, SystemClock.uptimeMillis())
    }

    private fun openJourney(clock: VillageCountdown) {
        entry.mark(clock, JourneyTime.session)
        val tracker = Intent(this, TrackerActivity::class.java).putExtra("muted", audio.muted)
        val center = journey.center
        // Release the small map before TrackerActivity builds the full-screen map.
        releasePreview()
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
            entry = JourneyEntry(it.getString("handledJourney"))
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
        setContentView(stage)
        village.choose(model.focus,false)
        savedInstanceState?.getBundle("menu")?.let(::openMenu)
        onBackPressedDispatcher.addCallback(this,object:OnBackPressedCallback(true){
            override fun handleOnBackPressed() {
                if (menuView != null) closeMenu()
                else if (journey.open) {
                    if (preview?.closeLetter() != true && !journey.leaveSelection()) leaveJourney()
                } else if(village.lab) village.exitLab()
                else model.back()?.let { village.choose(it) } ?: finish()
            }
        })
    }

    override fun onSaveInstanceState(outState:Bundle) {
        outState.putString("handledJourney", entry.handled)
        menuView?.let { outState.putBundle("menu", it.save()) }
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
    override fun onResume() {super.onResume();foreground=true;refresh()}
    override fun onPause() {foreground=false;refresh();super.onPause()}
    override fun onDestroy() {
        releasePreview()
        audio.close()
        super.onDestroy()
    }
    override fun onWindowFocusChanged(hasFocus:Boolean) {super.onWindowFocusChanged(hasFocus);refresh()}
    private fun refresh() {
        if(!::village.isInitialized)return
        val show=foreground && hasWindowFocus()
        if (journey.open) journey.sync(VillageCountdown.at(JourneyTime.now()))
        if (!journey.open || !foreground || (!show && preview?.showingDialog != true)) releasePreview()
        if (!journey.open) letter = null
        village.playing(show && !journey.open && menuView == null)
        village.showOverlay(journey.open, menuView != null)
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
        val way=when(code) {
            KeyEvent.KEYCODE_DPAD_LEFT -> Way.LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> Way.RIGHT
            KeyEvent.KEYCODE_DPAD_UP -> Way.UP
            KeyEvent.KEYCODE_DPAD_DOWN -> Way.DOWN
            else -> null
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
                val k=model.move(way)
                if(k!=model.focus) {audio.click();village.choose(k)}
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
        if (preview?.mapRelease(event) == true) return true
        return super.onKeyUp(code, event)
    }
    private fun activate(stop:Stop) {
        audio.click()
        when(stop) {
            Stop.MENU -> menu()
            Stop.CLOCK -> showDeparture()
            Stop.SOUND -> {audio.toggle(); village.syncLabels(); menuView?.syncHeader()}
            Stop.PLAY, Stop.PICK, Stop.RAILROAD -> railroad()
            Stop.CODE -> startActivity(Intent(this,CodeLabActivity::class.java).putExtra("muted",audio.muted))
            Stop.GUMBALL -> startActivity(Intent(this,GumballActivity::class.java).putExtra("muted",audio.muted))
            Stop.BOATLOAD -> startActivity(Intent(this,BoatloadActivity::class.java).putExtra("muted",audio.muted))
            Stop.MATCHING -> startActivity(Intent(this,MatchingActivity::class.java).putExtra("muted",audio.muted))
            Stop.POSTCARD -> startActivity(Intent(this,PostcardStudioActivity::class.java).putExtra("muted",audio.muted))
            Stop.LATLONG -> startActivity(Intent(this,LatLongActivity::class.java).putExtra("muted",audio.muted))
            Stop.SELFIE -> startActivity(Intent(this,SelfieActivity::class.java).putExtra("muted",audio.muted))
            Stop.ELF -> startActivity(Intent(this,MakerActivity::class.java).putExtra("muted",audio.muted))
            Stop.FAMILY -> guide()
            Stop.PRESENT -> startActivity(Intent(this,BounceActivity::class.java).putExtra("muted",audio.muted))
            Stop.EXPRESS -> startActivity(Intent(this,ExpressActivity::class.java).putExtra("muted",audio.muted))
            Stop.SNOWBALL -> startActivity(Intent(this,SnowActivity::class.java).putExtra("muted",audio.muted))
            Stop.TRADITIONS -> startActivity(Intent(this,TraditionsActivity::class.java).putExtra("muted",audio.muted))
            Stop.TRANSLATIONS -> startActivity(Intent(this,TranslationsActivity::class.java).putExtra("muted",audio.muted))
            Stop.BUILD -> startActivity(Intent(this,BuildBoltActivity::class.java).putExtra("muted",audio.muted))
            Stop.SKETCH -> startActivity(Intent(this,SketchActivity::class.java).putExtra("muted",audio.muted))
            Stop.CANVAS -> startActivity(Intent(this,CanvasActivity::class.java).putExtra("muted",audio.muted))
            Stop.SNOWBOX -> startActivity(Intent(this,SnowboxActivity::class.java).putExtra("muted",audio.muted))
            Stop.SKI -> startActivity(Intent(this,SkiActivity::class.java).putExtra("muted",audio.muted))
            Stop.GIVING -> startActivity(Intent(this,GivingActivity::class.java).putExtra("muted",audio.muted))
            Stop.RACER -> startActivity(Intent(this,RacerActivity::class.java).putExtra("muted",audio.muted))
            Stop.BOOGIE -> startActivity(Intent(this,BoogieActivity::class.java).putExtra("muted",audio.muted))
            Stop.JAM -> startActivity(Intent(this,JamActivity::class.java).putExtra("muted",audio.muted))
            Stop.BATTLE -> startActivity(Intent(this,BattleActivity::class.java).putExtra("muted",audio.muted))
            Stop.MERCATOR -> startActivity(Intent(this,MercatorActivity::class.java).putExtra("muted",audio.muted))
            Stop.GLIDER -> startActivity(Intent(this,GliderActivity::class.java).putExtra("muted",audio.muted))
            Stop.DODGE -> startActivity(Intent(this,DodgeActivity::class.java).putExtra("muted",audio.muted))
            Stop.DROP -> startActivity(Intent(this,PresentDropActivity::class.java).putExtra("muted",audio.muted))
            Stop.RUNNER -> startActivity(Intent(this,RunnerActivity::class.java).putExtra("muted",audio.muted))
            Stop.JETPACK -> startActivity(Intent(this,JetpackActivity::class.java).putExtra("muted",audio.muted))
            Stop.SEARCH -> startActivity(Intent(this,SearchActivity::class.java).putExtra("muted",audio.muted))
            Stop.DASH -> startActivity(Intent(this,PenguinActivity::class.java).putExtra("muted",audio.muted))
            Stop.TOP -> village.choose(Stop.PLAY)
            Stop.BOOK -> startActivity(Intent(this,BookActivity::class.java).putExtra("muted",audio.muted))
            Stop.LIGHT,Stop.LOG,Stop.PENGUIN -> film(stop)
        }
    }
    private fun railroad() {
        startActivity(Intent(this,RailroadActivity::class.java).putExtra("muted",audio.muted))
    }
    private fun film(k: Stop) {
        menuMessage(ui[k.labelKey], ui["poster_message"], ui[if (menuView == null) "back_cinema" else "back"])
    }

    private fun menu() {
        if (menuView == null) openMenu() else closeMenu()
    }

    private fun openMenu(saved: Bundle? = null) {
        val surface = VillageMenu(this, village, saved, ::activate, ::options)
        menuView = surface
        refresh()
        // Select before attaching. Otherwise Android can focus the first poster on restore.
        surface.focusSelection()
        (village.parent as FrameLayout).addView(surface, FrameLayout.LayoutParams(village.layoutParams).apply {
            gravity = Gravity.CENTER
        })
    }

    private fun closeMenu() {
        val surface = menuView ?: return
        menuView = null
        (village.parent as FrameLayout).removeView(surface)
        refresh()
    }

    private fun options() {
        val language = if (ui.locale.language == "en") ui["language"] else ui["select_language"]
        val choices = listOf(language, ui["village"], ui["gallery_title"], ui["scene_family"], ui["technical"], ui["credits"])
        menuChoices(ui["menu_options"], choices) { index ->
            when (index) {
                0 -> chooseLanguage()
                1 -> {
                    val sections = listOf(ui["home"]) + villageSections.map { ui[it.titleKey] }
                    menuChoices(ui["village"], sections, model.page) { page ->
                        closeMenu()
                        village.choose(model.inPage(page))
                    }
                }
                2 -> openPictureGallery()
                3 -> guide()
                4 -> tools()
                5 -> credits()
            }
        }
    }

    private fun tools() {
        val tools = mutableListOf(ui["greenhouse_name"], ui["graphics"])
        if (JourneyTime.hasControls) tools.add(ui["journey_simulate"])
        menuChoices(ui["technical"], tools) {
            when (it) {
                0 -> { closeMenu(); village.enterLab() }
                1 -> startActivity(Intent(this,GraphicsActivity::class.java))
                2 -> { closeMenu(); JourneyTime.configure(this) }
            }
        }
    }

    private fun guide() {
        menuMessage(ui["scene_family"], ui["guide"], ui["read_ok"])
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
            "tracker-route.json","tracker-art.json","tracker-map.json")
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
            ui["journey_label"],ui["santatracker"],ui["santatracker"] + " · Web")){i->
            val content=assets.open("legal/"+sources[i]).bufferedReader().use {it.readText()}
            menuMessage(sources[i],content,ui["back"])
        }
    }
}
