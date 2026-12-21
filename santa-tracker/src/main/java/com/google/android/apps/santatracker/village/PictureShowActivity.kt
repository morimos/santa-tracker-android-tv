// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import com.google.android.apps.santatracker.R
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/** A private, read-only projection of the current installation's saved artwork. */
class PictureShowActivity : VillageScreen() {
    private lateinit var stage: FrameLayout
    private lateinit var hints: TextView
    private lateinit var program: CinemaProgram
    private lateinit var sound: CinemaSound
    private val worker = Executors.newSingleThreadExecutor()
    private var muted = true
    private var foreground = false
    private var opening = false
    private var choosing = 0
    private var generation = 0
    private var catalog = emptyMap<Long, Picture>()
    private val skipped = mutableSetOf<Long>()
    private var reel: CinemaReel? = null
    private var screen: CinemaProjection? = null
    private var restored: Bundle? = null
    private var prepared = false
    private val hideHints = Runnable { hints.visibility = View.GONE }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        program = CinemaProgram.values().firstOrNull { it.card.name == intent.getStringExtra("show") }
            ?: CinemaProgram.PREMIERE
        muted = savedInstanceState?.getBoolean("muted") ?: intent.getBooleanExtra("muted", true)
        choosing = savedInstanceState?.getInt("studio") ?: 0
        savedInstanceState?.getLongArray("skipped")?.let { skipped.addAll(it.toList()) }
        restored = savedInstanceState
        sound = CinemaSound(this, program)
        stage = FrameLayout(this).apply { setBackgroundColor(0xff09152d.toInt()) }
        val scale = windowManager.currentWindowMetrics.bounds.let {
            minOf(it.width() / VW.toFloat(), it.height() / VH.toFloat())
        }
        fun px(n: Int) = (n * scale).roundToInt()
        hints = TextView(this).apply {
            typeface = resources.getFont(R.font.sans)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setAutoSizeTextTypeUniformWithConfiguration(px(16), px(26), 1, TypedValue.COMPLEX_UNIT_PX)
            maxLines = 2
            setPadding(px(22), 0, px(22), 0)
            background = GradientDrawable().apply {
                setColor(0xeb0a1a39.toInt())
                cornerRadius = px(36).toFloat()
            }
            layoutParams = FrameLayout.LayoutParams(px(1320), px(72), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
                .apply { bottomMargin = px(45) }
        }
        setContentView(stage)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("muted", muted)
        outState.putInt("studio", choosing)
        outState.putLongArray("skipped", skipped.toLongArray())
        reel?.let {
            outState.putLongArray("order", it.ids.toLongArray())
            outState.putLong("current", it.id())
            outState.putInt("seconds", it.interval)
            outState.putBoolean("paused", it.paused)
        }
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        foreground = true
        opening = false
        val ticket = ++generation
        val app = applicationContext
        worker.execute {
            val result = try { PictureStore.list(app) } catch (_: Exception) { null }
            mainExecutor.execute update@{
                if (ticket != generation) return@update
                catalog = result.orEmpty().filter { it.size.bytes != null && it.id !in skipped }.associateBy { it.id }
                when {
                    result == null -> lobby("gallery_error")
                    result.isEmpty() -> lobby("gallery_empty")
                    catalog.isEmpty() -> lobby("gallery_unavailable")
                    else -> project()
                }
            }
        }
    }

    override fun onPause() {
        foreground = false
        generation++
        screen?.close()
        screen = null
        hints.removeCallbacks(hideHints)
        stage.removeAllViews()
        sound.release()
        super.onPause()
    }

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (::sound.isInitialized) sync()
    }

    private fun sync() {
        val active = foreground && hasWindowFocus() && prepared && screen != null
        screen?.sync(active)
        sound.play(active && !muted && reel?.paused == false)
    }

    private fun lobby(message: String) {
        reel = null
        screen = null
        prepared = false
        sync()
        stage.addView(CinemaLobby(this, program, ui[message], choosing) { studio ->
            if (!opening && foreground) {
                opening = true
                choosing = pictureStudios.keys.indexOf(studio)
                startActivity(Intent(this, pictureStudios.getValue(studio))
                    .putExtra("muted", muted).putExtra(FROM_CINEMA, true))
            }
        })
    }

    private fun project() {
        val state = restored
        restored = null
        val previous = reel
        val order = previous?.ids ?: state?.getLongArray("order")?.toList()
        val ids = order?.takeIf { it.toSet() == catalog.keys } ?: program.order(catalog.keys.toList())
        val current = previous?.id() ?: state?.takeIf { it.containsKey("current") }?.getLong("current")
        val animate = ValueAnimator.areAnimatorsEnabled()
        val show = previous?.takeIf { it.ids == ids && it.animate == animate }
            ?: CinemaReel(program, ids, animate, current,
                previous?.interval ?: state?.getInt("seconds") ?: program.seconds,
                previous?.paused ?: state?.getBoolean("paused") ?: false)
        reel = show
        prepared = false
        val projection = CinemaProjection(this, show, catalog, worker, ready = {
            if (!prepared) {
                prepared = true
                sync()
                displayControls()
            } else if (hints.visibility == View.VISIBLE) {
                updateControls()
            }
        }, unavailable = { id ->
            // Retry on a new visit, never alter the actual gallery.
            skipped += id
            if (show.skipUnavailable(id)) {
                screen?.prepare()
            } else {
                screen?.close()
                hints.removeCallbacks(hideHints)
                stage.removeAllViews()
                lobby("gallery_unavailable")
            }
        })
        screen = projection
        stage.addView(projection)
        hints.visibility = View.GONE
        stage.addView(hints)
        projection.prepare()
    }

    private fun updateControls() {
        val show = reel ?: return
        val action = ui[if (show.paused) "cinema_resume" else "pause_label"]
        val audio = ui[soundActionKey(muted)]
        hints.text = listOf("‹   ${show.index + 1} / ${show.count}   ›", "OK  $action", "↑  $audio",
            "↓  ${show.interval} ${ui["countdown_seconds"]}", ui["back"]).joinToString("     ·     ")
    }

    private fun displayControls() {
        val show = reel ?: return
        updateControls()
        hints.visibility = View.VISIBLE
        hints.removeCallbacks(hideHints)
        if (!show.paused) hints.postDelayed(hideHints, 3200L)
    }

    override fun onKeyDown(code: Int, event: KeyEvent): Boolean {
        if (code == KeyEvent.KEYCODE_ESCAPE || code == KeyEvent.KEYCODE_BUTTON_B) {
            if (event.repeatCount == 0) finish()
            return true
        }
        val show = reel ?: return super.onKeyDown(code, event)
        when (code) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                if (event.repeatCount != 0) return true
                show.paused = !show.paused
                sync()
            }
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (event.repeatCount % 4 != 0) return true
                show.step(if (code == KeyEvent.KEYCODE_DPAD_LEFT) -1 else 1)
                screen?.prepare()
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
                if (event.repeatCount != 0) return true
                muted = !muted
                sync()
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (event.repeatCount != 0) return true
                show.nextInterval()
            }
            else -> return super.onKeyDown(code, event)
        }
        displayControls()
        return true
    }
}
