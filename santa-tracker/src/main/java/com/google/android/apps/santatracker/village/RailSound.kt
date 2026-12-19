/* Apache-2.0. Native adaptation of Santa Tracker Web railroad, © Google LLC.
 * Attribution and transformations are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.media.*
import com.google.android.apps.santatracker.R

/** Source mapping from Klang. Local mute is inherited from the village on entry. */
internal class RailSound(ctx:Context):AutoCloseable {
    private val app=ctx.applicationContext
    private val manager=app.getSystemService(AudioManager::class.java)
    private val attributes=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val effects=SoundPool.Builder().setAudioAttributes(attributes).setMaxStreams(5).build()
    private val scoreId=effects.load(app,R.raw.rail_score,1)
    private var music:MediaPlayer?=null
    private var ambient:MediaPlayer?=null
    private var song=0
    private var requested=false
    private var focused=false
    private var audible=false
    private var closed=false
    private var last:RailHudState?=null
    private val request=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes).setOnAudioFocusChangeListener { change ->
            if(!closed && requested) {
                focused=change==AudioManager.AUDIOFOCUS_GAIN
                update()
            }
        }.build()
    fun sync(state:RailHudState,foreground:Boolean) {
        val prior=last
        last=state
        if(!foreground || state.mode==RailMode.PAUSED || state.muted) {
            if(requested) silence()
            return
        }
        if(!requested) {
            requested=true
            focused=manager.requestAudioFocus(request)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        if(prior?.round!=state.round) {
            song=0
            ambient?.seekTo(0)
        }
        update()
        if(audible && state.score>(prior?.score?:0)) effects.play(scoreId,.62f,.62f,1,0,1f)
    }
    private fun player(id:Int,loop:Boolean,volume:Float)=MediaPlayer.create(app,id,attributes,0)?.apply {
        isLooping=loop
        setVolume(volume,volume)
    }
    private fun update() {
        val state=last?:return
        if(!focused) {
            music?.pause(); ambient?.pause(); effects.autoPause()
            audible=false
            return
        }
        val wanted=when {
            state.mode==RailMode.OVER -> R.raw.rail_end
            state.remaining<=10 -> R.raw.rail_hurry
            else -> R.raw.rail_game
        }
        if(wanted!=song) {
            music?.release()
            music=player(wanted,wanted!=R.raw.rail_end,.32f)
            song=wanted
            if(wanted==R.raw.rail_end) ambient?.pause()
            else if(ambient==null) ambient=player(R.raw.rail_ambient,true,.2f)
            audible=false
        }
        if(!audible) {
            music?.start()
            if(wanted!=R.raw.rail_end) ambient?.start()
            audible=true
        }
    }
    fun silence() {
        if(requested) manager.abandonAudioFocusRequest(request)
        focused=false
        requested=false
        update()
    }
    override fun close() {
        closed=true
        silence()
        music?.release(); ambient?.release(); effects.release()
    }
}
