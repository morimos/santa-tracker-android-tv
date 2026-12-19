/* Apache-2.0. Native adaptation of Santa Tracker Web santaselfie, © Google LLC.
 * Attribution and transformations are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.media.*
import com.google.android.apps.santatracker.R

/** A loop belongs to the active gesture only. Releasing focus cancels it immediately. */
internal class SelfieSound(context:Context):AutoCloseable {
    private val app=context.applicationContext
    private val manager=app.getSystemService(AudioManager::class.java)
    private val attrs=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool=SoundPool.Builder().setAudioAttributes(attrs).setMaxStreams(7).build()
    private fun load(id:Int)=pool.load(app,id,1)
    private val click=load(R.raw.selfie_click)
    private val shutter=load(R.raw.maker_shutter)
    private val pick=load(R.raw.selfie_color_pick)
    private val off=load(R.raw.selfie_color_off)
    private val spray=load(R.raw.selfie_color_loop)
    private val shave=load(R.raw.selfie_shave_loop)
    private val cut=load(R.raw.selfie_shave_cutting_loop)
    private val end=load(R.raw.selfie_shave_off)
    private val dryer=load(R.raw.selfie_dryer_loop)
    private val dryerOn=load(R.raw.selfie_dryer_on)
    private val dryerOff=load(R.raw.selfie_dryer_off)
    private val clean=load(R.raw.selfie_spray_big)
    private val grow=load(R.raw.selfie_spray_small)
    private val noseOn=load(R.raw.selfie_nose_on)
    private val noseOff=load(R.raw.selfie_nose_off)
    private val item=intArrayOf(load(R.raw.selfie_item_1),load(R.raw.selfie_item_2),load(R.raw.selfie_item_3),
        load(R.raw.selfie_item_4),load(R.raw.selfie_item_5))
    private val happy=intArrayOf(load(R.raw.selfie_happy_1),load(R.raw.selfie_happy_2),
        load(R.raw.selfie_happy_3),load(R.raw.selfie_happy_4))
    private val concern=intArrayOf(load(R.raw.selfie_concerned_1),load(R.raw.selfie_concerned_2),
        load(R.raw.selfie_concerned_3),load(R.raw.selfie_concerned_4),load(R.raw.selfie_concerned_5),
        load(R.raw.selfie_concerned_6),load(R.raw.selfie_concerned_7))
    private var music:MediaPlayer?=null
    private var enabled=false
    private var focused=false
    private var stream=0
    private var looping=0
    private var nose=false
    private val request=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attrs).setOnAudioFocusChangeListener {
            if(enabled) play(it==AudioManager.AUDIOFOCUS_GAIN)
        }.build()
    private fun play(on:Boolean) {
        focused=on
        if(on) {
            if(music==null) music=MediaPlayer.create(app,R.raw.rail_game,attrs,0)?.apply {
                setVolume(.26f,.26f); isLooping=true
            }
            music?.start()
        } else {
            if(stream!=0) pool.stop(stream)
            stream=0; looping=0; nose=false
            music?.pause(); pool.autoPause()
        }
    }
    fun enable(on:Boolean) {
        if(enabled==on) return
        enabled=on
        if(on) play(manager.requestAudioFocus(request)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        else {play(false);manager.abandonAudioFocusRequest(request)}
    }
    private fun effect(id:Int) { pool.play(id,.49f,.49f,1,0,1f) }
    fun sync(game:SelfieGame) {
        if(!focused) return
        val want=if(!game.active) 0 else when(game.tool) {
            SelfieTool.CLIP -> if(game.beard.cutting) cut else shave
            SelfieTool.DRY -> dryer
            in SelfieTool.RED..SelfieTool.TRIANGLE -> spray
            else -> 0
        }
        if(want!=looping) {
            if(stream!=0) pool.stop(stream)
            if(want==0) when(looping) {
                dryer->effect(dryerOff)
                spray->effect(off)
                shave,cut->effect(end)
            }
            stream=if(want==0) 0 else pool.play(want,.37f,.37f,2,-1,1f)
            looping=if(stream==0) 0 else want
        }
        if(nose!=game.nearNose) {
            nose=game.nearNose; effect(if(nose) noseOn else noseOff)
        }
    }
    fun cue(action:SelfieAction,game:SelfieGame) {
        if(!focused) return
        when(action) {
            SelfieAction.PICK -> effect(when(game.tool) {
                SelfieTool.CLIP->concern.random()
                in SelfieTool.RED..SelfieTool.TRIANGLE->pick
                else->click
            })
            SelfieAction.START -> when(game.tool) {
                SelfieTool.DRY->effect(dryerOn)
                SelfieTool.GROW->effect(grow)
                SelfieTool.CLEAN->effect(clean)
                else->Unit
            }
            SelfieAction.PLACE -> effect(item.random())
            SelfieAction.CAPTURE -> effect(shutter)
            SelfieAction.CLICK -> effect(if(looping==cut || looping==shave) happy.random() else click)
            else -> Unit
        }
        sync(game)
    }
    override fun close() {
        enable(false); music?.release(); pool.release()
    }
}
