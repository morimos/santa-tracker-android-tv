/* Google Santa Tracker Snowbox, Copyright 2020 Google LLC.
 * Native TV adaptation under Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import com.google.android.apps.santatracker.R

/** Scene-specific sound, with the original background loop released on focus loss. */
internal class SnowboxSound(context: Context) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attr = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attr).setMaxStreams(5).build()
    private val sounds = mapOf(
        SnowboxCue.HOVER to R.raw.snowbox_hover, SnowboxCue.SELECT to R.raw.snowbox_select,
        SnowboxCue.CANCEL to R.raw.snowbox_cancel, SnowboxCue.IMPACT to R.raw.snowbox_impact,
        SnowboxCue.COLORS to R.raw.snowbox_colors, SnowboxCue.SIZE to R.raw.snowbox_size,
        SnowboxCue.IN to R.raw.snowbox_zoom_in, SnowboxCue.OUT to R.raw.snowbox_zoom_out,
        SnowboxCue.SAVE to R.raw.snowbox_save, SnowboxCue.SAVED to R.raw.snowbox_saved
    ).mapValues { pool.load(app,it.value,1) }
    private var music: MediaPlayer? = null
    private var requested = false
    private var focused = false
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attr).setOnAudioFocusChangeListener { change ->
            if (requested) focus(change == AudioManager.AUDIOFOCUS_GAIN)
        }.build()

    fun play(cue: SnowboxCue) {
        if (focused) pool.play(sounds.getValue(cue),.45f,.45f,1,0,1f)
    }

    private fun focus(value: Boolean) {
        focused = value
        if (value) {
            if (music == null) music = MediaPlayer.create(app,R.raw.snowbox_music,attr,0)?.apply {
                isLooping = true
                setVolume(.26f,.26f)
                start()
            }
        } else {
            music?.release()
            music = null
            pool.autoPause()
        }
    }

    fun sync(active: Boolean) {
        if (active == requested) return
        requested = active
        if (active) focus(manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        else {
            focus(false)
            manager.abandonAudioFocusRequest(request)
        }
    }

    override fun close() {
        sync(false)
        pool.release()
    }
}
