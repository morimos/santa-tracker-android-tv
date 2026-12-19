/* Apache-2.0. Native adaptation of Santa Tracker Web storybook, © 2020 Google LLC.
 * Attribution and transformations are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.animation.ValueAnimator
import android.content.Context
import android.media.*
import android.view.animation.LinearInterpolator
import com.google.android.apps.santatracker.R

/** Klang storybook_start / storybook_lullabye with the original 1.5 s changeover. */
internal class BookSound(context:Context):AutoCloseable {
    private val app=context.applicationContext
    private val manager=app.getSystemService(AudioManager::class.java)
    private val attributes=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private var requested=false
    private var focused=false
    private var lullaby=false
    private var track:MediaPlayer?=null
    private var isLullaby=false
    private var transition:MediaPlayer?=null
    private var fade:ValueAnimator?=null
    private val request=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes).setOnAudioFocusChangeListener { change ->
            if(requested) {
                focused=change==AudioManager.AUDIOFOCUS_GAIN
                if(focused) start() else pause()
            }
        }.build()
    private fun player(id:Int)=MediaPlayer.create(app,id,attributes,0)
    private fun start() {
        fade?.cancel()
        if(!requested || !focused) return
        if(track==null || isLullaby!=lullaby) {
            track?.release()
            isLullaby=lullaby
            track=player(if(lullaby) R.raw.ollie_lullaby else R.raw.ollie_music)?.apply { isLooping=true }
        }
        track?.setVolume(.32f,.32f)
        track?.start()
    }
    private fun pause() {
        fade?.cancel()
        track?.pause(); transition?.pause()
    }
    private fun switchMusic() {
        fade?.cancel()
        if(transition==null) transition=player(R.raw.ollie_transition)?.apply {setVolume(.2f,.2f)}
        transition?.seekTo(500); transition?.start()
        if(!lullaby || isLullaby==lullaby) { start(); return }
        fade=ValueAnimator.ofFloat(1f,0f).apply {
            duration=1500
            interpolator=LinearInterpolator()
            addUpdateListener {
                val volume=(it.animatedValue as Float)*.32f
                track?.setVolume(volume,volume)
                if(it.animatedFraction>=1f) {fade=null; this@BookSound.start()}
            }
            start()
        }
    }
    fun sync(play:Boolean,wantLullaby:Boolean) {
        val change=lullaby!=wantLullaby
        lullaby=wantLullaby
        if(play!=requested) {
            requested=play
            if(play) {
                focused=manager.requestAudioFocus(request)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED
                if(focused) start()
            } else {
                focused=false; pause(); manager.abandonAudioFocusRequest(request)
            }
        } else if(change && focused) switchMusic()
    }
    override fun close() {
        sync(false,lullaby)
        track?.release(); transition?.release()
    }
}
