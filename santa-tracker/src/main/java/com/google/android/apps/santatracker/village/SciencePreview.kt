/* Licensed under Apache-2.0.
 * Native TV adaptation of Google Santa Tracker Web, Copyright 2020 Google LLC.
 * Original sources, modifications and credits are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.app.Activity
import android.app.Dialog
import android.graphics.Bitmap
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

/** A single native action keeps focus on the same village card on dismissal. */
internal fun Activity.showSciencePreview(stop: Stop, artwork: Bitmap) {
    val hint = when (stop) {
        Stop.CODE -> R.string.science_code_hint
        Stop.GUMBALL -> R.string.science_gumball_hint
        else -> error("No science preview for $stop")
    }
    val bounds = windowManager.currentWindowMetrics.bounds
    val scale = minOf(bounds.width().toFloat()/VW, bounds.height().toFloat()/VH)
    fun px(size: Int) = (scale * size).roundToInt()
    fun box(top: Int, height: Int, width: Int = 950) =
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
    panel.addView(ImageView(this).apply { setImageBitmap(artwork) }, box(0,564))
    fun textLine(value: String, size: Int, color: Int = Color.WHITE) = TextView(this).apply {
        text = value
        typeface = resources.getFont(R.font.sans)
        setTextSize(TypedValue.COMPLEX_UNIT_PX, scale * size)
        setTextColor(color)
        gravity = Gravity.CENTER
    }
    panel.addView(textLine(getString(R.string.science_preview),22).apply {
        background = rounded(0xff163d53.toInt(),22)
    },box(23,44,154))
    panel.addView(textLine(stop.label,64).apply {
        typeface = resources.getFont(R.font.lobster)
    },box(66,94))
    panel.addView(textLine(getString(hint),25).apply {
        setShadowLayer(3f,0f,2f,0x990c2448.toInt())
    },box(152,46,900))
    panel.addView(textLine(getString(R.string.science_preview_only),23,
        0xff163d53.toInt()),box(578,48,900))
    val close = Button(this).apply {
        isAllCaps = false
        setText(R.string.science_return)
        setTextColor(Color.WHITE)
        typeface = resources.getFont(R.font.sans)
        setTextSize(TypedValue.COMPLEX_UNIT_PX, scale * 24)
        background = rounded(0xffca004a.toInt(),36)
        setOnClickListener { dialog.dismiss() }
    }
    panel.addView(close,box(638,72,310))
    dialog.setContentView(panel)
    dialog.setOnKeyListener { _,code,event ->
        if (code != KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) false else {
            if (event.action == KeyEvent.ACTION_UP) dialog.dismiss()
            true
        }
    }
    dialog.show()
    dialog.window?.setLayout(px(950),px(740))
    close.requestFocus()
}
