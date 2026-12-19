/* Apache-2.0. Native adaptation of Santa Tracker Web elfmaker, © Google LLC.
 * Attribution and transformations are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.media.*
import com.google.android.apps.santatracker.R
import kotlin.random.Random

/** Private session mute and system audio focus. Never changes the device volume. */
internal class MakerSound(context:Context):AutoCloseable {
    private val app=context.applicationContext
    private val audio=app.getSystemService(AudioManager::class.java)
    private val attrs=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool=SoundPool.Builder().setAudioAttributes(attrs).setMaxStreams(5).build()
    private fun load(id:Int)=pool.load(app,id,1)
    private val type=load(R.raw.maker_type)
    private val color=load(R.raw.maker_color)
    private val shutter=load(R.raw.maker_shutter)
    private val close=load(R.raw.maker_close)
    private val items=intArrayOf(load(R.raw.maker_item1),load(R.raw.maker_item2),load(R.raw.maker_item3))
    private val reactions=intArrayOf(load(R.raw.maker_reaction1),load(R.raw.maker_reaction2),
        load(R.raw.maker_reaction3),load(R.raw.maker_reaction4))
    private var count=0
    private var music:MediaPlayer?=null
    private var enabled=false
    private var focused=false
    private val request=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attrs).setOnAudioFocusChangeListener {
            if(enabled) play(it==AudioManager.AUDIOFOCUS_GAIN)
        }.build()
    private fun play(on:Boolean) {
        focused=on
        if(on) {
            if(music==null) music=MediaPlayer.create(app,R.raw.maker_music,attrs,0)?.apply {
                setVolume(.26f,.26f)
                isLooping=true
            }
            music?.start()
        } else {
            music?.pause()
            pool.autoPause()
        }
    }
    fun enable(on:Boolean) {
        if(enabled==on) return
        enabled=on
        if(on) play(audio.requestAudioFocus(request)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        else {play(false);audio.abandonAudioFocusRequest(request)}
    }
    fun cue(action:MakerAction) {
        if(!focused) return
        val id=when(action) {
            MakerAction.TYPE -> type
            MakerAction.COLOR -> color
            MakerAction.ITEM,MakerAction.SHUFFLE -> {
                if(++count%8==0) pool.play(reactions.random(),.45f,.45f,1,0,1f)
                items.random()
            }
            MakerAction.CAPTURE -> shutter
            MakerAction.CLOSE,MakerAction.SAVE -> close
            else -> return
        }
        val rate=if(id==color) .7f+.6f*Random.nextFloat() else 1f
        pool.play(id,.46f,.46f,1,0,rate)
    }
    override fun close() {
        enable(false)
        music?.release()
        pool.release()
    }
}
