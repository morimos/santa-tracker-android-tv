// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.TextView
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.android.apps.santatracker.R
import kotlin.math.abs
import kotlin.math.roundToInt

internal val Context.records get() = getSharedPreferences("records", Context.MODE_PRIVATE)

/** All game models stay independent of Android storage and the result overlay. */
internal fun VillageScreen.watchRecords(stop: Stop, observe: RoundObserver.() -> Unit) {
    val content = findViewById<FrameLayout>(android.R.id.content)
    val scale = windowManager.currentWindowMetrics.bounds.let { minOf(it.width() / 1600f, it.height() / 900f) }
    fun px(n: Int) = (n * scale).roundToInt()
    val label = TextView(this).apply {
        visibility = View.GONE
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        typeface = resources.getFont(R.font.sans)
        setTextSize(TypedValue.COMPLEX_UNIT_PX, 26f * scale)
        setPadding(px(24), px(8), px(24), px(8))
        maxWidth = px(1420)
        background = GradientDrawable().apply {
            cornerRadius = px(26).toFloat()
            setColor(0xf2261264.toInt())
            setStroke(px(2), 0xffffda62.toInt())
        }
    }
    content.addView(label, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
        topMargin = px(36)
    })
    val hide = Runnable { label.visibility = View.GONE }
    fun show(lines: List<String>, brief: Boolean) {
        label.removeCallbacks(hide)
        label.text = lines.joinToString("     ·     ")
        label.visibility = if (lines.isEmpty()) View.GONE else View.VISIBLE
        if (brief) label.postDelayed(hide, 2600)
    }
    val registry = savedStateRegistry
    val restored = registry.consumeRestoredStateForKey("records")?.getBoolean("finished") == true
    val round = RoundObserver(stop, restored, { boards ->
        show(boards.mapNotNull { board ->
            val best = records.getInt(board.key, 0)
            if (best > 0) "★  ${ui["record_best"]}  ${board.format(best)}" else null
        }, brief = true)
    }, { scores ->
        val changes = records.edit()
        val lines = scores.map { (board, value, player) ->
            val previous = records.getInt(board.key, 0)
            val other = scores.firstOrNull { it.board == board && it.player != player }
            val best = (previous == 0 || board.better(value, previous)) &&
                (other == null || value >= other.value)
            val prefix = when (player) {
                1 -> ui["buildandbolt-player-one-label"] + "  "
                2 -> ui["buildandbolt-player-two-label"] + "  "
                else -> ""
            }
            val target = if (other != null) maxOf(previous, other.value) else previous
            val gap = board.format(abs(value - target))
            prefix + when {
                best -> "★  ${ui["record_new"]}  ${board.format(value)}"
                value == target -> "★  ${ui["record_best"]}  ${board.format(target)}"
                else -> "${ui["record_best"]}  ${board.format(target)}    ·    ${ui["record_gap"]}  $gap"
            }
        }
        scores.groupBy { it.board }.forEach { (board, items) ->
            val value = if (board.timed) items.minOf { it.value } else items.maxOf { it.value }
            val best = records.getInt(board.key, 0)
            if (best == 0 || board.better(value, best)) changes.putInt(board.key, value)
        }
        changes.apply()
        show(lines, brief = false)
    })
    registry.registerSavedStateProvider("records") {
        Bundle().apply { putBoolean("finished", round.finished) }
    }

    // Some views advance their simulation in onDraw. Sample after that draw, including
    // the very last one. No independent animation clock or polling while paused.
    val sample = Runnable {
        if (!isFinishing && !isDestroyed) {
            round.sample(observe)
            if (round.finished && !round.atResult) hide.run()
        }
    }
    val draw = ViewTreeObserver.OnDrawListener { content.post(sample) }
    lifecycle.addObserver(object : DefaultLifecycleObserver {
        override fun onResume(owner: LifecycleOwner) {
            content.viewTreeObserver.addOnDrawListener(draw)
            sampleRecords = sample
            content.post(sample)
        }
        override fun onPause(owner: LifecycleOwner) {
            sampleRecords = null
            content.viewTreeObserver.removeOnDrawListener(draw)
            content.removeCallbacks(sample)
        }
    })
}
