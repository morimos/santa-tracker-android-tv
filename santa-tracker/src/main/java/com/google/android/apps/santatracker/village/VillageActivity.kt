/* Licensed under Apache-2.0.
 * Native TV adaptation of Google Santa Tracker Web, Copyright 2020 Google LLC.
 * Original sources, modifications and credits are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import java.time.ZoneId

class VillageActivity : VillageScreen() {
    private lateinit var village:DorfView
    private lateinit var audio:DorfAudio
    private val model=VillageModel()
    private var foreground=false
    private var entry = JourneyEntry()
    private val clockTick = object : Runnable {
        override fun run() {
            val now = JourneyTime.now()
            val clock = VillageCountdown.at(now)
            village.showCountdown(clock)
            val interactive = foreground && hasWindowFocus() && !village.lab && !isFinishing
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
        clockTick.run()
    }

    override fun onStop() {
        entry.covered(JourneyTime.now(), JourneyTime.session)
        village.removeCallbacks(clockTick)
        super.onStop()
    }

    private fun openJourney(clock: VillageCountdown) {
        entry.mark(clock, JourneyTime.session)
        startActivity(Intent(this, TrackerActivity::class.java).putExtra("muted", audio.muted))
    }

    private fun showDeparture() {
        val clock = VillageCountdown.at(JourneyTime.now())
        if (clock.flying) return openJourney(clock)
        val date = clock.departureDate(ZoneId.systemDefault(), ui.locale)
        val message = ui(if (clock.greetingKey == null) "departing" else "departed", date)
        AlertDialog.Builder(this).setTitle(clock.greetingKey?.let { ui[it] } ?: ui["countdown"])
            .setMessage(message).setPositiveButton(ui["back"], null).show()
    }

    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        savedInstanceState?.let {
            entry = JourneyEntry(it.getString("handledJourney"))
            model.column=it.getInt("column",1)
            model.page=it.getInt("page")
            model.select(Stop.valueOf(it.getString("focus") ?: "PLAY"))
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
        onBackPressedDispatcher.addCallback(this,object:OnBackPressedCallback(true){
            override fun handleOnBackPressed() {
                if(village.lab) village.exitLab()
                else model.back()?.let { village.choose(it) } ?: finish()
            }
        })
    }

    override fun onSaveInstanceState(outState:Bundle) {
        outState.putString("handledJourney", entry.handled)
        outState.putString("focus",model.focus.name)
        outState.putInt("page",model.page)
        outState.putInt("column",model.column)
        super.onSaveInstanceState(outState)
    }
    override fun onResume() {super.onResume();foreground=true;refresh()}
    override fun onPause() {foreground=false;refresh();super.onPause()}
    override fun onDestroy() {
        audio.close()
        super.onDestroy()
    }
    override fun onWindowFocusChanged(hasFocus:Boolean) {super.onWindowFocusChanged(hasFocus);refresh()}
    private fun refresh() {
        if(!::village.isInitialized)return
        val show=foreground && hasWindowFocus()
        village.playing(show)
        audio.visible(show)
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
            if(village.lab) {
                village.labStep(if(way==Way.UP||way==Way.LEFT) -.08f else .08f)
            } else if(event.repeatCount==0 || event.repeatCount%4==0) {
                val k=model.move(way)
                if(k!=model.focus) {audio.click();village.choose(k)}
            }
            return true
        }
        if(code==KeyEvent.KEYCODE_MENU || code==KeyEvent.KEYCODE_BUTTON_START) {
            if(event.repeatCount==0 && !village.lab)menu()
            return true
        }
        if(code in listOf(KeyEvent.KEYCODE_BUTTON_A,KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                KeyEvent.KEYCODE_DPAD_CENTER,KeyEvent.KEYCODE_ENTER,KeyEvent.KEYCODE_NUMPAD_ENTER)){
            if(event.repeatCount==0) {
                if(village.lab)village.labRun() else activate(model.focus)
            }
            return true
        }
        return super.onKeyDown(code,event)
    }
    private fun activate(stop:Stop) {
        audio.click()
        when(stop) {
            Stop.MENU -> menu()
            Stop.CLOCK -> showDeparture()
            Stop.SOUND -> {audio.toggle(); village.syncLabels()}
            Stop.PLAY, Stop.PICK, Stop.RAILROAD -> railroad()
            Stop.CODE -> startActivity(Intent(this,CodeLabActivity::class.java).putExtra("muted",audio.muted))
            Stop.GUMBALL -> startActivity(Intent(this,GumballActivity::class.java).putExtra("muted",audio.muted))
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
        AlertDialog.Builder(this)
            .setTitle(ui[k.labelKey])
            .setMessage(ui["poster_message"])
            .setPositiveButton(ui["back_cinema"], null)
            .show()
    }
    private fun choices(title:String,items:List<String>,action:(Int)->Unit) {
        AlertDialog.Builder(this).setTitle(title).setItems(items.toTypedArray()){_,pos->action(pos)}
            .setNegativeButton(ui["back"],null).show()
    }
    private fun menu() {
        val sections = listOf(ui["home"]) + villageSections.map { ui[it.titleKey] }
        val actions = listOf(ui["scene_family"], ui["technical"], ui["credits"],
            ui["scene_railroad"], ui["scene_santaselfie"], ui["scene_ollieundersea"], ui["scene_codelab"], ui["scene_gumball"], ui["scene_presentbounce"], ui["scene_elfexpress"], ui["scene_snowball"]) +
            (kitchenCards + nurseryCards + greenhouseCards + wrappingCards + discoCards + gymCards + footerCards).map { ui[it.labelKey] }
        val language = if (ui.locale.language == "en") ui["language"] else ui["select_language"]
        val tracking = if (VillageCountdown.at(JourneyTime.now()).flying) listOf(ui["tracker_track"]) else emptyList()
        choices(ui["village"], listOf(language) + tracking + sections + actions) { selected ->
            if (selected == 0) {
                chooseLanguage()
                return@choices
            }
            if (selected == 1 && tracking.isNotEmpty()) {
                showDeparture()
                return@choices
            }
            val index = selected - 1 - tracking.size
            if (index < sections.size) {
                village.choose(model.inPage(index))
            } else when (index - sections.size) {
                0 -> guide()
                1 -> {
                    val tools = mutableListOf(ui["greenhouse_name"], ui["graphics"])
                    if (JourneyTime.hasControls) tools.add(ui["journey_simulate"])
                    choices(ui["technical"], tools) {
                        when (it) {
                            0 -> village.enterLab()
                            1 -> startActivity(Intent(this,GraphicsActivity::class.java))
                            2 -> JourneyTime.configure(this)
                        }
                    }
                }
                2 -> credits()
                3 -> railroad()
                4 -> village.choose(Stop.SELFIE)
                5 -> village.choose(Stop.BOOK)
                6 -> village.choose(Stop.CODE)
                7 -> village.choose(Stop.GUMBALL)
                8 -> village.choose(Stop.PRESENT)
                9 -> village.choose(Stop.EXPRESS)
                10 -> village.choose(Stop.SNOWBALL)
                11 -> village.choose(Stop.TRADITIONS)
                12 -> village.choose(Stop.TRANSLATIONS)
                13 -> village.choose(Stop.BUILD)
                14 -> village.choose(Stop.SKETCH)
                15 -> village.choose(Stop.CANVAS)
                16 -> village.choose(Stop.SNOWBOX)
                17 -> village.choose(Stop.JETPACK)
                18 -> village.choose(Stop.SEARCH)
                19 -> village.choose(Stop.DASH)
                20 -> village.choose(Stop.SKI)
                21 -> village.choose(Stop.GIVING)
                22 -> village.choose(Stop.RACER)
                23 -> village.choose(Stop.BOOGIE)
                24 -> village.choose(Stop.JAM)
                25 -> village.choose(Stop.BATTLE)
                26 -> village.choose(Stop.MERCATOR)
                27 -> village.choose(Stop.GLIDER)
                28 -> village.choose(Stop.RUNNER)
                29 -> village.choose(Stop.DODGE)
                30 -> village.choose(Stop.DROP)
            }
        }
    }
    private fun guide() {
        AlertDialog.Builder(this).setTitle(ui["scene_family"])
            .setMessage(ui["guide"])
            .setPositiveButton(ui["read_ok"],null).show()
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
            "tracker-route.json","tracker-art.json","tracker-map.json")
        choices(ui["credits"],listOf(ui["notices"],"Google Santa Tracker Web",
            "Google Santa Tracker Android","Lobster","Google Sans",ui["trademarks"],
            ui["libraries"],ui["boost"],ui["files"],ui["scene_railroad"],ui["scene_elfmaker"],ui["scene_santaselfie"],ui["scene_ollieundersea"],ui["scene_codelab"],
            ui["scene_gumball"],ui["scene_presentbounce"],ui["scene_elfexpress"],ui["scene_snowball"],ui["jbox"],ui["language"],ui["scene_traditions"],ui["scene_translations"],ui["scene_build"],
            ui["nursery"],ui["scene_quickdraw"],ui["scene_canvas"],ui["scene_snowbox"],
            ui["greenhouse"],ui["scene_jetpack"],ui["scene_santasearch"],ui["scene_dash"],
            ui["wrapping"],ui["scene_elfski"],ui["scene_seasonofgiving"],ui["scene_racer"],
            ui["disco"],ui["scene_codeboogie"],ui["scene_jamband"],ui["scene_wrap"],
            ui["gym"],ui["scene_mercator"],ui["scene_glider"],ui["scene_runner"],
            ui["footer"],ui["scene_snowdodgeball"],ui["scene_presentdrop"],
            ui["journey_label"],ui["santatracker"],ui["santatracker"] + " · Web")){i->
            val content=assets.open("legal/"+sources[i]).bufferedReader().use {it.readText()}
            AlertDialog.Builder(this).setTitle(sources[i]).setMessage(content).setPositiveButton(ui["back"],null).show()
        }
    }
}
