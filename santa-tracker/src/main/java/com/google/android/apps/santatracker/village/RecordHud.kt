// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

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
    val store = RecordStore(this)
    fun show(lines: List<String>, brief: Boolean) {
        label.removeCallbacks(hide)
        label.text = lines.joinToString(if (brief) "\n" else "     ·     ")
        val position = label.layoutParams as FrameLayout.LayoutParams
        position.gravity = Gravity.TOP or if (brief) Gravity.START else Gravity.CENTER_HORIZONTAL
        position.marginStart = if (brief) px(48) else 0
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
            val prefix = when (player) {
                1 -> ui["buildandbolt-player-one-label"] + "  "
                2 -> ui["buildandbolt-player-two-label"] + "  "
                else -> ""
            }
            val delta = board.format(abs(value - entry.previous))
            val gap = board.format(abs(value - entry.best))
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
                chooseRecordPlayer(ui[stop.labelKey] + "   ·   #${p.rank}", row(p), store.recent()) { player ->
                    store.assign(placements, p.id, player)
                    display()
                }
            }
            editRecord = {
                if (placed.size == 1) edit(placed.first()) else {
                    val players = listOf(ui["buildandbolt-player-one-label"], ui["buildandbolt-player-two-label"])
                    menuChoices(ui["record_entry"], players) { edit(placed[it]) }
                }
            }
            val names = placed.joinToString("  ") {
                "#${it.rank}  " + row(it).label(ui)
            }
            lines += "$names    ·    ${ui["journey_map_hold"]}  ·  ${ui["record_entry"]}"
        } else editRecord = null
        show(lines, brief = false)
    }
    val boards = RecordBoard.forGame(stop)
    val round = RoundObserver(stop, state?.getBoolean("finished") == true, { current ->
        editRecord = null
        placements = emptyList()
        show(current.mapNotNull { board ->
            val best = store.read(board).firstOrNull()?.value
            if (best != null) "★  ${ui["record_best"]}  ${board.format(best)}" else null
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
                editRecord = null
            } else if (round.atResult && placements.isNotEmpty() && label.visibility != View.VISIBLE) {
                display()
            }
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
