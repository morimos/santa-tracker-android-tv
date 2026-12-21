/* Google Santa Tracker Code Boogie. Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC. Native Android TV adaptation under Apache-2.0.
 * See assets/legal for the upstream files and changes. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.graphics.Color
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.KeyEvent
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.google.android.apps.santatracker.R

/** Keep even a half-edited loop or paused performance intact when Android recreates the screen. */
internal class BoogieSession : ViewModel() {
    var game: BoogieGame? = null
}

class BoogieActivity : VillageScreen() {
    private lateinit var screen: BoogieView
    private lateinit var game: BoogieGame
    private lateinit var audio: BoogieAudio
    private var resumed = false
    private var active = false
    private var last = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val session = ViewModelProvider(this)[BoogieSession::class.java]
        game = session.game ?: run {
            val lessons = assets.open("boogie/levels.tsv").bufferedReader().use(BoogieLesson::read)
            BoogieGame.restore(savedInstanceState?.getByteArray("dance"), lessons)
                ?: BoogieGame(lessons, intent.getBooleanExtra("muted",true))
        }.also { session.game = it }
        screen = BoogieView(this,game)
        audio = BoogieAudio(this)
        game.sound = audio::play
        val area = windowManager.currentWindowMetrics.bounds
        val w = minOf(area.width(),area.height()*16/9)
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(screen,FrameLayout.LayoutParams(w,w*9/16,Gravity.CENTER))
        })
        onBackPressedDispatcher.addCallback(this,object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = press(LabKey.BACK)
        })
        screen.refresh()
    }

    private fun key(code: Int): LabKey? = when (code) {
        KeyEvent.KEYCODE_DPAD_LEFT -> LabKey.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> LabKey.RIGHT
        KeyEvent.KEYCODE_DPAD_UP -> LabKey.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> LabKey.DOWN
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
        KeyEvent.KEYCODE_BUTTON_A -> LabKey.OK
        KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_BUTTON_START -> LabKey.MENU
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY -> LabKey.PLAY
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> LabKey.BACK
        else -> null
    }

    override fun onKeyDown(code: Int, event: KeyEvent): Boolean {
        val mapped = key(code) ?: return super.onKeyDown(code,event)
        if (event.repeatCount == 0 || (mapped.dx+mapped.dy != 0 && event.repeatCount%4 == 0)) press(mapped)
        return true
    }

    override fun onKeyUp(code: Int, event: KeyEvent): Boolean =
        key(code) != null || super.onKeyUp(code,event)

    private fun press(key: LabKey) {
        game.key(key)
        if (game.exit) { finish(); return }
        sync()
        screen.refresh()
    }

    // Compute the bar from elapsed time, never from frame count. Dropped frames cannot slow the song.
    private val clock = object : Runnable {
        override fun run() {
            if (!active) return
            val now = SystemClock.uptimeMillis()
            val oldBar = game.bar
            val oldMode = game.mode
            game.advance(now-last)
            last = now
            if (oldMode != game.mode || oldBar != game.bar) {
                audio.sync(game,true)
                if (oldMode != game.mode || game.running) screen.refresh()
            }
            screen.invalidate()
            screen.postOnAnimationDelayed(this,18)
        }
    }

    private fun sync() {
        if (!::screen.isInitialized) return
        val visible = resumed && hasWindowFocus() && !isFinishing
        audio.sync(game,visible)
        val animate = visible && game.mode != BoogieMode.CHOOSE && game.mode != BoogieMode.OPTIONS
        if (active == animate) return
        active = animate
        if (active) {
            last = SystemClock.uptimeMillis()
            screen.postOnAnimation(clock)
        } else screen.removeCallbacks(clock)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); sync() }
    override fun onResume() { super.onResume(); resumed = true; sync() }
    override fun onPause() {
        resumed = false
        game.pausePerformance()
        screen.refresh()
        sync()
        super.onPause()
    }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putByteArray("dance", game.save())
        super.onSaveInstanceState(outState)
    }
    override fun onDestroy() {
        screen.removeCallbacks(clock)
        game.sound = null
        audio.close()
        screen.close()
        super.onDestroy()
    }
}

/** MediaPlayer streams the sixteen-second loops. The smaller cues use the game's sound pool. */
private class BoogieAudio(private val context: Context) : AutoCloseable {
    private val manager = context.getSystemService(AudioManager::class.java)
    private val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attrs).setMaxStreams(6).build()
    private val samples = mapOf(
        BoogieCue.PLACE to listOf(R.raw.code_place),
        BoogieCue.PICK to listOf(R.raw.code_pickup),
        BoogieCue.REMOVE to listOf(R.raw.code_trash),
        BoogieCue.COUNT to listOf(R.raw.boogie_count1,R.raw.boogie_count2,R.raw.boogie_count3,R.raw.boogie_count4),
        BoogieCue.RIGHT to listOf(R.raw.boogie_hit1,R.raw.boogie_hit2,R.raw.boogie_hit3,R.raw.boogie_hit4,R.raw.boogie_hit5),
        BoogieCue.WRONG to listOf(R.raw.boogie_miss1,R.raw.boogie_miss2,R.raw.boogie_miss3,R.raw.boogie_miss4,R.raw.boogie_miss5),
        BoogieCue.WIN to listOf(R.raw.boogie_win),
        BoogieCue.FAIL to listOf(R.raw.boogie_fail)
    ).mapValues { entry -> entry.value.map { pool.load(context,it,1) } }
    private val tracks = intArrayOf(R.raw.boogie_idle1,R.raw.boogie_idle2,R.raw.boogie_idle3,
        R.raw.boogie_dance1,R.raw.boogie_dance2,R.raw.boogie_dance3)
    private var enabled = false
    private var focused = false
    private var track = -1
    private var position = 0L
    private var player: MediaPlayer? = null
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attrs).setOnAudioFocusChangeListener { change ->
            if (enabled) {
                focused = change == AudioManager.AUDIOFOCUS_GAIN
                if (focused) resumeLoop() else pauseLoop()
            }
        }.build()

    fun play(cue: BoogieCue, index: Int) {
        if (enabled && focused) {
            val volume = TvSoundLevels.boogieCue(cue)
            pool.play(samples.getValue(cue)[index],volume,volume,1,0,1f)
        }
    }

    fun sync(game: BoogieGame, visible: Boolean) {
        val playing = visible && !game.muted && game.mode != BoogieMode.CHOOSE && game.mode != BoogieMode.OPTIONS
        if (!playing) {
            if (enabled) {
                enabled = false
                pauseLoop()
                manager.abandonAudioFocusRequest(request)
                focused = false
            }
            return
        }
        val next = game.lesson.stage-1 + if (game.performing) 3 else 0
        val rewind = game.musicMillis < position
        position = game.musicMillis
        if (!enabled) {
            enabled = true
            focused = manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        if (next != track) {
            track = next
            player?.release()
            player = MediaPlayer.create(context,tracks[track],attrs,AudioManager.AUDIO_SESSION_ID_GENERATE)?.apply {
                isLooping = true
                val gain = TvSoundLevels.boogieMusic(game.performing)
                setVolume(gain, gain)
                setOnErrorListener { _,_,_ -> true }
            }
        }
        if (focused && (rewind || player?.isPlaying == false)) resumeLoop()
    }

    private fun pauseLoop() {
        player?.let { if (it.isPlaying) it.pause() }
        pool.autoPause()
    }

    private fun resumeLoop() {
        player?.let {
            if (it.duration > 0) it.seekTo(position % it.duration,MediaPlayer.SEEK_CLOSEST)
            it.start()
        }
    }

    override fun close() {
        if (enabled) manager.abandonAudioFocusRequest(request)
        enabled = false
        player?.release()
        pool.release()
    }
}
