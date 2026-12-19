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
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import java.time.Instant
import java.time.ZoneId

class VillageActivity : ComponentActivity() {
    private lateinit var village:DorfView
    private lateinit var audio:DorfAudio
    private val model=VillageModel()
    private var foreground=false
    private var preview: android.app.Dialog? = null
    private val clockTick = object : Runnable {
        override fun run() {
            val now = Instant.now()
            village.showCountdown(VillageCountdown.at(now))
            village.postDelayed(this, 1_000L - Math.floorMod(now.toEpochMilli(), 1_000L))
        }
    }

    override fun onStart() {
        super.onStart()
        clockTick.run()
    }

    override fun onStop() {
        village.removeCallbacks(clockTick)
        super.onStop()
    }

    private fun showDeparture() {
        val clock = VillageCountdown.at(Instant.now())
        val date = clock.departureDate(ZoneId.systemDefault())
        val message = if (clock.greeting == null) {
            "Der Weihnachtsmann startet am $date."
        } else {
            "Der Weihnachtsmann ist am $date gestartet."
        }
        AlertDialog.Builder(this).setTitle(clock.greeting ?: "Bis zum Abflug")
            .setMessage(message).setPositiveButton("Zurück", null).show()
    }

    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        savedInstanceState?.let {
            model.column=it.getInt("column",1)
            model.page=it.getInt("page")
            model.workshopFocus = Stop.valueOf(it.getString("workshopFocus") ?: "PRESENT")
            model.workshopLeft = Stop.valueOf(it.getString("workshopLeft") ?: "PRESENT")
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
        if (savedInstanceState?.getBoolean("workshopPreview") == true && model.focus in workshopCards) {
            openPreview(model.focus)
        }
        onBackPressedDispatcher.addCallback(this,object:OnBackPressedCallback(true){
            override fun handleOnBackPressed() {
                if(village.lab) village.exitLab()
                else model.back()?.let { village.choose(it) } ?: finish()
            }
        })
    }

    override fun onSaveInstanceState(outState:Bundle) {
        outState.putString("focus",model.focus.name)
        outState.putInt("page",model.page)
        outState.putInt("column",model.column)
        outState.putString("workshopFocus", model.workshopFocus.name)
        outState.putString("workshopLeft", model.workshopLeft.name)
        outState.putBoolean("workshopPreview", preview?.isShowing == true)
        super.onSaveInstanceState(outState)
    }
    override fun onResume() {super.onResume();foreground=true;refresh()}
    override fun onPause() {foreground=false;refresh();super.onPause()}
    override fun onDestroy() {
        preview?.dismiss()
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
            Stop.PRESENT, Stop.EXPRESS, Stop.SNOWBALL -> openPreview(stop)
            Stop.TOP -> village.choose(Stop.PLAY)
            Stop.BOOK -> startActivity(Intent(this,BookActivity::class.java).putExtra("muted",audio.muted))
            Stop.LIGHT,Stop.LOG,Stop.PENGUIN -> film(stop)
        }
    }
    private fun openPreview(stop: Stop) {
        if (preview != null) return
        preview = workshopPreview(stop).apply {
            setOnDismissListener { preview = null }
        }
    }
    private fun railroad() {
        startActivity(Intent(this,RailroadActivity::class.java).putExtra("muted",audio.muted))
    }
    private fun film(k: Stop) {
        AlertDialog.Builder(this)
            .setTitle(k.label)
            .setMessage("Hier seht ihr das Filmplakat. Die Wiedergabe ist derzeit deaktiviert.")
            .setPositiveButton("Zurück zum Kino", null)
            .show()
    }
    private fun choices(title:String,items:List<String>,action:(Int)->Unit) {
        AlertDialog.Builder(this).setTitle(title).setItems(items.toTypedArray()){_,pos->action(pos)}
            .setNegativeButton("Zurück",null).show()
    }
    private fun menu() {
        choices("Weihnachtsdorf",listOf("Dorfanfang","Weihnachtskino","Wichtelbahnhof · Wichtelkiste",
            "Forschungslabor","Spielzeugwerkstatt","Leitfaden für Familien","Techniktests","Quellen und Lizenzen",
            "Bimmelbahnfahrt","Weihnachtsmann-Selfie","Ollie im Meer","Code-Labor","Lolli-Flipper")) { i->
            when(i) {
                0->village.choose(Stop.PLAY)
                1->village.choose(films[model.column])
                2->village.choose(Stop.ELF)
                3->village.choose(scienceCards[model.column])
                4->village.choose(model.workshopFocus)
                5->guide()
                6->choices("Techniktests",listOf("Gewächshaus · Animationen","3D und Fernbedienung")) {
                    if(it==0)village.enterLab() else startActivity(Intent(this,GraphicsActivity::class.java))
                }
                7->credits()
                8->railroad()
                9->village.choose(Stop.SELFIE)
                10->village.choose(Stop.BOOK)
                11->village.choose(Stop.CODE)
                12->village.choose(Stop.GUMBALL)
            }
        }
    }
    private fun guide() {
        AlertDialog.Builder(this).setTitle("Leitfaden für Familien")
            .setMessage("Mit „Bimmelbahnfahrt“ startet ihr die Fahrt. OK wirft zum nächsten Wichtel ohne Geschenk. Mit den Pfeilen wechselt ihr das Ziel, mit Zurück pausiert ihr.\n\nMit ↑ und ↓ geht es vom Dorf über Kino, Bahnhof und Forschungslabor zur Spielzeugwerkstatt. Mit ← und → wählt ihr eine Karte. OK öffnet sie. Zurück führt zum vorigen Abschnitt.\n\nMit OK auf dem Countdown seht ihr die Abflugzeit in eurer Zeitzone. Im Kino könnt ihr die Filmplakate ansehen. Die Wiedergabe ist deaktiviert. Die Bimmelbahnfahrt ist auch über das Menü erreichbar. Am Bahnhof öffnet die mittlere Karte die Wichtelkiste. Die Pfeile ändern das Aussehen. Mit OK wechselt ihr zwischen Kategorien, Farben und Varianten. ↑ oder Menü führt zur Kamera. Ein Foto wird erst nach Bestätigung auf dem TV gespeichert.\n\nDie linke Bahnhofskarte öffnet das Weihnachtsmann-Selfie. OK nimmt ein Werkzeug auf und schaltet es danach ein und aus. Die Pfeile bewegen es. Deko setzt ihr mit OK. Zurück legt das Werkzeug ab. Über Menü kommt ihr zum Foto.\n\nAuf der rechten Bahnhofskarte findet ihr „Ollie im Meer“. Mit ← und → blättert ihr. ↓ öffnet die Seitenwahl, ↑ schaltet den Ton um. Im Wasser schaltet OK zwischen Blättern und Wellen um. Menü zeigt die Hilfe.\n\nIm Forschungslabor startet ihr rechts die Bimmelbahnfahrt. Links startet ihr das Code-Labor. Wählt mit den Pfeilen und OK die Puzzleteile oder Befehle. Mit → gelangt ihr zum Programm und weiter zu Start. Zurück öffnet das Spielmenü. In der Mitte startet Lolli-Flipper. Haltet ← oder → gedrückt, um das Brett zu kippen. Lasst die Taste los, um es wieder gerade zu stellen. OK oder Zurück öffnet das Pausenmenü.\n\nIn der Spielzeugwerkstatt wechselt ihr links mit ↑ und ↓ zwischen Geschenkeautomat und Wichtel-Express. → führt zum Schneeballsturm, ← zurück zur letzten linken Karte. OK öffnet die Vorschau. OK oder Zurück schließt sie. Zurück führt von den Karten ins Labor. Unter dem Wichtel-Express oder dem Schneeballsturm kommt ihr mit ↓ und OK wieder zum Dorfanfang.\n\nDer Lautsprecher schaltet den Dorfton ein und aus.")
            .setPositiveButton("Verstanden",null).show()
    }
    private fun credits() {
        val sources=listOf("NOTICE.txt","Google-Santa-Tracker-Web.txt","Google-Santa-Tracker.txt",
            "lobster-OFL.txt","googlesans-OFL.txt","googlesans-TRADEMARKS.md",
            "libraries.txt","boost-LICENSE.txt","village-sources.json","railroad-sources.json","elfmaker-sources.json","selfie-sources.json","storybook-sources.json","codelab-sources.json",
            "gumball-sources.json","jbox2d-LICENSE.txt")
        choices("Quellen und Lizenzen",listOf("Herkunft und Änderungen","Google Santa Tracker Web",
            "Google Santa Tracker Android","Lobster","Google Sans","Google Sans · Marken",
            "Bibliotheken","Boost-Lizenz","Dorfdateien","Bimmelbahnfahrt","Wichtelkiste","Weihnachtsmann-Selfie","Ollie im Meer","Code-Labor",
            "Lolli-Flipper","JBox2D-Lizenz")){i->
            val content=assets.open("legal/"+sources[i]).bufferedReader().use {it.readText()}
            AlertDialog.Builder(this).setTitle(sources[i]).setMessage(content).setPositiveButton("Zurück",null).show()
        }
    }
}
