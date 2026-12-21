// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.graphics.text.LineBreaker
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.Window
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentDialog
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.android.apps.santatracker.R
import kotlin.math.roundToInt

internal val villageActionInk = ColorStateList(
    arrayOf(intArrayOf(android.R.attr.state_focused), intArrayOf()),
    intArrayOf(0xff351179.toInt(), Color.WHITE)
)

/** Round the row once, then use whole rows for both measurement and focus scrolling. */
internal class OptionRows(val rowHeight: Int) {
    val pageHeight = 6 * rowHeight

    fun scrollDelta(scrollY: Int, targetY: Int): Int {
        val rowTop = maxOf(0, targetY / rowHeight) * rowHeight
        val first = scrollY / rowHeight * rowHeight
        val minimum = maxOf(0, rowTop + rowHeight - pageHeight)
        return first.coerceIn(minimum, rowTop) - scrollY
    }
}

/** Keep the village menu beneath this modal intact, including its current tile and scroll offset. */
private class OptionsPanel(private val screen: VillageScreen, choices: Boolean = false) : DefaultLifecycleObserver {
    val dialog = ComponentDialog(screen, android.R.style.Theme_Material_Dialog_Alert)
    private val bounds = screen.windowManager.currentWindowMetrics.bounds
    private val scale = minOf(bounds.width() / 1600f, bounds.height() / 900f)
    fun px(size: Int) = (size * scale).roundToInt()

    private val sans = screen.resources.getFont(R.font.sans)
    private val bold = Typeface.create(sans, 650, false)
    private val panel = LinearLayout(screen).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(px(32), px(22), px(32), px(22))
        background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xff5115b9.toInt(), 0xff30097e.toInt())).apply {
            cornerRadius = px(42).toFloat()
            setStroke(px(3), 0x55ffffff)
        }
    }
    val body = LinearLayout(screen).apply { orientation = LinearLayout.VERTICAL }
    val options = OptionRows(px(86))
    val scroll = object : ScrollView(screen) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val limit = if (choices) options.pageHeight else px(552)
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(limit, MeasureSpec.AT_MOST))
        }

        override fun computeScrollDeltaToGetChildRectOnScreen(rect: Rect): Int =
            if (choices) options.scrollDelta(scrollY, rect.top) else super.computeScrollDeltaToGetChildRectOnScreen(rect)
    }.apply {
        isScrollbarFadingEnabled = false
        isSmoothScrollingEnabled = false
        isFocusable = false
        setPadding(px(14), 0, px(14), 0)
        addView(body, MATCH_PARENT, WRAP_CONTENT)
    }

    fun label(value: String, size: Int, font: Typeface = sans) = TextView(screen).apply {
        text = value
        typeface = font
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_PX, size * scale)
    }

    fun heading(value: String) = label(value, 50, screen.resources.getFont(R.font.lobster)).apply {
        setPadding(px(8), 0, px(8), px(18))
    }

    fun button(value: String, action: () -> Unit) = label(value, 33, bold).apply {
        setTextColor(villageActionInk)
        minHeight = px(72)
        // Leave room for tall fallback fonts on Android TV 11.
        setPadding(px(24), px(3), px(24), px(3))
        maxLines = 2
        setAutoSizeTextTypeUniformWithConfiguration(px(16), px(33), 1, TypedValue.COMPLEX_UNIT_PX)
        isFocusableInTouchMode = true
        setDefaultFocusHighlightEnabled(false)
        background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), GradientDrawable().apply {
                cornerRadius = px(24).toFloat()
                setColor(Color.WHITE)
            })
        }
        setOnClickListener { action() }
    }

    fun show(width: Int, title: String?, footer: View, initial: View, move: (Int) -> Unit) {
        if (screen.isFinishing || screen.isDestroyed) return
        if (title != null) panel.addView(heading(title))
        panel.addView(scroll, MATCH_PARENT, WRAP_CONTENT)
        panel.addView(footer, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
            topMargin = px(14)
        })
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setDimAmount(.5f)
        dialog.setContentView(panel)
        // An opening OK press may still be held. Activate only on release of a fresh press here.
        var pressed = KeyEvent.KEYCODE_UNKNOWN
        dialog.setOnKeyListener { _, code, event ->
            val down = event.action == KeyEvent.ACTION_DOWN
            if (down) screen.onUserInteraction()
            when (code) {
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> if (down) move(code)
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE,
                KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BACK ->
                    if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) dialog.dismiss()
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                    if (down && event.repeatCount == 0) pressed = code
                    if (event.action == KeyEvent.ACTION_UP && pressed == code) {
                        pressed = KeyEvent.KEYCODE_UNKNOWN
                        if (!event.isCanceled) dialog.currentFocus?.performClick()
                    }
                }
                else -> return@setOnKeyListener false
            }
            true
        }
        screen.lifecycle.addObserver(this)
        dialog.setOnDismissListener { screen.lifecycle.removeObserver(this) }
        dialog.show()
        dialog.window?.setLayout(px(width), WRAP_CONTENT)
        initial.requestFocus()
    }

    override fun onDestroy(owner: LifecycleOwner) = dialog.dismiss()
}

internal fun VillageScreen.menuChoices(
    title: String, items: List<String>, initial: Int = 0, pageJump: Boolean = false,
    keepList: Boolean = false, action: (Int) -> Unit
) {
    if (items.isEmpty()) return
    with(OptionsPanel(this, choices = true)) {
        val rows = items.mapIndexed { index, text ->
            button(text) {
                // Reading a notice leaves its list in place, including the scroll position.
                if (!keepList) dialog.dismiss()
                action(index)
            }.also { body.addView(it, MATCH_PARENT, options.rowHeight) }
        }
        val jump = if (pageJump) "    ↔ 5" else ""
        val hint = label("↕$jump     OK  ${ui["select"]}     ↩  ${ui["back"]}", 28)
        show(820, title, hint, rows[initial.coerceIn(rows.indices)]) { code ->
            val delta = when (code) {
                KeyEvent.KEYCODE_DPAD_UP -> -1
                KeyEvent.KEYCODE_DPAD_DOWN -> 1
                KeyEvent.KEYCODE_DPAD_LEFT -> if (pageJump) -5 else 0
                else -> if (pageJump) 5 else 0
            }
            val index = body.indexOfChild(dialog.currentFocus)
            rows[(index + delta).coerceIn(rows.indices)].requestFocus()
        }
    }
}

internal fun VillageScreen.menuMessage(title: String, message: String, close: String) {
    with(OptionsPanel(this)) {
        body.addView(heading(title))
        body.addView(label(message, 30).apply {
            gravity = Gravity.START
            breakStrategy = LineBreaker.BREAK_STRATEGY_SIMPLE
            setLineSpacing(0f, 1.12f)
        })
        val done = button(if (close == "OK") close else "OK   $close") { dialog.dismiss() }
        val controls = LinearLayout(this@menuMessage).apply {
            gravity = Gravity.CENTER
            addView(label("↑ ↓     ·     ← →   " + ui["pages"], 27), LinearLayout.LayoutParams(px(470), WRAP_CONTENT))
            addView(done, LinearLayout.LayoutParams(px(450), WRAP_CONTENT))
        }
        show(1060, null, controls, done) { code ->
            val page = scroll.height - px(64)
            val distance = when (code) {
                KeyEvent.KEYCODE_DPAD_UP -> -px(100)
                KeyEvent.KEYCODE_DPAD_DOWN -> px(100)
                KeyEvent.KEYCODE_DPAD_LEFT -> -page
                else -> page
            }
            scroll.smoothScrollBy(0, distance)
        }
    }
}
