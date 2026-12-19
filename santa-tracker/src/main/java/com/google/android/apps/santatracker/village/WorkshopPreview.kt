/* Licensed under Apache-2.0.
 * Native TV adaptation of Google Santa Tracker Web, Copyright 2020 Google LLC.
 * Original sources, modifications and credits are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.app.Activity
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

/** Keep the original illustration intact and put the TV controls below it. */
internal fun Activity.workshopPreview(stop: Stop): Dialog {
    val hint = when (stop) {
        Stop.PRESENT -> R.string.toy_present_hint
        Stop.EXPRESS -> R.string.toy_express_hint
        Stop.SNOWBALL -> R.string.toy_snowball_hint
        else -> error("No workshop preview for $stop")
    }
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
    val ink = 0xff12385b.toInt()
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
    val illustration = assets.open("dorf/" + stop.asset + "_preview.png").use {
        requireNotNull(BitmapFactory.decodeStream(it))
    }
    panel.addView(ImageView(this).apply {
        setImageBitmap(illustration)
        scaleType = ImageView.ScaleType.FIT_XY
    }, box(0, 508))
    fun line(value: String, size: Int) = TextView(this).apply {
        text = value
        typeface = resources.getFont(R.font.sans)
        setTextSize(TypedValue.COMPLEX_UNIT_PX, scale * size)
        setTextColor(ink)
        gravity = Gravity.CENTER
    }
    panel.addView(line(getString(R.string.toy_preview), 21).apply {
        background = rounded(ink, 24)
        setTextColor(Color.WHITE)
    }, box(22, 46, 352))
    panel.addView(line(stop.label, 52).apply {
        typeface = resources.getFont(R.font.lobster)
    }, box(513, 76))
    panel.addView(line(getString(hint), 24), box(588, 42, 821))
    val close = Button(this).apply {
        isAllCaps = false
        setText(R.string.toy_return)
        setTextColor(Color.WHITE)
        typeface = resources.getFont(R.font.sans)
        setTextSize(TypedValue.COMPLEX_UNIT_PX, scale * 25)
        background = rounded(0xffca004a.toInt(), 36)
        setOnClickListener { dialog.dismiss() }
    }
    panel.addView(close, box(650, 72, 336))
    dialog.setContentView(panel)
    dialog.setOnKeyListener { _, code, event ->
        if (code != KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) false else {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) dialog.dismiss()
            true
        }
    }
    dialog.show()
    dialog.window?.setLayout(px(855), px(750))
    close.requestFocus()
    return dialog
}
