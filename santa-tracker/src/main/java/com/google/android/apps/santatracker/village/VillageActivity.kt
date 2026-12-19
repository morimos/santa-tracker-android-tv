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
        if (savedInstanceState?.getBoolean("workshopPreview") == true && model.focus in previewCards) {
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
            Stop.PRESENT -> startActivity(Intent(this,BounceActivity::class.java).putExtra("muted",audio.muted))
            Stop.EXPRESS, Stop.SNOWBALL -> openPreview(stop)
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
        val sections = listOf("Dorfanfang") + villageSections.map { it.title }
        val actions = listOf("Leitfaden für Familien", "Techniktests", "Quellen und Lizenzen",
            "Bimmelbahnfahrt", "Weihnachtsmann-Selfie", "Ollie im Meer", "Code-Labor", "Lolli-Flipper", "Geschenkeautomat")
        choices("Weihnachtsdorf", sections + actions) { index ->
            if (index < sections.size) {
                village.choose(model.inPage(index))
            } else when (index - sections.size) {
                0 -> guide()
                1 -> choices("Techniktests",listOf("Gewächshaus · Animationen","3D und Fernbedienung")) {
                    if(it==0)village.enterLab() else startActivity(Intent(this,GraphicsActivity::class.java))
                }
                2 -> credits()
                3 -> railroad()
                4 -> village.choose(Stop.SELFIE)
                5 -> village.choose(Stop.BOOK)
                6 -> village.choose(Stop.CODE)
                7 -> village.choose(Stop.GUMBALL)
                8 -> village.choose(Stop.PRESENT)
            }
        }
    }
    private fun guide() {
        AlertDialog.Builder(this).setTitle("Leitfaden für Familien")
            .setMessage("Mit „Bimmelbahnfahrt“ startet ihr die Fahrt. OK wirft zum nächsten Wichtel ohne Geschenk. Mit den Pfeilen wechselt ihr das Ziel, mit Zurück pausiert ihr.\n\nMit ← und → wählt ihr eine der drei Karten aus. Mit ↑ und ↓ wechselt ihr zwischen Kino, Wichtelbahnhof, Forschungslabor und Spielzeugwerkstatt und bleibt dabei in derselben Spalte. OK öffnet die Karte. Zurück führt zum vorigen Abschnitt.\n\nMit OK auf dem Countdown seht ihr die Abflugzeit in eurer Zeitzone. Im Kino könnt ihr die Filmplakate ansehen. Die Wiedergabe ist deaktiviert. Die Bimmelbahnfahrt ist auch über das Menü erreichbar. Am Bahnhof öffnet die mittlere Karte die Wichtelkiste. Die Pfeile ändern das Aussehen. Mit OK wechselt ihr zwischen Kategorien, Farben und Varianten. ↑ oder Menü führt zur Kamera. Ein Foto wird erst nach Bestätigung auf dem TV gespeichert.\n\nDie linke Bahnhofskarte öffnet das Weihnachtsmann-Selfie. OK nimmt ein Werkzeug auf und schaltet es danach ein und aus. Die Pfeile bewegen es. Deko setzt ihr mit OK. Zurück legt das Werkzeug ab. Über Menü kommt ihr zum Foto.\n\nAuf der rechten Bahnhofskarte findet ihr „Ollie im Meer“. Mit ← und → blättert ihr. ↓ öffnet die Seitenwahl, ↑ schaltet den Ton um. Im Wasser schaltet OK zwischen Blättern und Wellen um. Menü zeigt die Hilfe.\n\nIm Forschungslabor startet ihr rechts die Bimmelbahnfahrt. Links startet ihr das Code-Labor. Wählt mit den Pfeilen und OK die Puzzleteile oder Befehle. Mit → gelangt ihr zum Programm und weiter zu Start. Zurück öffnet das Spielmenü. In der Mitte startet Lolli-Flipper. Haltet ← oder → gedrückt, um das Brett zu kippen. Lasst die Taste los, um es wieder gerade zu stellen. OK oder Zurück öffnet das Pausenmenü.\n\nLinks in der Spielzeugwerkstatt startet der Geschenkeautomat. Wählt ein Werkzeug mit den Pfeilen und nehmt es mit OK auf. Bewegt es mit den Pfeilen, haltet sie für größere Schritte und legt es mit OK ab. Noch einmal OK öffnet die Aktionen zum Verschieben, Drehen oder Wechseln der Bandrichtung. Mit ↑ und OK lasst ihr ein Geschenk fallen. Zurück bricht eine Änderung ab oder öffnet die Pause.\n\nWichtel-Express und Schneeballsturm zeigen eine Vorschau. OK oder Zurück schließt sie. Mit ↑ kommt ihr ins Labor, mit ↓ zu „Zum Dorfanfang“.\n\nDer Lautsprecher schaltet den Dorfton ein und aus.")
            .setPositiveButton("Verstanden",null).show()
    }
    private fun credits() {
        val sources=listOf("NOTICE.txt","Google-Santa-Tracker-Web.txt","Google-Santa-Tracker.txt",
            "lobster-OFL.txt","googlesans-OFL.txt","googlesans-TRADEMARKS.md",
            "libraries.txt","boost-LICENSE.txt","village-sources.json","railroad-sources.json","elfmaker-sources.json","selfie-sources.json","storybook-sources.json","codelab-sources.json",
            "gumball-sources.json","presentbounce-sources.json","jbox2d-LICENSE.txt")
        choices("Quellen und Lizenzen",listOf("Herkunft und Änderungen","Google Santa Tracker Web",
            "Google Santa Tracker Android","Lobster","Google Sans","Google Sans · Marken",
            "Bibliotheken","Boost-Lizenz","Dorfdateien","Bimmelbahnfahrt","Wichtelkiste","Weihnachtsmann-Selfie","Ollie im Meer","Code-Labor",
            "Lolli-Flipper","Geschenkeautomat","JBox2D-Lizenz")){i->
            val content=assets.open("legal/"+sources[i]).bufferedReader().use {it.readText()}
            AlertDialog.Builder(this).setTitle(sources[i]).setMessage(content).setPositiveButton("Zurück",null).show()
        }
    }
}
