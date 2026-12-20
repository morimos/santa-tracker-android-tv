/* Licensed under Apache-2.0. Adapted from Google Santa Tracker Web,
 * santa-interlude.js and santa-interlude.scss, Copyright 2020 Google LLC.
 * Original sources, modifications and credits are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Paint
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import com.airbnb.lottie.LottieCompositionFactory
import com.airbnb.lottie.LottieDrawable
import com.google.android.apps.santatracker.R

/** Cover the village and lift from the first game frame. Never wait for asset decoding. */
@android.annotation.SuppressLint("ViewConstructor")
internal class VillageCurtain(
    private val host: VillageScreen,
    private val opening: Boolean,
    private val covered: () -> Unit = {}
) : View(host) {
    companion object {
        const val REVEAL = "village.reveal"
        const val SOUND = "village.reveal.sound"
        private val colors = intArrayOf(0xff6bb4fd.toInt(), 0xffff3333.toInt(), 0xff1a844b.toInt())
    }

    private val easing = if (opening) PathInterpolator(.645f, 0f, .785f, .39f)
        else PathInterpolator(.215f, .61f, .355f, 1f)
    private val paint = Paint()
    private val loader = LottieDrawable()
    private var start = -1L
    private var done = false
    private var effects: SoundPool? = null
    private var readyCue = 0

    fun show() {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        isFocusable = false
        (host.window.decorView as ViewGroup).addView(this,
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        LottieCompositionFactory.fromAsset(host.applicationContext, "dorf/interlude.json")
            .addFailureListener { /* The three bands can run alone. */ }
            .addListener { if (!done) loader.setComposition(it) }
        if (opening && host.intent.getBooleanExtra(SOUND, false) &&
            !host.intent.getBooleanExtra("muted", true)) {
            // The game owns audio focus. Never request another focus change for this short cue.
            val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            effects = SoundPool.Builder().setMaxStreams(1).setAudioAttributes(attributes).build().apply {
                setOnLoadCompleteListener { _, id, status -> if (status == 0 && !done) readyCue = id }
                load(host, R.raw.village_transition_out, 1)
            }
        }
    }

    fun dismiss() {
        done = true
        (parent as? ViewGroup)?.removeView(this)
    }

    override fun onDetachedFromWindow() {
        done = true
        effects?.release()
        effects = null
        loader.clearComposition()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        if (done) return
        val now = SystemClock.uptimeMillis()
        if (start < 0) start = now
        val duration = CurtainTiming.duration(opening)
        val elapsed = if (ValueAnimator.areAnimatorsEnabled()) now - start else duration
        if (readyCue != 0 && elapsed < duration && hasWindowFocus() && !host.isFinishing) {
            effects?.play(readyCue, .3f, .3f, 1, 0, 1f)
            readyCue = 0
        }
        for (i in colors.indices) {
            val y = offset(i, elapsed)
            paint.color = colors[i]
            canvas.drawRect(0f, y, width.toFloat(), y + height, paint)
        }
        if (loader.composition != null) {
            val w = minOf(width, height * 1440 / 1000)
            val h = w * 1000 / 1440
            val left = (width - w) / 2
            val top = (height - h) / 2
            loader.setBounds(left, top, left + w, top + h)
            loader.progress = ((if (opening) CurtainTiming.COVER else 0L) + elapsed) / 4100f
            canvas.save()
            canvas.translate(0f, offset(3, elapsed))
            loader.draw(canvas)
            canvas.restore()
        }
        if (elapsed < duration) {
            postInvalidateOnAnimation()
        } else {
            done = true
            // Do not change the view hierarchy inside a draw pass.
            postOnAnimation {
                if (isAttachedToWindow) {
                    if (opening) dismiss() else covered()
                }
            }
        }
    }

    private fun offset(layer: Int, elapsed: Long): Float {
        val fraction = easing.getInterpolation(CurtainTiming.progress(layer, elapsed, opening))
        return height * (if (opening) -fraction else 1f - fraction)
    }
}
