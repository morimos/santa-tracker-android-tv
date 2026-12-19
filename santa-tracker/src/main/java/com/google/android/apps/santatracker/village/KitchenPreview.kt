/* Licensed under Apache-2.0.
 * Native TV adaptation of Google Santa Tracker Web, Copyright 2020 Google LLC.
 * Original sources, modifications and credits are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.app.Dialog
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.Window
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import com.google.android.apps.santatracker.R
import kotlin.math.roundToInt

/** Leave the kitchen card selected while its local illustration is open. */
internal fun VillageScreen.kitchenPreview(card: Stop) {
    require(card in kitchenPreviews)
    val bounds = windowManager.currentWindowMetrics.bounds
    val scale = minOf(bounds.width().toFloat() / VW, bounds.height().toFloat() / VH)
    fun px(size: Int) = (scale * size).roundToInt()
    fun box(top: Int, height: Int, width: Int = 855) =
        FrameLayout.LayoutParams(px(width), px(height), Gravity.TOP or Gravity.CENTER_HORIZONTAL)
            .apply { topMargin = px(top) }
    fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = px(radius).toFloat()
    }

    val dialog = Dialog(this)
    dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
    dialog.window?.apply {
        setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        setDimAmount(.65f)
    }
    val panel = FrameLayout(this).apply {
        background = rounded(Color.WHITE, 32)
        clipToOutline = true
    }
    val illustration = assets.open("dorf/" + card.asset + "_preview.png").use {
        requireNotNull(BitmapFactory.decodeStream(it))
    }
    panel.addView(ImageView(this).apply {
        setImageBitmap(illustration)
        scaleType = ImageView.ScaleType.FIT_CENTER
        importantForAccessibility = ImageView.IMPORTANT_FOR_ACCESSIBILITY_NO
    }, box(0, 508))
    fun caption(value: String, size: Int, font: Int, lines: Int) = TextView(this).apply {
        text = value
        maxLines = lines
        includeFontPadding = false
        setPadding(0, 0, 0, 0)
        typeface = resources.getFont(font)
        setTextColor(0xff12385b.toInt())
        gravity = Gravity.CENTER
        setAutoSizeTextTypeUniformWithConfiguration(px(14), px(size), 1, TypedValue.COMPLEX_UNIT_PX)
    }
    panel.addView(caption(ui["preview"], 26, R.font.sans, 1), box(517, 40, 790))
    panel.addView(caption(ui[card.labelKey], 46, R.font.lobster, 2), box(551, 96, 803))
    val close = Button(this).apply {
        isAllCaps = false
        text = ui["back_kitchen"]
        maxLines = 1
        includeFontPadding = false
        setPadding(px(12), 0, px(12), 0)
        typeface = resources.getFont(R.font.sans)
        setAutoSizeTextTypeUniformWithConfiguration(px(18), px(28), 1, TypedValue.COMPLEX_UNIT_PX)
        setTextColor(Color.WHITE)
        background = rounded(0xffca004a.toInt(), 36)
        setOnClickListener { dialog.dismiss() }
    }
    panel.addView(close, box(661, 72, 462))
    dialog.setContentView(panel)
    dialog.setOnKeyListener { _, code, event ->
        if (code != KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) false else {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) dialog.dismiss()
            true
        }
    }
    dialog.show()
    dialog.window?.setLayout(px(855), px(760))
    close.requestFocus()
}
