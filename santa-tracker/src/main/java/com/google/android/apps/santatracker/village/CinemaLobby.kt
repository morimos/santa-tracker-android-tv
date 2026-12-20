// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.graphics.Color
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.widget.FrameLayout
import android.widget.TextView
import com.google.android.apps.santatracker.R
import kotlin.math.roundToInt

internal const val FROM_CINEMA = "fromCinema"

// Each editor can also be opened from the village. Keep its usual labels in that case.
internal fun android.content.Context.studioReturn(normal: String, cinema: String = "back_cinema") =
    if (this is VillageScreen && intent.getBooleanExtra(FROM_CINEMA, false)) cinema else normal

internal val pictureStudios = linkedMapOf(
    Stop.ELF to MakerActivity::class.java, Stop.SELFIE to SelfieActivity::class.java,
    Stop.POSTCARD to PostcardStudioActivity::class.java, Stop.CANVAS to CanvasActivity::class.java,
    Stop.GIVING to GivingActivity::class.java, Stop.SNOWBOX to SnowboxActivity::class.java
)

/** The same illustrated cards as the village, with no gallery access or personal previews. */
@android.annotation.SuppressLint("ViewConstructor")
internal class CinemaLobby(
    screen: VillageScreen, program: CinemaProgram, message: String, initial: Int,
    open: (Stop) -> Unit
) : FrameLayout(screen) {
    private val scale = screen.windowManager.currentWindowMetrics.bounds.let {
        minOf(it.width() / VW.toFloat(), it.height() / VH.toFloat())
    }
    private fun px(value: Int) = (value * scale).roundToInt()
    private fun box(x: Int, y: Int, w: Int, h: Int) =
        LayoutParams(px(w), px(h), Gravity.CENTER).apply { leftMargin = px(x); topMargin = px(y) }

    private val cards = pictureStudios.keys.map { VillageMenuCard(screen, it) }
    var selected = initial.coerceIn(cards.indices)
        private set

    init {
        val ui = screen.ui
        setBackgroundColor(0xff3a078e.toInt())
        layoutDirection = LAYOUT_DIRECTION_LTR
        fun label(text: String, y: Int, size: Int, heading: Boolean = false) {
            addView(TextView(screen).apply {
                this.text = text
                setTextColor(Color.WHITE)
                typeface = resources.getFont(if (heading) R.font.lobster else R.font.sans)
                gravity = Gravity.CENTER
                maxLines = 2
                setAutoSizeTextTypeUniformWithConfiguration(px(16), px(size), 1, TypedValue.COMPLEX_UNIT_PX)
            }, box(0, y, 1390, if (heading) 106 else 78))
        }
        label(ui[program.card.labelKey], -365, 64, true)
        label(message, -282, 29)
        cards.forEachIndexed { index, card ->
            val stop = pictureStudios.keys.elementAt(index)
            card.setOnFocusChangeListener { _, focused ->
                if (focused) selected = index
                card.active(focused)
            }
            card.setOnClickListener { open(stop) }
            card.visibleInGrid(true)
            addView(card, box((index % 3 - 1) * 311, -90 + index / 3 * 281, 246, 246))
        }
        label("OK   " + ui["cinema_create"] + "      ·      " + ui["back"], 375, 26)
        cards[selected].requestFocus()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val next = when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> if (selected % 3 > 0) selected - 1 else selected
            KeyEvent.KEYCODE_DPAD_RIGHT -> if (selected % 3 < 2) selected + 1 else selected
            KeyEvent.KEYCODE_DPAD_UP -> selected - 3
            KeyEvent.KEYCODE_DPAD_DOWN -> selected + 3
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) cards[selected].performClick()
                return true
            }
            else -> return super.dispatchKeyEvent(event)
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount % 4 == 0) cards.getOrNull(next)?.requestFocus()
        return true
    }
}
