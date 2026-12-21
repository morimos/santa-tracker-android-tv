/* Licensed under Apache-2.0.
 * Native TV adaptation of Google Santa Tracker Web, Copyright 2020 Google LLC.
 * Original sources, modifications and credits are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.media.*
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.google.android.apps.santatracker.R

/** Start muted on first launch. Changing the village sound never changes system volume. */
internal class DorfAudio(context:Context) : AutoCloseable {
    private val app=context.applicationContext
    private val prefs=app.getSharedPreferences("village",Context.MODE_PRIVATE)
    private val audio=app.getSystemService(AudioManager::class.java)
    private val attributes=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool=SoundPool.Builder().setAudioAttributes(attributes).setMaxStreams(4).build()
    private val transition = pool.load(app, R.raw.village_transition_in, 1)
    private val tap=pool.load(app,R.raw.village_tap,1)
    private val focusSound = VillageFocusSound()
    private val focusClips = mutableMapOf<Stop?, Int>()
    private val handler = Handler(Looper.getMainLooper())
    private var feedback = 0
    private val playFocusSound = Runnable {
        val stop = focusSound.take() ?: return@Runnable
        if (audible) {
            val id = focusClips[stop] ?: focusClips.getValue(null)
            val level = VillageFocusSound.volume(stop)
            feedback = pool.play(id, level, level, 2, 0, 1f)
        }
    }
    private val squareCues = VillageSquareCues()
    private val skier = SquareSound(.24f, R.raw.village_skier, R.raw.village_skier2, R.raw.village_skier3)
    private val surprise = SquareSound(.25f, R.raw.village_surprise1, R.raw.village_surprise2, R.raw.village_surprise3)
    private val fountain = SquareSound(.17f, R.raw.village_fountain)
    // The 13-second stereo ride is too long for a short SoundPool sample.
    private val bike = RoomTrack(R.raw.village_bike, looping = false, scale = .24f)
    private val drip=pool.load(app,R.raw.science_drip,1)
    private var music:MediaPlayer?=null
    private val squareLoop = RoomTrack(R.raw.village_ambience)
    private val cinemaLoop = RoomTrack(R.raw.movies_ambience, scale = .79f)
    private val stationLoop = RoomTrack(R.raw.transit_ambience)
    private val playroomLoop = RoomTrack(R.raw.playroom_ambience)
    private val laugh = pool.load(app, R.raw.playroom_laugh, 1)
    private val scienceLoop = RoomTrack(R.raw.science_ambience)
    private val toyLoop = RoomTrack(R.raw.toy_ambience)
    private val kitchenLoop = RoomTrack(R.raw.kitchen_ambience)
    private val nurseryLoop = RoomTrack(R.raw.nursery_ambience)
    private val greenhouseLoop = RoomTrack(R.raw.greenhouse_ambience)
    private val wrappingLoop = RoomTrack(R.raw.wrapping_ambience)
    private val discoLoop = RoomTrack(R.raw.disco_ambience)
    private val gymLoop = RoomTrack(R.raw.gym_ambience)
    private val tracks = arrayOf(squareLoop, bike, playroomLoop, cinemaLoop, stationLoop, scienceLoop,
        toyLoop, kitchenLoop, nurseryLoop, greenhouseLoop, wrappingLoop, discoLoop, gymLoop)
    private val grunts = intArrayOf(R.raw.gym_grunt1, R.raw.gym_grunt2, R.raw.gym_grunt3, R.raw.gym_grunt4)
        .map { pool.load(app, it, 1) }
    private val kick = pool.load(app, R.raw.disco_kick, 1)
    private var kickStream = 0
    private val slide = pool.load(app, R.raw.wrapping_elfslide, 1)
    private val package1 = pool.load(app, R.raw.wrapping_package1, 1)
    private val package2 = pool.load(app, R.raw.wrapping_package2, 1)
    private val press = pool.load(app, R.raw.wrapping_press, 1)
    private val swing = pool.load(app, R.raw.greenhouse_swing, 1)
    private val clap = pool.load(app, R.raw.nursery_clap, 1)
    private val fire = pool.load(app, R.raw.kitchen_fire, 1)
    private val snowman = pool.load(app, R.raw.toy_snowman, 1)
    private val jumps = intArrayOf(R.raw.toy_jump1, R.raw.toy_jump2, R.raw.toy_jump3)
        .map { pool.load(app, it, 1) }
    private var visible=false
    private var ownsFocus=false
    private var closed=false
    var muted=prefs.getBoolean("muted",true)
        private set
    val audible get() = visible && !muted && ownsFocus && !closed
    private val request=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener { change ->
            if(!closed) {
                ownsFocus=visible && !muted && change==AudioManager.AUDIOFOCUS_GAIN
                update()
            }
        }.build()
    fun toggle() {
        muted=!muted
        prefs.edit().putBoolean("muted",muted).apply()
        visible(visible)
    }
    fun visible(shown:Boolean) {
        visible=shown
        if(visible && !muted && !closed) {
            if(!ownsFocus) ownsFocus=audio.requestAudioFocus(request)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            ownsFocus=false
            audio.abandonAudioFocusRequest(request)
        }
        update()
    }
    private fun update() {
        if(audible) {
            if(music==null) music=MediaPlayer.create(app,R.raw.village_music,attributes,0)?.apply {
                isLooping=true
                setVolume(.26f,.26f)
            }
            music?.start()
            if (focusClips.isEmpty()) loadFocusClips()
        } else {
            music?.pause()
            pauseScenes()
        }
    }
    // The village menu can stop the frame clock without losing window focus.
    fun pauseScenes() {
        cancelFocusSound()
        tracks.forEach { it.release() }
        squareCues.reset()
        skier.update(0f, false)
        fountain.update(0f, false)
        surprise.update(0f, false)
        if (kickStream != 0) pool.stop(kickStream)
        kickStream = 0
        pool.autoPause()
    }

    private fun play(id:Int,level:Float) {
        if(audible) pool.play(id,level,level,1,0,1f)
    }
    private fun loadFocusClips() {
        // Match the exact Web scene IDs. "buildandbolt" has no "menu_buildandbolt_over".
        fun load(stop: Stop?, raw: Int) { focusClips[stop] = pool.load(app, raw, 1) }
        load(null, R.raw.village_focus_generic)
        load(Stop.BOATLOAD, R.raw.village_focus_boatload)
        load(Stop.BOOGIE, R.raw.village_focus_codeboogie)
        load(Stop.CODE, R.raw.village_focus_codelab)
        load(Stop.ELF, R.raw.village_focus_elfmaker)
        load(Stop.SKI, R.raw.village_focus_elfski)
        load(Stop.GLIDER, R.raw.village_focus_glider)
        load(Stop.GUMBALL, R.raw.village_focus_gumball)
        load(Stop.JAM, R.raw.village_focus_jamband)
        load(Stop.JETPACK, R.raw.village_focus_jetpack)
        load(Stop.MERCATOR, R.raw.village_focus_mercator)
        load(Stop.DASH, R.raw.village_focus_penguindash)
        load(Stop.PRESENT, R.raw.village_focus_presentbounce)
        load(Stop.DROP, R.raw.village_focus_presentdrop)
        load(Stop.RACER, R.raw.village_focus_racer)
        load(Stop.RUNNER, R.raw.village_focus_runner)
        load(Stop.CANVAS, R.raw.village_focus_santascanvas)
        load(Stop.SEARCH, R.raw.village_focus_santasearch)
        load(Stop.SELFIE, R.raw.village_focus_santaselfie)
        load(Stop.GIVING, R.raw.village_focus_seasonofgiving)
        load(Stop.SNOWBALL, R.raw.village_focus_snowball)
        load(Stop.SNOWBOX, R.raw.village_focus_snowbox)
        load(Stop.SKETCH, R.raw.village_focus_speedsketch)
        load(Stop.TRADITIONS, R.raw.village_focus_traditions)
        load(Stop.TRANSLATIONS, R.raw.village_focus_translations)
        load(Stop.BATTLE, R.raw.village_focus_wrapbattle)
    }

    fun focus(stop: Stop?) {
        if (!audible) return
        if (stop == null || stop.asset.isEmpty()) return click()
        val delay = focusSound.move(stop, SystemClock.uptimeMillis()) ?: return
        stopFeedback()
        handler.postDelayed(playFocusSound, delay)
    }

    private fun stopFeedback() {
        handler.removeCallbacks(playFocusSound)
        if (feedback != 0) pool.stop(feedback)
        feedback = 0
    }

    fun cancelFocusSound() {
        stopFeedback()
        focusSound.cancel()
    }

    fun click() {
        cancelFocusSound()
        if (audible) feedback = pool.play(tap, .3f, .3f, 2, 0, 1f)
    }

    fun curtain() {
        cancelFocusSound()
        play(transition, .19f)
    }

    fun entrance(camera: Float, before: Long, now: Long, squareReady: Boolean, sectionsReady: Boolean) {
        if (!audible) return
        val gain = if (squareReady) villageSquareGain(camera) else 0f
        squareLoop.volume(gain)
        cinemaLoop.volume(if (sectionsReady) cinemaGain(camera) else 0f)
        stationLoop.volume(if (sectionsReady) stationGain(camera) else 0f)
        if (gain == 0f) squareCues.reset()
        val cues = if (gain > 0f) squareCues.advance(before, now) else 0
        skier.update(gain, cues and VillageSquareCues.SKIER != 0)
        fountain.update(gain, cues and VillageSquareCues.FOUNTAIN != 0)
        surprise.update(gain, cues and VillageSquareCues.SURPRISE != 0)
        bike.volume(gain, cues and VillageSquareCues.BIKE != 0)
    }
    fun playroom(gain: Float, laughing: Boolean) {
        playroomLoop.volume(gain)
        if (laughing) play(laugh, .38f * gain)
    }

    fun science(gain: Float, drop: Boolean) {
        if (drop) play(drip, .45f * gain)
        scienceLoop.volume(gain)
    }

    fun workshop(gain: Float, cues: Int) {
        if (cues and WorkshopCues.SNOW != 0) play(snowman, .45f * gain)
        if (cues and WorkshopCues.JUMP != 0) play(jumps.random(), .45f * gain)
        toyLoop.volume(gain)
    }

    fun kitchen(gain: Float, flame: Boolean) {
        if (flame) play(fire, .45f * gain)
        kitchenLoop.volume(gain)
    }

    fun nursery(gain: Float, clapping: Boolean) {
        if (clapping) play(clap, .45f * gain)
        nurseryLoop.volume(gain)
    }

    fun greenhouse(gain: Float, swinging: Boolean) {
        if (swinging) play(swing, .45f * gain)
        greenhouseLoop.volume(gain)
    }

    fun gym(gain: Float, pushUp: Boolean) {
        gymLoop.volume(.71f * gain)
        if (pushUp && gain > 0f) play(grunts.random(), .18f * gain)
    }

    fun disco(gain: Float, beat: Boolean) {
        discoLoop.volume(.45f * gain)
        if (gain <= 0f || !visible || !ownsFocus || muted || closed) {
            if (kickStream != 0) pool.stop(kickStream)
            kickStream = 0
        } else if (beat) {
            val volume = .18f * gain
            kickStream = pool.play(kick, volume, volume, 1, 0, 1f)
        }
    }

    fun wrapping(gain: Float, cues: Int) {
        if (cues and WrappingCues.SLIDE != 0) play(slide, .45f * gain)
        if (cues and WrappingCues.FIRST != 0) play(package1, .4f * gain)
        if (cues and WrappingCues.SECOND != 0) play(package2, .4f * gain)
        if (cues and WrappingCues.PRESS != 0) play(press, .45f * gain)
        wrappingLoop.volume(gain)
    }

    private inner class SquareSound(private val scale: Float, vararg resources: Int) {
        private val clips = resources.map { pool.load(app, it, 1) }
        private var stream = 0
        private var previous = 0f

        fun update(gain: Float, trigger: Boolean) {
            if (!trigger && gain == previous) return
            previous = gain
            val level = scale * gain
            if (stream != 0 && (trigger || gain == 0f)) {
                pool.stop(stream)
                stream = 0
            }
            if (trigger) stream = pool.play(clips.random(), level, level, 1, 0, 1f)
            else if (stream != 0) pool.setVolume(stream, level, level)
        }
    }

    // Adjacent rooms overlap at dividers. Retain a decoder only while its room is audible.
    private inner class RoomTrack(
        private val resource: Int,
        private val looping: Boolean = true,
        private val scale: Float = .56f
    ) {
        private var player: MediaPlayer? = null
        private var ready = false
        private var failed = false
        private var level = 0f

        fun volume(gain: Float, start: Boolean = looping) {
            if (gain <= 0f || !audible) {
                if (player != null) release()
                return
            }
            if (failed || (player == null && !start)) return
            if (!looping && start) release()
            val volume = gain * scale
            if (level == volume) return
            level = volume
            if (player != null) {
                if (ready) player?.setVolume(level, level)
                return
            }
            try {
                val track = MediaPlayer()
                player = track
                track.apply {
                    setAudioAttributes(attributes)
                    app.resources.openRawResourceFd(resource).use {
                        setDataSource(it.fileDescriptor, it.startOffset, it.length)
                    }
                    setOnPreparedListener {
                        // The user may already be in another room or activity.
                        if (player === it && audible && level > 0f) {
                            it.isLooping = looping
                            it.setVolume(level, level)
                            it.start()
                            ready = true
                        }
                    }
                    if (!looping) setOnCompletionListener { if (player === it) this@RoomTrack.release() }
                    setOnErrorListener { source, _, _ ->
                        if (player === source) {
                            failed = true
                            this@RoomTrack.release()
                        }
                        true
                    }
                    prepareAsync()
                }
            } catch (_: Exception) {
                // A missing decoder must not prevent navigation.
                failed = true
                release()
            }
        }

        fun release() {
            val previous = player
            player = null
            ready = false
            level = 0f
            previous?.release()
        }
    }

    override fun close() {
        closed=true
        visible(false)
        music?.release()
        pool.release()
    }
}
