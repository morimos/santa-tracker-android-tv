// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.FrameLayout
import com.google.android.apps.santatracker.R
import kotlin.math.roundToInt

/** A single village card stays loaded. The suspended village menu keeps its own focus and scroll. */
@Suppress("ViewConstructor")
internal class RecordGallery(private val screen: VillageActivity, page: Int) : FrameLayout(screen) {
    companion object {
        const val EXTRA_VARIANT = "record_variant"
    }

    private val ui = screen.ui
    private val store = RecordStore(screen)
    private val nav = RecordNavigation(page)
    val selected get() = nav.current.game
    val launchVariant get() = nav.launchVariant
    val pageIndex get() = nav.page
    private val title = resources.getFont(R.font.lobster)
    private val bold = Typeface.create(resources.getFont(R.font.sans), 680, false)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textLocale = ui.locale }
    private val portraits = Array(6) { screen.recordElf(it) }
    private val white = Color.WHITE
    private val gold = 0xffffdc63.toInt()
    private val purple = 0xff351179.toInt()
    private var card: VillageMenuCard? = null
    private var rows = emptyList<RecordEntry>()
    private var subtitle = ""
    private val playHint = "OK   ${ui["play"]}"
    private val browseHints = "← →   ${ui["select"]}       ↓   ${ui["reset"]}       ↩   ${ui["back"]}"
    private val resetHints = "← →   ${ui["select"]}       OK   ${ui["confirm"]}       ↑   ${ui["play"]}       ↩   ${ui["back"]}"

    init {
        isFocusableInTouchMode = true
        descendantFocusability = FOCUS_BLOCK_DESCENDANTS
        clipChildren = false // The raised village card draws its focus ring outside its bounds.
        setDefaultFocusHighlightEnabled(false)
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
            intArrayOf(0xfa5616bf.toInt(), 0xfa2a086c.toInt()))
        setWillNotDraw(false)
        refresh()
    }

    private fun caption(): String = when (selected) {
        Stop.SEARCH -> ui["santasearch_level_" + listOf("museum","lab","mountains","beach")[nav.current.variant]]
        Stop.DASH -> ui[if (nav.current.timed) "time" else "points"]
        Stop.BUILD -> ui[if (nav.current.variant == 0) "buildandbolt-players-selection-one" else "buildandbolt-players-selection-two"]
        Stop.SNOWBALL -> ui[if (nav.current.variant == 0) "snow_quick" else "snow_arena"]
        Stop.DODGE -> "${ui["level"]} ${nav.current.variant}  ·  %"
        else -> ui["points"]
    }

    fun refresh() {
        if (card?.stop != selected) {
            removeAllViews()
            val scale = screen.windowManager.currentWindowMetrics.bounds.let {
                minOf(it.width() / VW.toFloat(), it.height() / VH.toFloat())
            }
            fun px(n: Int) = (n * scale).roundToInt()
            card = VillageMenuCard(screen, selected).also {
                addView(it, LayoutParams(px(414), px(414), Gravity.TOP or Gravity.START).apply {
                    leftMargin = px(206)
                    topMargin = px(174)
                })
                it.visibleInGrid(true)
            }
        }
        subtitle = caption()
        rows = store.read(nav.current)
        syncFocus()
    }

    private fun syncFocus() {
        card?.active(nav.action == RecordAction.PLAY)
        contentDescription = listOf(ui["records_title"], ui[selected.labelKey], subtitle,
            rows.joinToString { it.player.label(ui) + " " + nav.current.format(it.value) },
            ui[when (nav.action) {
                RecordAction.PLAY -> "play"
                RecordAction.CLEAR_BOARD -> "reset"
                RecordAction.CLEAR_ALL -> "record_reset_all_button"
            }]).joinToString(". ")
        invalidate()
    }

    fun move(way: Way): Boolean {
        val old = nav.page
        if (!nav.move(way)) return false
        if (old == nav.page) syncFocus() else refresh()
        return true
    }

    fun back(): Boolean = nav.back().also { if (it) syncFocus() }

    fun confirm(play: (Stop) -> Unit) {
        val board = nav.current
        if (nav.action == RecordAction.PLAY) return play(selected)
        val all = nav.action == RecordAction.CLEAR_ALL
        val question = if (all) ui["record_reset_all"] else
            ui[board.game.labelKey] + " · " + subtitle + "\n" + ui["record_reset"]
        screen.menuChoices(question, listOf(ui["cancel"], ui["delete"])) { answer ->
            if (answer == 1) {
                if (all) store.clearAll() else store.clear(board)
                nav.back()
                refresh()
            }
        }
    }

    private fun panel(c: Canvas, x: Float, y: Float, w: Float, h: Float, color: Int) {
        paint.color = color
        c.drawRoundRect(x, y, x + w, y + h, 32f, 32f, paint)
    }

    private fun text(c: Canvas, value: String, x: Float, y: Float, width: Float, size: Float,
                     color: Int = white, font: Typeface = bold, align: Paint.Align = Paint.Align.CENTER) {
        paint.typeface = font
        paint.textSize = size
        paint.textAlign = align
        paint.color = color
        paint.fitLabel(value, width)
        c.drawText(value, x, y - (paint.ascent() + paint.descent()) / 2f, paint)
    }

    private fun button(c: Canvas, x: Float, w: Float, action: RecordAction, value: String) {
        val active = action == nav.action
        if (active) panel(c, x - 5f, 695f, w + 10f, 91f, white)
        panel(c, x, 700f, w, 81f, if (active) 0xffe60058.toInt() else 0xff582ba6.toInt())
        text(c, value, x + w/2, 740f, w-54f, 33f)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.save()
        canvas.scale(width / VW.toFloat(), height / VH.toFloat())
        text(canvas, ui["records_title"], 800f, 92f, 990f, 76f, white, title)
        text(canvas, "${nav.page + 1} / ${nav.boards.size}", 1370f, 95f, 200f, 32f, gold)
        val browsing = nav.action == RecordAction.PLAY
        if (browsing) {
            text(canvas, "◀", 118f, 380f, 60f, 44f)
            text(canvas, "▶", 704f, 380f, 60f, 44f)
            text(canvas, playHint, 413f, 636f, 470f, 36f, gold)
        }
        panel(canvas, 775f, 160f, 695f, 492f, purple)
        text(canvas, "★   $subtitle", 1122f, 204f, 610f, 36f, gold)
        for (i in 0..4) {
            val row = rows.getOrNull(i)
            val y = 282f + i * 79f
            panel(canvas, 797f, y - 36f, 650f, 72f, if (i == 0) 0xff6435b1.toInt() else 0x14ffffff)
            text(canvas, (i+1).toString(), 850f, y, 52f, 32f, if (i == 0) gold else white)
            if (row == null) {
                text(canvas, "—", 1386f, y, 90f, 34f, 0x99ffffff.toInt())
                continue
            }
            portraits.getOrNull(row.player.elf)?.let {
                val w = 32 * it.intrinsicWidth / it.intrinsicHeight
                it.setBounds(915-w, y.toInt()-32, 915+w, y.toInt()+32)
                it.draw(canvas)
            }
            text(canvas, row.player.label(ui), 962f, y, 241f, 32f, white, bold, Paint.Align.LEFT)
            text(canvas, nav.current.format(row.value), 1412f, y, 190f, 34f, gold, bold, Paint.Align.RIGHT)
        }
        // The card itself starts the game. Down moves to a separate row of reset actions.
        button(canvas, 160f, 506f, RecordAction.CLEAR_BOARD, ui["reset"])
        button(canvas, 869f, 506f, RecordAction.CLEAR_ALL, ui["record_reset_all_button"])
        text(canvas, if (browsing) browseHints else resetHints, 800f, 835f, 1380f, 28f)
        canvas.restore()
    }
}
