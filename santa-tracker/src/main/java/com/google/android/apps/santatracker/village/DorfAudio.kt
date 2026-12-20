/* Licensed under Apache-2.0.
 * Native TV adaptation of Google Santa Tracker Web, Copyright 2020 Google LLC.
 * Original sources, modifications and credits are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.media.*
import com.google.android.apps.santatracker.R

/** Start muted on first launch. Changing the village sound never changes system volume. */
internal class DorfAudio(context:Context) : AutoCloseable {
    private val app=context.applicationContext
    private val prefs=app.getSharedPreferences("village",Context.MODE_PRIVATE)
    private val audio=app.getSystemService(AudioManager::class.java)
    private val attributes=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool=SoundPool.Builder().setAudioAttributes(attributes).setMaxStreams(4).build()
    private val tap=pool.load(app,R.raw.village_tap,1)
    private val skier=pool.load(app,R.raw.village_skier,1)
    private val fountain=pool.load(app,R.raw.village_fountain,1)
    private val bike=pool.load(app,R.raw.village_bike,1)
    private val drip=pool.load(app,R.raw.science_drip,1)
    private var music:MediaPlayer?=null
    private val playroomLoop = RoomLoop(R.raw.playroom_ambience)
    private val laugh = pool.load(app, R.raw.playroom_laugh, 1)
    private val scienceLoop = RoomLoop(R.raw.science_ambience)
    private val toyLoop = RoomLoop(R.raw.toy_ambience)
    private val kitchenLoop = RoomLoop(R.raw.kitchen_ambience)
    private val nurseryLoop = RoomLoop(R.raw.nursery_ambience)
    private val greenhouseLoop = RoomLoop(R.raw.greenhouse_ambience)
    private val wrappingLoop = RoomLoop(R.raw.wrapping_ambience)
    private val discoLoop = RoomLoop(R.raw.disco_ambience)
    private val gymLoop = RoomLoop(R.raw.gym_ambience)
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
    private val request=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener { change ->
            if(!closed) {
                ownsFocus=change==AudioManager.AUDIOFOCUS_GAIN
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
        if(visible && !muted && ownsFocus && !closed) {
            if(music==null) music=MediaPlayer.create(app,R.raw.village_music,attributes,0)?.apply {
                isLooping=true
                setVolume(.26f,.26f)
            }
            music?.start()
        } else {
            music?.pause()
            playroom(0f, false)
            science(0f, false)
            workshop(0f, 0)
            kitchen(0f, false)
            nursery(0f, false)
            greenhouse(0f, false)
            wrapping(0f, 0)
            disco(0f, false)
            gym(0f, false)
            pool.autoPause()
        }
    }
    private fun play(id:Int,level:Float) {
        if(visible && !muted && ownsFocus && !closed) pool.play(id,level,level,1,0,1f)
    }
    fun click()=play(tap,.3f)
    fun effects(before:Long,now:Long) {
        if(before/5000!=now/5000) {play(skier,.24f);play(fountain,.17f)}
        if(before/14000!=now/14000)play(bike,.24f)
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
            val volume = .4f * gain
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

    // Adjacent rooms can both be audible while scrolling through the divider.
    private inner class RoomLoop(private val resource: Int) {
        private var player: MediaPlayer? = null
        private var ready = false
        private var failed = false
        private var level = 0f

        fun volume(gain: Float) {
            val volume = if (visible && ownsFocus && !muted && !closed) gain else 0f
            if (volume == level || failed) return
            if (player == null) {
                player = MediaPlayer().apply {
                    setAudioAttributes(attributes)
                    app.resources.openRawResourceFd(resource).use {
                        setDataSource(it.fileDescriptor, it.startOffset, it.length)
                    }
                    setOnPreparedListener {
                        if (!closed) {
                            it.isLooping = true
                            ready = true
                        }
                    }
                    setOnErrorListener { source, _, _ ->
                        failed = true
                        source.release()
                        player = null
                        true
                    }
                    prepareAsync()
                }
            }
            if (!ready) return
            player?.let {
                if (volume == 0f) it.pause() else {
                    it.setVolume(.56f * volume, .56f * volume)
                    if (level == 0f) it.start()
                }
            }
            level = volume
        }

        fun release() {
            player?.release()
            player = null
        }
    }

    override fun close() {
        closed=true
        visible(false)
        music?.release()
        playroomLoop.release()
        scienceLoop.release()
        toyLoop.release()
        kitchenLoop.release()
        nurseryLoop.release()
        greenhouseLoop.release()
        wrappingLoop.release()
        discoLoop.release()
        gymLoop.release()
        pool.release()
    }
}
