/* Licensed under Apache-2.0.
 * Native TV adaptation of Google Santa Tracker Web, Copyright 2020 Google LLC.
 * See static/src/elements/santa-cardnav.js and santa-cardnav.scss. */
package com.google.android.apps.santatracker.village

import android.animation.ValueAnimator
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Bundle
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import com.google.android.apps.santatracker.R
import kotlin.math.roundToInt

/** Only visible changes on a clock tick or sound toggle need a new header frame. */
internal class VillageMenuHeader(private var clock: String, private var muted: Boolean) {
    fun update(clock: String, muted: Boolean): Boolean {
        if (this.clock == clock && this.muted == muted) return false
        this.clock = clock
        this.muted = muted
        return true
    }
}

/** A separate focus scope. Launching an activity leaves this grid and the village beneath it intact. */
@android.annotation.SuppressLint("ViewConstructor")
internal class VillageMenu(
    private val screen: VillageActivity,
    private val village: DorfView,
    saved: Bundle?,
    private val activate: (Stop) -> Unit,
    options: () -> Unit,
    private val debugTools: () -> Unit,
    action: (VillageMenuAction) -> Unit
) : FrameLayout(screen) {
    private enum class Header(val stop: Stop?) {
        CLOSE(Stop.MENU), SOUND(Stop.SOUND), OPTIONS(null), CLOCK(Stop.CLOCK)
    }

    private val optionsPress = VillageMapPress()
    private val grid = VillageMenuGrid(
        saved?.getString("tile")?.let(Stop::valueOf) ?: village.model.focus,
        saved?.getInt("column", -1),
        saved?.getString("action")?.let(VillageMenuAction::valueOf)
    )
    private var header = saved?.getString("header")?.let(Header::valueOf)
    private var firstRow = saved?.getInt("firstRow") ?: (grid.focused.row - 2).coerceAtLeast(0)
    private val scale = village.layoutParams.width.toFloat() / VW
    private val cards = grid.tiles.associate { it.stop to VillageMenuCard(screen, it.stop) }
    private val controls = Header.values().associateWith { View(screen) }
    private val footer = FrameLayout(screen)
    private val links = VillageMenuAction.values().associateWith { TextView(screen) }
    private val rows = FrameLayout(screen)
    private val interpolator = DecelerateInterpolator()
    private val caption = screen.ui["menu_options"].uppercase(screen.ui.locale)
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(resources.getFont(R.font.sans), 700, false)
        textLocale = screen.ui.locale
        textSize = 22f
        letterSpacing = .08f
        textSize *= minOf(1f, 179f / measureText(caption))
    }
    private val labelWidth = ink.measureText(caption)
    private var covered = false
    private var visible = false
    private val preview = VillageCardPreview()
    private val previewBounds = Rect()
    private val previewTick = Runnable { schedulePreview(reset = false) }
    private val headerState = VillageMenuHeader(village.menuClockText, village.audio.muted)
    // Keep clock rolls and button motion out of the full-screen menu's display list.
    private val headerStrip = object : View(screen) {
        override fun onDraw(canvas: Canvas) {
            canvas.save()
            canvas.scale(scale, scale)
            if (village.chrome(canvas, header?.stop) && !covered) postInvalidateOnAnimation()
            canvas.restore()
        }
    }

    private fun px(value: Int) = (value * scale).roundToInt()

    private fun box(x: Int, y: Int, w: Int, h: Int) =
        LayoutParams(px(w), px(h), Gravity.TOP or Gravity.START).apply {
            leftMargin = px(x)
            topMargin = px(y)
        }

    init {
        layoutDirection = LAYOUT_DIRECTION_LTR
        setBackgroundColor(0xf24803b8.toInt())
        headerStrip.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(headerStrip, box(0, 0, VW, 94))
        // Clip the scroll window, but leave the raised card and its white outline intact.
        val window = FrameLayout(screen)
        window.clipBounds = Rect(0, 0, px(VW), px(VH - 94))
        addView(window, box(0, 94, VW, VH - 94))
        rows.clipChildren = false
        rows.clipToPadding = false
        window.addView(rows, box(0, 0, VW, grid.rowCount * 220 + 16))
        rows.translationY = -px(firstRow * 220).toFloat()
        for (tile in grid.tiles) {
            val card = cards.getValue(tile.stop)
            rows.addView(card, box(150 + tile.column * 220, 16 + tile.row * 220, tile.span * 220 - 20, 200))
            card.setOnFocusChangeListener { _, focused ->
                if (focused) {
                    grid.select(tile.stop)
                    header = null
                    reveal()
                    highlight()
                }
            }
            card.setOnClickListener {
                schedulePreview()
                if (tile.stop in collectionCards) card.requestFocusFromTouch() else card.requestFocus()
                activate(tile.stop)
            }
        }
        for ((key, button) in controls) {
            button.isFocusable = true
            button.setDefaultFocusHighlightEnabled(false)
            button.isSoundEffectsEnabled = false
            button.contentDescription = key.stop?.let(village::headerLabel) ?: screen.ui["menu_options"]
            button.setOnFocusChangeListener { _, focused ->
                if (focused) {
                    if (grid.action != null) grid.select(grid.focused.stop)
                    header = key
                    highlight()
                }
            }
            button.setOnClickListener {
                schedulePreview()
                button.requestFocus()
                if (key.stop == null) options() else activate(key.stop)
            }
            addView(button, when (key) {
                Header.CLOSE -> box(76, 24, 48, 48)
                Header.SOUND -> box(138, 24, 48, 48)
                Header.OPTIONS -> box(674, 24, 252, 48)
                Header.CLOCK -> box(1305, 14, 224, 68)
            })
        }
        addFooter(action)
        loadWindow()
        if (saved == null && ValueAnimator.areAnimatorsEnabled()) {
            var delay = 0L
            for (tile in grid.tiles) {
                if (tile.row !in firstRow..firstRow + 3) continue
                val card = cards.getValue(tile.stop)
                card.alpha = 0f
                card.translationY = px(32).toFloat()
                card.animate().alpha(1f).translationY(0f).setStartDelay(delay)
                    .setDuration(200).setInterpolator(interpolator).start()
                delay += 18L
            }
        }
    }

    private fun addFooter(action: (VillageMenuAction) -> Unit) {
        // The last full row ends at y=750. Keep it visible when the footer opens.
        footer.setBackgroundColor(0xff3a068d.toInt())
        footer.visibility = if (grid.action != null) VISIBLE else GONE
        addView(footer, box(0, 766, VW, VH - 766))
        val ui = screen.ui
        val language = ui.locale.getDisplayName(ui.locale).replaceFirstChar { it.titlecase(ui.locale) }
        for ((key, link) in links) {
            link.text = when (key) {
                VillageMenuAction.LANGUAGE -> ui["language"] + " · " + language
                VillageMenuAction.FAMILY -> ui["scene_family"]
                VillageMenuAction.CREDITS -> ui["credits"]
            }
            link.textLocale = ui.locale
            link.typeface = resources.getFont(R.font.sans)
            link.setTextColor(villageActionInk)
            link.maxLines = 2
            link.setPadding(px(12), 0, px(12), 0)
            link.setAutoSizeTextTypeUniformWithConfiguration(px(20), px(29), 1, TypedValue.COMPLEX_UNIT_PX)
            link.gravity = Gravity.CENTER
            link.isFocusable = true
            link.setDefaultFocusHighlightEnabled(false)
            link.isSoundEffectsEnabled = false
            link.background = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_focused), GradientDrawable().apply {
                    cornerRadius = px(20).toFloat()
                    setColor(Color.WHITE)
                })
            }
            link.setOnFocusChangeListener { _, focused ->
                if (focused) {
                    header = null
                    grid.select(key)
                    highlight()
                }
            }
            link.setOnClickListener {
                link.requestFocus()
                action(key)
            }
            footer.addView(link, box(150 + key.ordinal * 400, 27, 375, 80))
        }
        val santa = ImageView(screen)
        santa.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        santa.setImageBitmap(screen.assets.open("dorf/santa-menu.png").use { BitmapFactory.decodeStream(it) })
        footer.addView(santa, box(1359, 7, 91, 119))
    }

    fun save() = Bundle().apply {
        putString("tile", grid.focused.stop.name)
        putInt("column", grid.preferredColumn)
        putString("action", grid.action?.name)
        putString("header", header?.name)
        putInt("firstRow", firstRow)
    }

    private fun selected(): View = header?.let(controls::getValue) ?: grid.action?.let(links::getValue)
        ?: cards.getValue(grid.focused.stop)

    fun focusSelection() {
        selected().requestFocus()
        highlight()
    }

    private fun highlight() {
        schedulePreview()
        val inGrid = header == null && grid.action == null
        for ((stop, card) in cards) card.active(inGrid && stop == grid.focused.stop)
        footer.visibility = if (grid.action != null) VISIBLE else GONE
        headerStrip.invalidate()
        invalidate()
    }

    // Wake only at the two preview boundaries. The selected card retains its outline and lift.
    private fun schedulePreview(reset: Boolean = true) {
        removeCallbacks(previewTick)
        val now = SystemClock.uptimeMillis()
        val enabled = visible && !covered && grid.action == null && hasWindowFocus() && ValueAnimator.areAnimatorsEnabled()
        val previous = preview.stop
        if (reset || !enabled) {
            preview.reset(now)
        } else {
            val focus = if (header == null) grid.focused.stop else null
            preview.update(now, focus, enabled) { stop ->
                val card = cards.getValue(stop)
                // The grid loads an extra row for scrolling. Exclude clipped or still loading cards.
                card.canPreview && card.getLocalVisibleRect(previewBounds) &&
                    previewBounds.contains(0, 0, card.width, card.height)
            }
        }
        if (previous != preview.stop) {
            previous?.let { cards.getValue(it).preview(false) }
            preview.stop?.let { cards.getValue(it).preview(true) }
        }
        if (enabled) postDelayed(previewTick, preview.nextAt - now)
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        visible = isVisible
        schedulePreview()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        if (!hasWindowFocus) optionsPress.cancel()
        super.onWindowFocusChanged(hasWindowFocus)
        schedulePreview()
    }

    override fun onDetachedFromWindow() {
        visible = false
        schedulePreview()
        super.onDetachedFromWindow()
    }

    fun syncHeader() {
        for ((key, button) in controls) {
            val label = village.headerLabel(key.stop ?: continue)
            if (button.contentDescription != label) button.contentDescription = label
        }
        if (headerState.update(village.menuClockText, village.audio.muted) && !covered) headerStrip.invalidate()
    }

    fun cover(value: Boolean) {
        if (covered == value) return
        covered = value
        if (!covered) headerStrip.invalidate()
        schedulePreview()
        loadWindow()
    }

    private fun loadWindow(previous: Int = firstRow) {
        for (tile in grid.tiles) {
            val card = cards.getValue(tile.stop)
            val shown = tile.row in firstRow..firstRow + 3
            card.importantForAccessibility = if (shown) IMPORTANT_FOR_ACCESSIBILITY_YES else IMPORTANT_FOR_ACCESSIBILITY_NO
            // Keep the outgoing row painted until it has scrolled out of the window.
            card.visibleInGrid(!covered && (shown || tile.row in previous..previous + 3))
        }
    }

    private fun reveal() {
        val next = firstRow.coerceIn(grid.focused.row - 2, grid.focused.row)
        if (next == firstRow) return
        val previous = firstRow
        firstRow = next
        rows.animate().cancel()
        val offset = -px(firstRow * 220).toFloat()
        if (ValueAnimator.areAnimatorsEnabled()) {
            loadWindow(previous)
            rows.animate().translationY(offset).setDuration(170).setInterpolator(interpolator)
                .withEndAction { loadWindow() }.start()
        } else {
            loadWindow()
            rows.translationY = offset
        }
    }

    private fun move(way: Way) {
        val top = header
        if (top != null) {
            val target = when (way) {
                Way.DOWN -> cards.getValue(grid.focused.stop)
                Way.LEFT, Way.RIGHT -> {
                    val step = if (way == Way.LEFT) -1 else 1
                    val key = Header.values().getOrNull(top.ordinal + step) ?: return
                    controls.getValue(key)
                }
                Way.UP -> return
            }
            target.requestFocus()
        } else if (grid.move(way)) {
            selected().requestFocus()
        } else if (way == Way.DOWN && grid.enterFooter()) {
            footer.visibility = VISIBLE
            selected().requestFocus()
        } else if (way == Way.UP) {
            controls.getValue(Header.OPTIONS).requestFocus()
        } else return
        village.audio.focus(if (header == null && grid.action == null) grid.focused.stop else null)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (screen.openingGame) return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN) schedulePreview()
        val way = when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> Way.LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> Way.RIGHT
            KeyEvent.KEYCODE_DPAD_UP -> Way.UP
            KeyEvent.KEYCODE_DPAD_DOWN -> Way.DOWN
            else -> null
        }
        if (way != null) {
            optionsPress.cancel()
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount % 4 == 0) move(way)
            return true
        }
        when (event.keyCode) {
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> {
                if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) activate(Stop.MENU)
                return true
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_BUTTON_A -> {
                // Only debug builds distinguish a tap from a hold on the Options header.
                if (JourneyTime.hasControls && header == Header.OPTIONS &&
                    event.keyCode != KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
                    if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                        optionsPress.begin(event.keyCode, event.deviceId, event.eventTime)
                    } else if (optionsPress.matches(event.keyCode, event.deviceId)) {
                        when {
                            event.isCanceled -> optionsPress.cancel()
                            event.isLongPress && optionsPress.hold() -> debugTools()
                            event.action == KeyEvent.ACTION_UP ->
                                if (optionsPress.release(event.eventTime)) debugTools() else selected().performClick()
                        }
                    }
                } else if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                    selected().performClick()
                }
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.save()
        canvas.scale(scale, scale)
        // The native app is already installed. Use the Web install slot for TV options.
        val focused = header == Header.OPTIONS
        ink.style = if (focused) Paint.Style.FILL else Paint.Style.STROKE
        ink.strokeWidth = 2f
        ink.color = if (focused) Color.WHITE else 0x83ffffff.toInt()
        canvas.drawRoundRect(674f, 21f, 926f, 75f, 27f, 27f, ink)
        ink.style = Paint.Style.STROKE
        ink.color = if (focused) 0xff351179.toInt() else Color.WHITE
        ink.strokeWidth = 2f
        val left = 800f - (labelWidth + 32f) / 2f
        for (i in 0..2) {
            val y = 42f + i * 6f
            val x = left + if (i == 1) 13f else 5f
            canvas.drawLine(left, y, x - 2f, y, ink)
            canvas.drawCircle(x, y, 2f, ink)
            canvas.drawLine(x + 2f, y, left + 18f, y, ink)
        }
        ink.style = Paint.Style.FILL
        canvas.drawText(caption, left + 32f, 48f - (ink.ascent() + ink.descent()) / 2f, ink)
        if (header == null && grid.action == null && grid.focused.row == grid.rowCount - 1) {
            // Signal the final Down step below the three remaining cards.
            val x = 250f + grid.focused.column * 220f
            ink.strokeWidth = 4f
            canvas.drawLine(x - 11f, 798f, x, 808f, ink)
            canvas.drawLine(x, 808f, x + 11f, 798f, ink)
        }
        canvas.restore()
    }
}
