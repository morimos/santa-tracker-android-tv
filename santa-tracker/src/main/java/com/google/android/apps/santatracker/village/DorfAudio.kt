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
    private var scienceLoop: MediaPlayer? = null
    private var loopReady = false
    private var loopFailed = false
    private var loopVolume = 0f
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
            science(0f, false)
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
    // The 15-second room ambience is too long for a SoundPool sample.
    fun science(gain: Float, drop: Boolean) {
        val volume = if (visible && ownsFocus && !muted && !closed) gain else 0f
        if (volume > 0f && drop) play(drip, .45f * volume)
        if (volume == loopVolume || loopFailed) return
        if (scienceLoop == null) {
            scienceLoop = MediaPlayer().apply {
                setAudioAttributes(attributes)
                app.resources.openRawResourceFd(R.raw.science_ambience).use {
                    setDataSource(it.fileDescriptor, it.startOffset, it.length)
                }
                setOnPreparedListener {
                    if (!closed) {
                        it.isLooping = true
                        loopReady = true
                    }
                }
                setOnErrorListener { player, _, _ ->
                    loopFailed = true
                    player.release()
                    scienceLoop = null
                    true
                }
                prepareAsync()
            }
        }
        if (!loopReady) return
        scienceLoop?.let {
            if (volume == 0f) it.pause() else {
                it.setVolume(.56f * volume, .56f * volume)
                if (loopVolume == 0f) it.start()
            }
        }
        loopVolume = volume
    }
    override fun close() {
        closed=true
        visible(false)
        music?.release()
        scienceLoop?.release()
        pool.release()
    }
}
