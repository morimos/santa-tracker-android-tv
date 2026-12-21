// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.ViewConfiguration
import android.view.Window
import android.view.View
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.TextView
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.android.apps.santatracker.R
import kotlin.math.abs
import kotlin.math.roundToInt

/** Penguin shares a player across two boards. Keep each rank with its own metric. */
internal fun Placement.dashCaption(points: String, time: String): String {
    val metric = if (score.board.timed) time else points
    return if (rank > 0) "$metric #$rank" else metric
}

/** All game models stay independent of Android storage and the result overlay. */
internal fun VillageScreen.watchRecords(stop: Stop, observe: RoundObserver.() -> Unit) {
    val content = findViewById<FrameLayout>(android.R.id.content)
    val bounds = windowManager.currentWindowMetrics.bounds
    val scale = minOf(bounds.width() / 1600f, bounds.height() / 900f)
    fun px(n: Int) = (n * scale).roundToInt()
    val label = TextView(this).apply {
        visibility = View.GONE
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        typeface = resources.getFont(R.font.sans)
        background = GradientDrawable().apply {
            cornerRadius = px(26).toFloat()
            setColor(0xf2261264.toInt())
            setStroke(px(2), 0xffffda62.toInt())
        }
    }
    content.addView(label, FrameLayout.LayoutParams(-2, -2))
    val hide = Runnable { label.visibility = View.GONE }
    val store = RecordStore(this)
    val input = RecordInput(this, window.callback)
    fun show(lines: List<String>, brief: Boolean) {
        label.removeCallbacks(hide)
        val dashResult = stop == Stop.DASH && !brief
        val hint = if (brief) recordHint(stop) else null
        val padding = px(if (brief) 14 else 24)
        label.setPadding(padding, px(8), padding, px(8))
        label.maxWidth = px(hint?.maxWidth ?: 1420)
        label.setTextSize(TypedValue.COMPLEX_UNIT_PX, 26f * scale)
        if (brief) {
            // Fit translated captions together. Allow wrapping before text becomes too small for TV.
            val widest = lines.maxOfOrNull { label.paint.measureText(it) } ?: 0f
            val available = label.maxWidth - 2 * padding - px(2)
            if (widest > available) label.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                maxOf(20f * scale, label.textSize * available / widest))
        }
        label.text = lines.joinToString(if (brief || dashResult) "\n" else "     ·     ")
        val position = label.layoutParams as FrameLayout.LayoutParams
        position.gravity = when {
            hint?.left != null -> Gravity.TOP or Gravity.START
            // The top of Penguin's results screen already has Back and the finish banner.
            dashResult -> Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            else -> Gravity.TOP or Gravity.CENTER_HORIZONTAL
        }
        position.topMargin = if (hint == null) px(36) else (bounds.height() - px(900)) / 2 + px(hint.top)
        position.marginStart = hint?.left?.let { (bounds.width() - px(1600)) / 2 + px(it) } ?: 0
        position.bottomMargin = if (dashResult) px(44) else 0
        label.layoutParams = position
        label.visibility = if (lines.isEmpty()) View.GONE else View.VISIBLE
        if (brief) label.postDelayed(hide, 2600)
    }
    val registry = savedStateRegistry
    val state = registry.consumeRestoredStateForKey("records")
    var placements = emptyList<Placement>()
    fun display() {
        val placed = placements.filter { it.rank > 0 }.distinctBy { it.id }
        val lines = placements.map { entry ->
            val (board, value, player) = entry.score
            val prefix = if (stop == Stop.DASH) {
                entry.dashCaption(ui["points"], ui["time"]) + "  " +
                    if (value == entry.best) "" else board.format(value) + "   ·   "
            } else when (player) {
                1 -> ui["buildandbolt-player-one-label"] + "  "
                2 -> ui["buildandbolt-player-two-label"] + "  "
                else -> ""
            }
            val delta = if (board.game == Stop.SKETCH) abs(value - entry.previous).toString()
                else board.format(abs(value - entry.previous))
            val gap = if (board.game == Stop.SKETCH) abs(value - entry.best).toString()
                else board.format(abs(value - entry.best))
            val improvement = if (entry.previous == 0) "" else if (board.timed) "  (−$delta)" else "  (+$delta)"
            prefix + when {
                entry.rank == 1 && (entry.previous == 0 || board.better(value, entry.previous)) ->
                    "★  ${ui["record_new"]}  ${board.format(value)}$improvement"
                value == entry.best -> "★  ${ui["record_best"]}  ${board.format(value)}"
                else -> "${ui["record_best"]}  ${board.format(entry.best)}   ·   ${ui["record_gap"]}  $gap"
            }
        }.toMutableList()
        if (placed.isNotEmpty()) {
            fun row(p: Placement) = store.read(p.score.board).firstOrNull { it.id == p.id }?.player ?: RecordPlayer()
            fun edit(p: Placement) {
                val ranks = if (stop == Stop.DASH) {
                    placements.filter { it.rank > 0 }.joinToString("   ·   ") { it.dashCaption(ui["points"], ui["time"]) }
                } else "#${p.rank}"
                chooseRecordPlayer(ui[stop.labelKey] + "   ·   " + ranks, row(p), store.recent()) { player ->
                    store.assign(placements, p.id, player)
                    display()
                }
            }
            input.editRecord = {
                if (placed.size == 1) edit(placed.first()) else {
                    val players = listOf(ui["buildandbolt-player-one-label"], ui["buildandbolt-player-two-label"])
                    menuChoices(ui["record_name"], players) { edit(placed[it]) }
                }
            }
            val names = placed.joinToString("  ") {
                val name = row(it).label(ui)
                if (stop == Stop.DASH) name else "#${it.rank}  $name"
            }
            lines += "$names    ·    ${ui["record_entry"]}"
        } else input.editRecord = null
        show(lines, brief = false)
    }
    val boards = RecordBoard.forGame(stop)
    val round = RoundObserver(stop, state?.getBoolean("finished") == true, { current ->
        input.editRecord = null
        placements = emptyList()
        show(current.mapNotNull { board ->
            val best = store.read(board).firstOrNull()?.value
            val metric = if (stop == Stop.DASH) ui[if (board.timed) "time" else "points"] + "  " else ""
            if (best != null) "$metric★  ${ui["record_best"]}  ${board.format(best)}" else null
        }, brief = true)
    }, { scores ->
        placements = store.save(scores)
        display()
    })
    // Keep references to this result across rotation, never duplicate the attempt.
    placements = state?.getLongArray("rows")?.toList()?.chunked(7)?.map { a ->
        val board = boards[a[0].toInt()]
        Placement(RoundScore(board, a[1].toInt(), a[2].toInt()), a[3], a[4].toInt(), a[5].toInt(),
            a[6].toInt())
    }.orEmpty()
    registry.registerSavedStateProvider("records") {
        Bundle().apply {
            putBoolean("finished", round.finished)
            putLongArray("rows", placements.flatMap { p ->
                listOf(boards.indexOf(p.score.board).toLong(), p.score.value.toLong(), p.score.player.toLong(),
                    p.id, p.rank.toLong(), p.best.toLong(), p.previous.toLong())
            }.toLongArray())
        }
    }

    // Some views advance their simulation in onDraw. Sample after that draw, including
    // the very last one. No independent animation clock or polling while paused.
    val sample = Runnable {
        if (!isFinishing && !isDestroyed) {
            round.sample(observe)
            if (round.finished && !round.atResult) {
                hide.run()
                input.editRecord = null
            } else if (round.atResult && placements.isNotEmpty() && label.visibility != View.VISIBLE) {
                display()
            }
        }
    }
    val draw = ViewTreeObserver.OnDrawListener { content.post(sample) }
    lifecycle.addObserver(object : DefaultLifecycleObserver {
        override fun onResume(owner: LifecycleOwner) {
            content.viewTreeObserver.addOnDrawListener(draw)
            input.sampleRecords = sample
            window.callback = input
            content.post(sample)
        }
        override fun onPause(owner: LifecycleOwner) {
            // Capture a transition made in the last draw before the app was backgrounded.
            sample.run()
            input.detach()
            content.viewTreeObserver.removeOnDrawListener(draw)
            content.removeCallbacks(sample)
        }
    })
}

/** Intercept long OK before the focused game view or the activity handles it.
 * All other window callbacks and short taps stay with the original game. */
private class RecordInput(
    private val screen: VillageScreen,
    private val delegate: Window.Callback
) : Window.Callback by delegate {
    internal var sampleRecords: Runnable? = null

    internal var editRecord: (() -> Unit)? = null
    private var heldRecordKey: KeyEvent? = null
    private val openRecord = Runnable {
        heldRecordKey = null
        if (screen.hasWindowFocus() && !screen.isFinishing) editRecord?.invoke()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // A result and a fast replay press may arrive in the same frame.
        if (event.action == KeyEvent.ACTION_DOWN) sampleRecords?.run()
        // Only a qualifying result reserves long OK. Deliver an ordinary tap to the
        // game as the original down/up pair, including its controller device ID.
        val down = heldRecordKey
        if (down != null && down.keyCode == event.keyCode && down.deviceId == event.deviceId) {
            if (event.action == KeyEvent.ACTION_UP) {
                screen.window.decorView.removeCallbacks(openRecord)
                heldRecordKey = null
                if (!event.isCanceled && editRecord != null) {
                    if (event.eventTime - down.downTime >= ViewConfiguration.getLongPressTimeout()) {
                        openRecord.run()
                    } else {
                        delegate.dispatchKeyEvent(down)
                        delegate.dispatchKeyEvent(event)
                    }
                }
            }
            return true
        }
        if (editRecord != null && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 &&
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE -> true
                else -> false
            }) {
            heldRecordKey = KeyEvent(event)
            screen.window.decorView.postDelayed(openRecord, ViewConfiguration.getLongPressTimeout().toLong())
            return true
        }
        return delegate.dispatchKeyEvent(event)
    }

    fun detach() {
        sampleRecords = null
        screen.window.decorView.removeCallbacks(openRecord)
        heldRecordKey = null
        if (screen.window.callback === this) screen.window.callback = delegate
    }
}
