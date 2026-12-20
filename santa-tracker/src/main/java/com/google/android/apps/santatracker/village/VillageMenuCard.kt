/* Licensed under Apache-2.0.
 * Native TV adaptation of santa-card.js, santa-card.scss and santa-card-player.js
 * from Google Santa Tracker Web, Copyright 2020 Google LLC.
 * Original sources, modifications and credits are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.graphics.text.LineBreaker
import android.icu.text.BreakIterator
import android.os.SystemClock
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.View
import com.airbnb.lottie.LottieCompositionFactory
import com.airbnb.lottie.LottieDrawable
import com.google.android.apps.santatracker.R
import java.util.concurrent.ForkJoinPool

internal fun Stop.cardColor(): Int = when (this) {
    Stop.BOATLOAD -> 0xff57c4e9
    Stop.SELFIE, Stop.JAM -> 0xff6bb4fd
    Stop.ELF -> 0xff3399ff
    Stop.BUILD, Stop.BOOGIE, Stop.DODGE -> 0xfff8c328
    Stop.SNOWBALL, Stop.TRADITIONS, Stop.DASH -> 0xff93dae4
    Stop.EXPRESS, Stop.TRANSLATIONS, Stop.SKETCH, Stop.GIVING -> 0xff32a658
    Stop.CANVAS, Stop.SNOWBOX, Stop.SKI -> 0xff1b69c1
    Stop.GUMBALL, Stop.MERCATOR -> 0xffbf8f68
    Stop.RAILROAD -> 0xff8053fa
    Stop.GLIDER -> 0xff7f54fa
    Stop.PRESENT -> 0xff29b6f6
    Stop.JETPACK -> 0xff9d87f5
    Stop.SEARCH -> 0xffe7ad03
    Stop.RUNNER -> 0xffd92626
    Stop.DROP -> 0xff2c84db
    Stop.PICTURES -> 0xff00a99f
    Stop.RECORDS -> 0xfff45459
    else -> 0xff2a57ad
}.toInt()

/** A 200-unit card, or two columns including the gutter for a film poster. */
@android.annotation.SuppressLint("ViewConstructor")
internal class VillageMenuCard(context: Context, val stop: Stop) : View(context) {
    private val ui = context.viewText()
    private val film = stop in films
    private val cardWidth = if (film) 420f else 200f
    private val title = ui[stop.labelKey]
    private val caption = captionLayout()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val outlinePath = Path().apply {
        addRoundRect(0f, 0f, cardWidth, 200f, 30f, 30f, Path.Direction.CW)
    }
    private val color = stop.cardColor()
    private val collection = if (stop in collectionCards) CollectionArt() else null

    private val imageBounds = RectF()
    // Give white captions the same backing on bright animations and photographic cards.
    private val shade = LinearGradient(0f, 83f, 0f, 155f,
        Color.TRANSPARENT, 0x9109233a.toInt(), Shader.TileMode.CLAMP)
    private val badge = if (film) Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(resources.getFont(R.font.sans), 700, false)
        textLocale = ui.locale
        color = Color.WHITE
        textSize = 15f
    } else null
    private val poster = if (film) ui["gallery_title"] else ""
    private var image: Bitmap? = null
    private var player: LottieDrawable? = null
    private var nearby = false
    private var generation = 0
    private var highlighted = false
    private var previewing = false
    val canPreview get() = nearby && !highlighted && player != null
    private var changedAt = 0L
    private var startPose = 0f
    private var pose = 0f
    private var startLift = 0f
    private var lift = 0f

    init {
        isFocusable = true
        setDefaultFocusHighlightEnabled(false)
        isSoundEffectsEnabled = false
        contentDescription = if (film) "$title · $poster" else title
    }

    fun active(value: Boolean) {
        if (value == highlighted) return
        highlighted = value
        if (value) previewing = false
        transition()
    }

    fun preview(value: Boolean) {
        if (value == previewing || (value && !canPreview)) return
        previewing = value
        transition()
    }

    private fun transition() {
        startPose = pose
        startLift = lift
        changedAt = SystemClock.uptimeMillis()
        invalidate()
    }

    fun visibleInGrid(value: Boolean) {
        if (nearby == value) return
        nearby = value
        if (value && isAttachedToWindow) loadArt() else releaseArt()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (nearby) loadArt()
    }

    override fun onDetachedFromWindow() {
        releaseArt()
        super.onDetachedFromWindow()
    }

    private fun releaseArt() {
        // A fast scroll or a closed menu can outlive an in-flight decode.
        generation++
        previewing = false
        player = null
        image = null
        changedAt = 0L
        invalidate()
    }

    private fun loadArt() {
        val request = ++generation
        val app = context.applicationContext
        val path = stop.menuArtPath()
        if (path.endsWith(".json")) {
            LottieCompositionFactory.fromAsset(app, path)
                .addFailureListener { android.util.Log.e("VillageMenu", path, it) }
                .addListener { composition ->
                    if (generation != request) return@addListener
                    player = LottieDrawable().apply {
                        enableMergePathsForKitKatAndAbove(true)
                        setComposition(composition)
                        // Preserve the artwork's aspect ratio in the web player's 85% × 60% slot.
                        setBounds(0, 0, 154, 120)
                    }
                    invalidate()
                }
            return
        }
        ForkJoinPool.commonPool().execute {
            val bitmap = app.assets.open(path).use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply {
                    inSampleSize = if (collection == null) 2 else 1
                })
            } ?: return@execute
            app.mainExecutor.execute {
                if (generation == request) {
                    val scale = maxOf(cardWidth / bitmap.width, 200f / bitmap.height)
                    val x = (cardWidth - bitmap.width * scale) / 2f
                    val y = (200f - bitmap.height * scale) / 2f
                    imageBounds.set(x, y, cardWidth - x, 200f - y)
                    image = bitmap
                    invalidate()
                }
            }
        }
    }

    private fun captionLayout(): StaticLayout {
        val font = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = resources.getFont(R.font.lobster)
            textLocale = ui.locale
            color = Color.WHITE
            textSize = 24f
            letterSpacing = -.01f
            setShadowLayer(2f, 0f, 1.5f, 0xa0002338.toInt())
        }
        val width = cardWidth.toInt() - 12
        // Android's emergency wrapping can split German compounds mid-word. Prefer
        // a smaller whole word, and let the locale decide where CJK can wrap.
        val text = if ('-' in title && title.none { it.isWhitespace() } && font.measureText(title) > width)
            title.replaceFirst("-", "-\n") else title
        val breaks = BreakIterator.getLineInstance(ui.locale).apply { setText(text) }
        while (true) {
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, font, width)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setBreakStrategy(LineBreaker.BREAK_STRATEGY_BALANCED)
                .setIncludePad(false).setLineSpacing(0f, .9f).build()
            val fits = layout.height <= 58 && (layout.lineCount == 1 ||
                (layout.lineCount == 2 && breaks.isBoundary(layout.getLineStart(1))))
            if (fits || font.textSize <= 14f) return layout
            font.textSize -= 1f
        }
    }

    override fun onDraw(canvas: Canvas) {
        val enabled = nearby && ValueAnimator.areAnimatorsEnabled()
        val targetLift = if (highlighted) 1f else 0f
        val targetPose = if (previewing && enabled) 1f else targetLift
        if (changedAt != 0L && enabled) {
            val elapsed = SystemClock.uptimeMillis() - changedAt
            lift = startLift + (targetLift - startLift) * (elapsed / 160f).coerceIn(0f, 1f)
            pose = cardPose(elapsed, startPose, targetPose, player?.composition?.duration ?: 160f)
            if (pose != targetPose || lift != targetLift) postInvalidateOnAnimation() else changedAt = 0L
        } else {
            pose = targetPose
            lift = targetLift
            changedAt = 0L
        }
        canvas.save()
        canvas.scale(width / cardWidth, height / 200f)
        paint.color = 0x390e0042
        canvas.drawRoundRect(0f, 4f, cardWidth, 204f, 30f, 30f, paint)
        canvas.translate(0f, -4f * lift)
        if (highlighted) {
            paint.color = 0x58ffffff
            canvas.drawRoundRect(-7f, -7f, cardWidth + 7f, 207f, 37f, 37f, paint)
            paint.color = Color.WHITE
            canvas.drawRoundRect(-5f, -5f, cardWidth + 5f, 205f, 35f, 35f, paint)
        }
        paint.color = color
        canvas.drawPath(outlinePath, paint)
        canvas.clipPath(outlinePath)
        player?.let {
            canvas.save()
            canvas.translate(23f, if (caption.lineCount > 1) 7f else 15f)
            it.progress = pose
            it.draw(canvas)
            canvas.restore()
        }
        image?.let {
            if (collection != null) collection.drawCard(canvas, stop, it, cardWidth, 200f)
            else canvas.drawBitmap(it, null, imageBounds, paint)
        }
        paint.color = Color.WHITE
        paint.shader = shade
        canvas.drawRect(0f, 83f, cardWidth, 200f, paint)
        paint.shader = null
        badge?.let {
            paint.color = 0xe5163d53.toInt()
            canvas.drawRoundRect(16f, 14f, 40f + it.measureText(poster), 42f, 14f, 14f, paint)
            canvas.drawText(poster, 28f, 33f, it)
        }
        canvas.translate((cardWidth - caption.width) / 2f, 160f - caption.height / 2f)
        caption.draw(canvas)
        canvas.restore()
    }
}
