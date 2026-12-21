/* Licensed under Apache-2.0.
 * Native TV adaptation of Google Santa Tracker Web, Copyright 2020 Google LLC.
 * Original sources, modifications and credits are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.animation.ValueAnimator
import android.graphics.*
import android.os.SystemClock
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.FrameLayout
import com.airbnb.lottie.LottieCompositionFactory
import com.airbnb.lottie.LottieDrawable
import com.google.android.apps.santatracker.R
import java.time.ZoneId
import kotlin.math.roundToInt

@android.annotation.SuppressLint("ViewConstructor") // Created by VillageActivity only, never inflated.
internal class DorfView(ctx:VillageScreen, val model:VillageModel, val audio:DorfAudio, val activate:(Stop)->Unit)
    : FrameLayout(ctx) {
    private val ui = ctx.ui
    private val art = DorfArt(ctx.applicationContext)
    private val collection = CollectionArt()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val lobster = resources.getFont(R.font.lobster)
    private val sans = Typeface.create(resources.getFont(R.font.sans),600,false)
    private val bold = Typeface.create(sans,790,false)
    private val controls = mutableMapOf<Stop,View>()
    private val animations = HashMap<String,LottieDrawable>()
    // The station, lab and workshop share one scroll texture. They never rest in the
    // viewport together, and moving layers render directly during a transition.
    // The elevator's composition is only 252 × 360 of the 1440 × 1300 source.
    private class Texture(val area:Rect) {
        val bitmap=Bitmap.createBitmap(area.width(),area.height(),Bitmap.Config.ARGB_8888)
        val buffer=Canvas(bitmap).apply { translate(-area.left.toFloat(),-area.top.toFloat()) }
        var position=Float.NaN
        var source=""
    }
    private val buffers=mutableMapOf<String,Texture>()
    private val texturePaint=Paint(Paint.FILTER_BITMAP_FLAG)
    private val bounds = java.util.EnumMap<Stop,Rect>(Stop::class.java)
    private var ready = false
    private var sectionsReady = false
    private var workshopRequested = false
    private var workshopReady = false
    private val workshopCues = WorkshopCues()
    private var kitchenRequested = false
    private var kitchenReady = false
    private var kitchenTime = 0L
    private var nurseryRequested = false
    private var nurseryReady = false
    private var nurseryTime = 0L
    private var greenhouseRequested = false
    private var greenhouseReady = false
    private var greenhouseTime = 0L
    private val greenhouseSwing = GreenhouseSwing()
    private var wrappingRequested = false
    private var wrappingReady = false
    private var wrappingTime = 0L
    private val wrappingCues = WrappingCues()
    private var discoRequested = false
    private var discoReady = false
    private var discoTime = 0L
    private var gymRequested = false
    private var gymReady = false
    private var gymTime = 0L
    private var finaleRequested = false
    private var finaleReady = false
    private val longTitles by lazy {
        (playroomCards + films + kitchenCards + nurseryCards + greenhouseCards + wrappingCards + discoCards + gymCards + footerCards + collectionCards).associateWith { cardTitle(ui[it.labelKey], villageSections[it.row - 1].cardWidth) }
    }
    private var camera = model.camera()
    private var animator:ValueAnimator? = null
    private var active = false
    private var last = 0L
    private var time = 0L
    private val poseStart=FloatArray(animatedCards.size)
    private var scienceTime=0L
    private var playroomTime=0L
    private val entranceLoops = VillageEntranceLoops()
    private var focusTime=0L
    private val preview = VillageCardPreview()
    private var previewCard: Stop? = null
    private var greeting: String? = null
    private var reviewAvailable = false
    private var launchDeadline = 0L
    private val launch = LaunchClock(ctx, ui, top = 14f, right = 1526f, height = 66f)
    private val clockSign = RectF(1316f,19f,1518f,85f)
    var lab = false
        private set
    private var labScroll = 0f
    private var labDir = 1
    private val skyColor = 0xff27bdea.toInt()
    private val clip = Path()
    private val posterBadge = RectF()
    private val cardShadow = LinearGradient(0f,0f,0f,210f,intArrayOf(0,0x22000000,0x99000000.toInt()),floatArrayOf(.18f,.52f,1f),Shader.TileMode.CLAMP)
    private val playroomShadow = LinearGradient(0f, 70f, 0f, 180f, 0, 0xb509233a.toInt(), Shader.TileMode.CLAMP)
    private val lines = introLines(ui["village_explore"])
    private val chromeButtons = arrayOf(Stop.MENU, Stop.SOUND)
    private val entranceButtons = arrayOf(Stop.PLAY, Stop.FAMILY, Stop.PICK)
    private val buttons = mapOf(
        Stop.PLAY to VillageButtonMotion(250, 150),
        Stop.FAMILY to VillageButtonMotion(200, 200),
        Stop.PICK to VillageButtonMotion(200, 200),
        Stop.MENU to VillageButtonMotion(250, 50),
        Stop.SOUND to VillageButtonMotion(250, 50),
        Stop.CLOCK to VillageButtonMotion(250, 50)
    )
    private var featured: Stop? = null
    private var playTitle = ""
    private var featuredIcons = emptyMap<String, Bitmap>()
    private val iconBounds = RectF(1211f, 798f, 1253f, 840f)
    private val playCaption = RectF(630f, 432f, 970f, 469f)

    private fun introLines(message: String): List<String> {
        val copy = message.replace('\n', ' ')
        if (ui.tag == "de") return copy.replace(" ganzen ", " ganzen\n").replace(" mit den ", " mit den\n").lines()
        val font = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = sans
            textSize = 22f
            textLocale = ui.locale
        }
        for (width in 410..1610 step 40) {
            val layout = android.text.StaticLayout.Builder.obtain(copy, 0, copy.length, font, width)
                .setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED).build()
            if (layout.lineCount <= 3) return List(layout.lineCount) {
                copy.substring(layout.getLineStart(it), layout.getLineEnd(it)).trim()
            }
        }
        return listOf(copy)
    }

    init {
        setWillNotDraw(false)
        isFocusable=false
        setBackgroundColor(skyColor)
        place(Stop.MENU,100,49,60,60)
        place(Stop.SOUND,162,49,60,60)
        place(Stop.CLOCK,1417,51,208,74)
        place(Stop.PLAY,800,342,148,148)
        place(Stop.FAMILY,193,835,265,54)
        place(Stop.PICK,1364,810,339,108)
        villageSections.forEach { section ->
            section.cards.forEachIndexed { column, card ->
                place(card, section.centerX(column), section.centerY(column), section.cardWidth, section.cardHeight)
            }
        }
        place(Stop.TOP,800,RETURN_Y,352,80)
        syncLabels()
        val loader = java.util.concurrent.Executors.newSingleThreadExecutor()
        loader.execute {
            art.prepare()
            val icons = resources.assets.list("dorf/featured").orEmpty().associate { file ->
                file.substringBeforeLast('.') to resources.assets.open("dorf/featured/$file").use {
                    requireNotNull(BitmapFactory.decodeStream(it))
                }
            }
            post {featuredIcons=icons; ready=true; invalidate()}
            art.prepareSections()
            post {
                sectionsReady=true
                listOf("playroom_1","playroom_3","movies_2","transithub_2","transithub_3","sciencelab_1","sciencelab_2").forEach(::loadAnimation)
                animatedCards.filter { it.row < Stop.PRESENT.row }.forEach { loadAnimation(it.asset) }
                invalidate()
            }
        }
        loader.shutdown()
    }
    private fun requestWorkshop() {
        if (workshopRequested) return
        workshopRequested = true
        loadAnimation("toymaking_2")
        workshopCards.forEach { loadAnimation(it.asset) }
        kotlin.concurrent.thread(name = "workshop-art") {
            art.prepareWorkshop()
            post { workshopReady = true; invalidate() }
        }
    }

    private fun requestKitchen() {
        if (kitchenRequested) return
        kitchenRequested = true
        loadAnimation("kitchen_1")
        kitchenCards.forEach { loadAnimation(it.asset) }
        kotlin.concurrent.thread(name = "kitchen-art") {
            art.prepareKitchen()
            post { kitchenReady = true; invalidate() }
        }
    }

    private fun requestNursery() {
        if (nurseryRequested) return
        nurseryRequested = true
        loadAnimation("nursery_1")
        loadAnimation("nursery_3")
        nurseryCards.forEach { loadAnimation(it.asset) }
        kotlin.concurrent.thread(name = "nursery-art") {
            art.prepareNursery()
            post { nurseryReady = true; invalidate() }
        }
    }

    private fun requestGreenhouse() {
        if (greenhouseRequested) return
        greenhouseRequested = true
        loadAnimation("greenhouse_1")
        loadAnimation("greenhouse_2")
        greenhouseCards.forEach { loadAnimation(it.asset) }
        kotlin.concurrent.thread(name = "greenhouse-art") {
            art.prepareGreenhouse()
            post { greenhouseReady = true; invalidate() }
        }
    }

    private fun requestWrapping() {
        if (wrappingRequested) return
        wrappingRequested = true
        loadAnimation("wrapping_1")
        loadAnimation("wrapping_2")
        wrappingCards.forEach { loadAnimation(it.asset) }
        kotlin.concurrent.thread(name = "wrapping-art") {
            art.prepareWrapping()
            post { wrappingReady = true; invalidate() }
        }
    }

    private fun requestDisco() {
        if (discoRequested) return
        discoRequested = true
        loadAnimation("disco_1")
        loadAnimation("disco_2")
        discoCards.forEach { loadAnimation(it.asset) }
        kotlin.concurrent.thread(name = "disco-art") {
            art.prepareDisco()
            post { discoReady = true; invalidate() }
        }
    }

    private fun requestGym() {
        if (gymRequested) return
        gymRequested = true
        loadAnimation("gym_1")
        loadAnimation("gym_2")
        gymCards.forEach { loadAnimation(it.asset) }
        kotlin.concurrent.thread(name = "gym-art") {
            art.prepareGym()
            post { gymReady = true; invalidate() }
        }
    }

    private fun requestFinale() {
        if (finaleRequested) return
        finaleRequested = true
        footerCards.forEach { loadAnimation(it.asset) }
        kotlin.concurrent.thread(name = "finale-art") {
            art.prepareFinale()
            post { finaleReady = true; invalidate() }
        }
    }

    private fun loadAnimation(name:String) {
        LottieCompositionFactory.fromAsset(context.applicationContext,"dorf/"+name+".json")
            .addFailureListener { android.util.Log.e("Dorf",name,it) }
            .addListener { composition ->
                animations[name]=LottieDrawable().apply {
                    enableMergePathsForKitKatAndAbove(true)
                    setComposition(composition)
                }
                invalidate()
            }
    }
    private fun place(k:Stop,x:Int,y:Int,w:Int,h:Int) {
        bounds[k]=Rect(x-w/2,y-h/2,x+w/2,y+h/2)
        val button=android.widget.Button(context).apply {
            isAllCaps=false
            background=null
            stateListAnimator=null
            text=""
            contentDescription=when {
                k in films -> ui[k.labelKey] + " · " + ui["gallery_title"]
                else -> ui[k.labelKey]
            }
            isFocusable=true
            isSoundEffectsEnabled=false
            importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_YES
            setOnClickListener {
                // A pointer must not open another card through the records overlay.
                if (!lab && !menuOpen && !embedded) {
                    // Set real focus too, or the next D-pad press can jump to the header.
                    if (k in collectionCards) requestFocusFromTouch()
                    activate(k)
                }
            }
            onFocusChangeListener=OnFocusChangeListener { _,yes ->
                if(yes && model.focus!=k && !lab) choose(k)
            }
        }
        controls[k]=button
        addView(button,LayoutParams(w,h))
    }
    fun suggestions(pick: Stop?, play: Stop) {
        featured = pick
        playTitle = ui[play.labelKey]
        controls.getValue(Stop.PLAY).contentDescription = ui["play"] + " · " + playTitle
        controls.getValue(Stop.PICK).contentDescription = pick?.let { ui["featured"] + " · " + ui[it.labelKey] }
        if (pick == null && model.focus == Stop.PICK) {
            if (lab || !isAttachedToWindow) model.select(Stop.PLAY) else choose(Stop.PLAY, false)
        }
        position()
        invalidate()
    }
    fun syncLabels() {
        controls.getValue(Stop.SOUND).contentDescription=if (audio.muted) ui["unmute_sound"] else ui["mute_sound"]
        invalidate()
    }

    // Called with the original control before Play or Featured opens its destination.
    fun press(stop: Stop) {
        val motion = buttons[stop] ?: return
        if (!ValueAnimator.areAnimatorsEnabled()) return
        motion.press(SystemClock.uptimeMillis())
        invalidate()
    }

    private fun updateButton(stop: Stop, focus: Stop?, now: Long, animate: Boolean): Boolean {
        val down = !menuOpen && stop == focus && controls.getValue(stop).isPressed
        return buttons.getValue(stop).update(now, stop == focus, animate, down)
    }
    private var mapHint: String? = null
    private var embedded = false
    private var menuOpen = false

    fun showOverlay(map: Boolean, menu: Boolean) {
        if (embedded == map && menuOpen == menu) return
        embedded = map
        menuOpen = menu
        val visible = map || menu
        importantForAccessibility = if (visible) IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            else IMPORTANT_FOR_ACCESSIBILITY_AUTO
        descendantFocusability = if (visible) FOCUS_BLOCK_DESCENDANTS else FOCUS_BEFORE_DESCENDANTS
        if (!visible) controls.getValue(model.focus).requestFocus()
        invalidate()
    }

    fun showCountdown(clock: VillageCountdown) {
        mapHint = when {
            clock.polePreview -> ui["journey_pole"]
            clock.flying -> ui["tracker_track"]
            else -> null
        }
        reviewAvailable = clock.reviewAvailable
        greeting = if (clock.flying) ui["tracker_track"] else clock.greetingKey?.let { ui[it] }
        launchDeadline = clock.departure.toEpochMilli()
        if (clock.waiting) launch.update(clock.remainingMillis)
        val button = controls.getValue(Stop.CLOCK)
        val label = if (clock.remainingMillis in 1L..LAUNCH_WINDOW_MS) launch.description
            else greeting ?: ui("depart_at", clock.departureDate(ZoneId.systemDefault(), ui.locale))
        val description = if (reviewAvailable) "$label · " + ui["journey_review"] else label
        if (button.contentDescription != description) button.contentDescription = description
        if (!menuOpen) invalidate()
    }
    private fun position() {
        val scale = width.toFloat()/VW
        for((stop,view) in controls) {
            val h = when {
                stop == Stop.FAMILY || stop == Stop.PICK -> villageFooterTravel(camera)
                stop.row > 0 -> camera
                else -> 0f
            }
            val onPage = stop.row == model.page ||
                (stop.row >= Stop.PICTURES.row && model.page >= Stop.PICTURES.row)
            val show= !lab && (stop != Stop.PICK || featured != null) && (stop.row < 0 || onPage)
            view.importantForAccessibility=if (show) IMPORTANT_FOR_ACCESSIBILITY_YES else IMPORTANT_FOR_ACCESSIBILITY_NO
            view.isClickable=show
            if (show) view.isFocusable=true
            view.translationY= -h*scale
            view.visibility=if(show) VISIBLE else INVISIBLE
        }
    }
    override fun onLayout(changed:Boolean,l:Int,t:Int,r:Int,b:Int) {
        val s=width.toFloat()/VW
        for((stop,v) in controls){
            val a=bounds.getValue(stop)
            v.layout((s*a.left).toInt(),(s*a.top).toInt(),(s*a.right).toInt(),(s*a.bottom).toInt())
        }
        position()
    }
    private fun changePreview(next: Stop?) {
        if (next == previewCard) return
        for (i in poseStart.indices) poseStart[i] = pose(i)
        focusTime = time
        previewCard = next
    }

    fun stopPreview() {
        preview.reset(time)
        changePreview(null)
    }

    private fun previewVisible(stop: Stop): Boolean {
        if (stop.row != model.page || stop.asset !in animations) return false
        val rect = bounds.getValue(stop)
        return rect.top >= camera && rect.bottom <= camera + VH
    }

    fun choose(k:Stop,animate:Boolean=true) {
        stopPreview()
        if(model.focus!=k) {
            for(i in poseStart.indices) poseStart[i]=pose(i)
            focusTime=time
        }
        model.select(k)
        if (model.page >= Stop.CODE.row) requestWorkshop()
        if (model.page >= Stop.PRESENT.row) requestKitchen()
        if (model.page >= Stop.TRADITIONS.row) requestNursery()
        if (model.page >= Stop.SKETCH.row) requestGreenhouse()
        if (model.page >= Stop.JETPACK.row) requestWrapping()
        if (model.page >= Stop.SKI.row) requestDisco()
        if (model.page >= Stop.BOOGIE.row) requestGym()
        if (model.page >= Stop.MERCATOR.row) requestFinale()
        animator?.cancel()
        // Focus the new control before hiding the current row. This avoids Android
        // selecting an arbitrary visible button when the old view disappears.
        controls.getValue(k).apply { visibility=VISIBLE; requestFocus() }
        val goal=model.camera()
        if(animate && camera!=goal) {
            animator=ValueAnimator.ofFloat(camera,goal).apply {
                val distance = kotlin.math.abs(camera-goal)
                duration=when {
                    distance > 2500f -> 900L
                    distance > 1200f -> 720L
                    distance > 500f -> 540L
                    else -> 325L
                }
                interpolator=AccelerateDecelerateInterpolator()
                addUpdateListener { camera=it.animatedValue as Float; position(); invalidate() }
                start()
            }
        } else camera=goal
        position()
        invalidate()
    }
    fun enterLab() {
        animator?.end()
        lab=true
        labScroll=0f
        requestGreenhouse()
        position()
        invalidate()
    }
    fun exitLab() {
        lab=false
        choose(model.focus,false)
    }
    fun labStep(by:Float) {
        labDir=0
        labScroll=(labScroll+by).coerceIn(0f,1f)
        invalidate()
    }
    fun labRun() { labDir=if(labDir!=0) 0 else if(labScroll>.5f) -1 else 1 }
    private val frames = object:Runnable {
        override fun run() {
            if(!active)return
            val now=SystemClock.uptimeMillis()
            val delta=(now-last).coerceIn(0,100)
            val before=time
            time+=delta
            last=now
            if (time >= preview.nextAt || previewCard != null) {
                val enabled = sectionsReady && !lab && model.page > 0 && animator?.isRunning != true &&
                    ValueAnimator.areAnimatorsEnabled()
                changePreview(preview.update(time, model.focus, enabled, ::previewVisible))
            }
            if(lab) {
                labScroll=(labScroll+labDir*delta/4500f).coerceIn(0f,1f)
                if(labScroll==0f || labScroll==1f) labDir= -labDir
            }
            audio.entrance(camera, before, time, ready && !lab, sectionsReady && !lab)
            entranceLoops.advance(camera, delta, !lab && sectionsReady && ValueAnimator.areAnimatorsEnabled(),
                "movies_2" in animations, "transithub_2" in animations)
            if (!lab && sectionsReady && camera + VH > PLAYROOM && camera < PLAYROOM + MODULE_HEIGHT) {
                val previous = playroomTime
                if ("playroom_1" in animations && "playroom_3" in animations) playroomTime += delta
                val gain = scienceGain(scrollProgress(camera, PLAYROOM.toFloat(), MODULE_HEIGHT.toFloat()))
                audio.playroom(gain, playroomLaugh(previous, playroomTime))
            } else audio.playroom(0f, false)
            if (!lab && sectionsReady && camera+VH>SCIENCE && camera<SCIENCE_END) {
                val previous = scienceTime
                scienceTime += delta
                audio.science(scienceGain(scienceProgress(camera)), scienceDrip(previous, scienceTime))
            } else audio.science(0f, false)
            val progress = workshopProgress(camera)
            val cues = workshopCues.advance(progress, time)
            if (!lab && workshopReady && camera + VH > WORKSHOP && camera < WORKSHOP + MODULE_HEIGHT) {
                audio.workshop(scienceGain(progress), cues)
            } else audio.workshop(0f, 0)
            if (!lab && kitchenReady && camera + VH > KITCHEN && camera < KITCHEN_END) {
                val previous = kitchenTime
                if ("kitchen_1" in animations) kitchenTime += delta
                audio.kitchen(kitchenGain(camera), kitchenFire(previous, kitchenTime))
            } else audio.kitchen(0f, false)
            if (!lab && nurseryReady && camera + VH > NURSERY && camera < NURSERY_END) {
                val previous = nurseryTime
                if ("nursery_1" in animations) nurseryTime += delta
                audio.nursery(scienceGain(nurseryProgress(camera)), nurseryClap(previous, nurseryTime))
            } else audio.nursery(0f, false)
            val greenhousePosition = greenhouseProgress(camera)
            val swing = greenhouseSwing.advance(greenhousePosition, time)
            if (!lab && greenhouseReady && camera + VH > GREENHOUSE && camera < GREENHOUSE_END) {
                if ("greenhouse_1" in animations) greenhouseTime += delta
                audio.greenhouse(scienceGain(greenhousePosition), swing)
            } else audio.greenhouse(0f, false)
            val wrappingPosition = wrappingProgress(camera)
            val visible = !lab && wrappingReady && camera + VH > WRAPPING && camera < WRAPPING_END
            val previous = wrappingTime
            if (visible && "wrapping_1" in animations) wrappingTime += delta
            val sounds = wrappingCues.advance(previous, wrappingTime, wrappingPosition, time)
            if (visible) audio.wrapping(scienceGain(wrappingPosition), sounds)
            else audio.wrapping(0f, 0)
            if (!lab && discoReady && camera + VH > DISCO && camera < DISCO_END) {
                val lastBeat = discoBeat(discoTime)
                discoTime += delta
                audio.disco(scienceGain(discoProgress(camera)), lastBeat != discoBeat(discoTime))
            } else audio.disco(0f, false)
            if (!lab && gymReady && camera + VH > GYM && camera < GYM_END) {
                val lastGymTime = gymTime
                if ("gym_1" in animations && "gym_2" in animations) gymTime += delta
                audio.gym(scienceGain(gymProgress(camera)), gymPushUp(lastGymTime, gymTime))
            } else audio.gym(0f, false)
            invalidate()
            postOnAnimationDelayed(this,18)
        }
    }
    fun playing(value:Boolean) {
        if(value==active)return
        active=value
        stopPreview()
        removeCallbacks(frames)
        if(value) {
            launch.reset()
            last=SystemClock.uptimeMillis()
            postOnAnimation(frames)
        } else {
            animator?.end()
            audio.pauseScenes()
        }
    }
    override fun onDetachedFromWindow() {
        playing(false)
        super.onDetachedFromWindow()
    }
    override fun onDraw(c:Canvas) {
        super.onDraw(c)
        c.save()
        val s=width.toFloat()/VW
        c.scale(s,s)
        if(!ready) {
            label(c,ui["village"],800f,456f,65f)
        } else if (embedded) {
            // Only the village below the string of lights is exposed by the map.
            c.clipRect(0f, 642f, VW.toFloat(), VH.toFloat())
            c.translate(0f, 244f)
            art.hero(c, time)
        } else if (lab) {
            drawLab(c)
        } else {
            c.save()
            c.translate(0f,-camera)
            if(camera<1050) {
                art.hero(c,time)
                val now = SystemClock.uptimeMillis()
                val animate = active && ValueAnimator.areAnimatorsEnabled()
                for (key in entranceButtons) updateButton(key, model.focus, now, animate)
                header(c)
            }
            if(camera+VH>1050f && sectionsReady) sections(c)
            c.restore()
            if (camera < PLAYROOM - DIVIDER_HEIGHT) footer(c)
            if (!menuOpen) chrome(c, model.focus)
        }
        c.restore()
    }
    private fun label(c:Canvas,t:String,x:Float,y:Float,size:Float,font:Typeface=lobster,limit:Float=1520f) {
        paint.style=Paint.Style.FILL
        paint.color=Color.WHITE
        paint.typeface=font
        paint.textAlign=Paint.Align.CENTER
        paint.textSize=size
        paint.textLocale=ui.locale
        val w=paint.measureText(t)
        if (w>limit) paint.textSize=size*limit/w
        paint.setShadowLayer(2f,0f,2.4f,0x65002338)
        c.drawText(t,x,y,paint)
        paint.clearShadowLayer()
    }
    private fun shape(c:Canvas,r:RectF,radius:Float,color:Long,stroke:Float=0f) {
        paint.style=if(stroke>0)Paint.Style.STROKE else Paint.Style.FILL
        paint.strokeWidth=stroke
        paint.color=color.toInt()
        c.drawRoundRect(r,radius,radius,paint)
        paint.style=Paint.Style.FILL
    }
    private fun ring(c:Canvas,k:Stop,r:RectF,round:Float,focus:Stop? = model.focus) {
        if (focus != k || (menuOpen && k.row >= 0)) return
        val out=RectF(r)
        out.inset(-6f,-6f)
        shape(c,out,round+6f,0xAA073661,11f)
        shape(c,out,round+6f,0xFFFFFFFF,6f)
    }
    private fun header(c:Canvas) {
        label(c,ui["welcome"],800f,82f,20f,bold)
        c.save()
        c.rotate(-3f,800f,131f)
        c.translate(800f,153f)
        c.skew(-.07f,0f)
        // A simulated flight shows a badge next to the end of long, slanted titles.
        label(c,ui["santatracker"],0f,0f,72f,lobster,if (JourneyTime.preview) 1010f else 1360f)
        c.restore()
        lines.forEachIndexed { i,line-> label(c,line,800f,205f+22f*i,22f,sans,408f) }
        c.save()
        c.translate(800f,342f)
        val play = buttons.getValue(Stop.PLAY)
        val raised = 1f - play.pressure
        val scale = 1f + .075f * play.lift * raised
        val depth = (5f + 2f * play.lift) * raised
        if (play.ripple < 1f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 5f
            paint.color = Color.WHITE
            paint.alpha = (150 * (1f - play.ripple)).roundToInt()
            c.drawCircle(0f, 0f, 74f + 14f * play.ripple, paint)
            paint.style = Paint.Style.FILL
        }
        c.scale(scale, scale)
        paint.color=0x1D073A51
        c.drawCircle(depth, depth, 76f, paint)
        paint.color=Color.WHITE
        c.drawCircle(0f,0f,66f,paint)
        paint.color=0xffDE0053.toInt()
        c.drawCircle(0f,0f,60f,paint)
        paint.color=0xffff0160.toInt()
        c.drawCircle(-depth, -depth, 60f, paint)
        ring(c,Stop.PLAY,RectF(-65f,-65f,65f,65f),65f)
        c.translate(-depth, -depth)
        c.rotate(-5f)
        label(c,ui["play"],0f,11f,30f,lobster,108f)
        c.restore()
        if (model.focus == Stop.PLAY) {
            shape(c, playCaption, 19f, 0xd018446b)
            label(c, playTitle, 800f, 457f, 21f, sans, 307f)
        }
    }
    private fun footer(c:Canvas) {
        val travel = villageFooterTravel(camera)
        val opacity = villageFooterOpacity(travel)
        if (opacity <= 0f) return
        val saved = c.save()
        c.translate(0f, -travel)
        // Composite only the two small button areas while fading, never the entire village.
        val alpha = (255f * opacity).roundToInt()
        if (alpha < 255) c.saveLayerAlpha(44f, 789f, 342f, 883f, alpha)
        val family=RectF(64f,811f,322f,857f)
        shape(c,RectF(65f,817f,323f,863f),25f,0xff3775b5)
        val guide = buttons.getValue(Stop.FAMILY)
        c.save()
        c.translate(guide.pressure, guide.offset(6f, 2f))
        shape(c,family,25f,0xff569ff4)
        art.image(c,"family.png",70f,814f,40f,40f)
        label(c,ui["scene_family"],211f,841f,18f,sans,193f)
        ring(c,Stop.FAMILY,family,25f)
        c.restore()
        if (alpha < 255) c.restore()
        featured?.let { stop ->
            if (alpha < 255) c.saveLayerAlpha(1178f, 747f, 1558f, 883f, alpha)
            val pick=RectF(1198f,778f,1536f,855f)
            val color=stop.cardColor().toLong()
            shape(c,RectF(1200f,788f,1538f,865f),22f,color)
            shape(c,RectF(1200f,788f,1538f,865f),22f,0x50000000)
            val feature = buttons.getValue(Stop.PICK)
            c.save()
            c.translate(2f * feature.pressure, feature.offset(10f, 4f))
            shape(c,pick,22f,color)
            shape(c,RectF(1217f,763f,1340f,791f),3f,0xffffbf1e)
            label(c,ui["featured"].uppercase(ui.locale),1278f,783f,14f,bold,115f)
            (featuredIcons[stop.asset] ?: featuredIcons["_video"])?.let {
                c.drawBitmap(it, null, iconBounds, null)
            }
            label(c,ui[stop.labelKey],1389f,830f,30f,lobster,256f)
            ring(c,Stop.PICK,pick,22f)
            c.restore()
            if (alpha < 255) c.restore()
        }
        c.restoreToCount(saved)
        val arrow = villageArrowOpacity(camera)
        if (arrow <= 0f) return
        paint.style=Paint.Style.STROKE
        paint.strokeWidth=5f
        paint.strokeCap=Paint.Cap.ROUND
        paint.color=0x99003e63.toInt()
        paint.alpha = (153f * arrow).roundToInt()
        c.drawLine(790f,863f,800f,872f,paint)
        c.drawLine(800f,872f,810f,863f,paint)
        paint.strokeCap=Paint.Cap.BUTT
        paint.style=Paint.Style.FILL
    }
    private fun iconPlay(c:Canvas,x:Float,y:Float,r:Float) {
        paint.color=Color.WHITE
        clip.rewind()
        clip.moveTo(x-r*.64f,y-r);clip.lineTo(x+r,y);clip.lineTo(x-r*.64f,y+r);clip.close()
        c.drawPath(clip,paint)
    }
    fun headerLabel(stop: Stop): CharSequence = controls.getValue(stop).contentDescription

    // The accessible label can give the departure date while the visible seconds still change.
    val menuClockText: String get() = greeting ?: launch.description

    // Both layers use the same controls and the same clock, including after takeoff.
    fun chrome(c: Canvas, focus: Stop?): Boolean {
        val now = SystemClock.uptimeMillis()
        val enabled = (active || menuOpen) && ValueAnimator.areAnimatorsEnabled()
        var moving = updateButton(Stop.CLOCK, focus, now, enabled)
        if (!menuOpen && mapHint != null && model.focus.row == -1) {
            shape(c, RectF(219f, 29f, 609f, 71f), 21f, 0xff103959)
            label(c, "↑  " + mapHint, 414f, 58f, 23f, bold, 362f)
        }
        for(k in chromeButtons){
            if (updateButton(k, focus, now, enabled)) moving = true
            val button = buttons.getValue(k)
            val x=if(k==Stop.MENU)100f else 162f
            paint.color=0x4403263a
            paint.alpha = (68 * (1f - button.pressure)).roundToInt()
            c.drawCircle(x+7,56f,27f,paint)
            paint.color=if(k==Stop.MENU)0xffba2419.toInt() else 0xff770072.toInt()
            c.drawCircle(x+3,53f,24f,paint)
            c.save()
            c.translate(3f * button.pressure, button.offset(5f, 2f))
            paint.color=if(k==Stop.MENU)0xffff3636.toInt() else 0xffb000ae.toInt()
            c.drawCircle(x,48f,24f,paint)
            ring(c,k,RectF(x-24,24f,x+24,72f),24f,focus)
            paint.color=Color.WHITE
            paint.strokeWidth=2.8f
            if(k==Stop.MENU){
                for(y in 43..55 step 6)c.drawLine(x-10,y.toFloat(),x+10,y.toFloat(),paint)
            } else {
                clip.rewind()
                clip.moveTo(x-12,45f);clip.lineTo(x-7,45f);clip.lineTo(x,38f)
                clip.lineTo(x,59f);clip.lineTo(x-7,53f);clip.lineTo(x-12,53f);clip.close()
                c.drawPath(clip,paint)
                paint.style=Paint.Style.STROKE
                if(audio.muted) {
                    c.drawLine(x-10,38f,x+12,60f,paint)
                } else c.drawArc(x-4,42f,x+7,55f,-60f,120f,false,paint)
                c.drawArc(x-11,37f,x+12,60f,-62f,if(audio.muted)76f else 124f,false,paint)
                paint.style=Paint.Style.FILL
            }
            c.restore()
        }
        // The village already draws moving scenery. Sample the deadline on its frames so
        // a delayed activity tick cannot prolong the last second or repeat a digit.
        val until = if (greeting == null) launchDeadline - JourneyTime.now().toEpochMilli() else 0L
        val animate = enabled && JourneyTime.rate == 1
        c.save()
        // The large finale moves to the centre of the screen on its own trajectory.
        if (menuOpen || until !in 1L..LAUNCH_WINDOW_MS) {
            val clock = buttons.getValue(Stop.CLOCK)
            c.translate(0f, clock.offset(2f, 2f))
        }
        val rolling = until > 0L && launch.draw(c, until, animate, focus == Stop.CLOCK, expand = !menuOpen)
        if (until <= 0L) {
            c.translate(8f,-5f)
            journeyButton(c, greeting ?: ui["tracker_track"], focus)
        }
        c.restore()
        c.save()
        c.translate(8f,-5f)
        if (JourneyTime.preview && !menuOpen) {
            shape(c, RectF(1320f,92f,1518f,124f),12f,0xff103858)
            label(c,ui["journey_simulate"],1419f,114f,18f,bold,178f)
        }
        c.restore()
        return rolling || moving
    }
    private fun journeyButton(c: Canvas, message: String, focus: Stop?) {
        shape(c,RectF(1320f,26f,1522f,92f),13f,0x3505233a)
        shape(c,clockSign,11f,0xffff3937)
        ring(c,Stop.CLOCK,clockSign,11f,focus)
        if (reviewAvailable) {
            label(c,message,1417f,49f,25f,lobster,194f)
            label(c,ui["journey_review"],1417f,75f,16f,bold,190f)
        } else label(c,message,1417f,61f,27f,lobster,194f)
    }
    private fun animation(c:Canvas,key:String,x:Float,y:Float,w:Float,h:Float,progress:Float?) {
        val a=animations[key] ?: return
        // Only the standalone greenhouse demo uses the unrestricted village clock.
        a.progress = progress ?: run {
            val duration = a.composition?.duration?.toLong()?.coerceAtLeast(1L) ?: return
            (time % duration).toFloat() / duration
        }
        c.save()
        c.translate(x,y)
        a.setBounds(0,0,w.roundToInt(),h.roundToInt())
        val buffer=when(key) {
            "transithub_2" -> buffers.getOrPut(key){Texture(Rect(402,844,687,1250))}
            "transithub_3","sciencelab_2","toymaking_2","greenhouse_2","wrapping_2","disco_2" -> if(lab || animator?.isRunning==true) null
                else buffers.getOrPut("scroll"){Texture(Rect(0,0,VW,MODULE_HEIGHT))}
            "boatload","elfmaker","santaselfie","codelab","gumball","railroad","presentbounce","elfexpress","snowball",
            "traditions","translations","buildandbolt","jetpack","santasearch","penguindash","elfski","seasonofgiving","racer",
            "codeboogie","jamband","wrapbattle","mercator","glider","runner","snowdodgeball","presentdrop" ->
                buffers.getOrPut(key){Texture(Rect(0,0,w.roundToInt(),h.roundToInt()))}
            else -> null
        }
        if(buffer==null) a.draw(c) else {
            // Eased poses can reach their last whole frame before the artwork
            // stops moving. Keep the exact position for focus and scroll layers.
            val position = if (progress == null || key == "transithub_2") a.frame.toFloat() else progress
            if(buffer.position!=position || buffer.source!=key) {
                buffer.bitmap.eraseColor(Color.TRANSPARENT)
                a.draw(buffer.buffer)
                buffer.position=position
                buffer.source=key
            }
            c.drawBitmap(buffer.bitmap,null,buffer.area,texturePaint)
        }
        c.restore()
    }
    private fun sections(c:Canvas) {
        if (camera < PLAYROOM) art.image(c,"divider.webp",0f,1050f,1600f,72f)
        if (camera + VH > PLAYROOM && camera < MOVIES) {
            c.save()
            c.translate(0f, PLAYROOM.toFloat())
            // The desktop loops use a centred slice, slightly wider than the room.
            val width = MODULE_HEIGHT * 1548f / 1300f
            val left = (VW - width) / 2
            val progress = (playroomTime % 4000L) / 4000f
            art.image(c,"playroom_0.webp",0f,0f,VW.toFloat(),MODULE_HEIGHT.toFloat())
            animation(c,"playroom_1",left,0f,width,MODULE_HEIGHT.toFloat(),progress)
            art.image(c,"playroom_2.webp",0f,0f,VW.toFloat(),MODULE_HEIGHT.toFloat())
            animation(c,"playroom_3",left,0f,width,MODULE_HEIGHT.toFloat(),progress)
            playroomCards.forEach { card(c, it, PLAYROOM) }
            art.image(c,"playroom_divider.webp",0f,MODULE_HEIGHT.toFloat(),VW.toFloat(),DIVIDER_HEIGHT.toFloat())
            c.restore()
        }
        if(camera+VH > MOVIES && camera < TRANSIT-DIVIDER_HEIGHT){
            c.save()
            c.translate(0f,MOVIES.toFloat())
            art.image(c,"movies_0.png",0f,0f,1600f,889f)
            animation(c,"movies_2",0f,0f,1600f,889f,entranceLoops.cinemaProgress)
            films.forEach {card(c,it,MOVIES)}
            c.restore()
        }
        if(camera+VH>TRANSIT-DIVIDER_HEIGHT && camera<SCIENCE-DIVIDER_HEIGHT) {
            art.image(c,"movies_divider.webp",0f,(TRANSIT-DIVIDER_HEIGHT).toFloat(),1600f,72f)
            c.save()
            c.translate(0f,TRANSIT.toFloat())
            art.image(c,"transithub_0.png",0f,0f,1600f,1440f)
            animation(c,"transithub_2",0f,0f,1600f,1440f,entranceLoops.stationProgress)
            animation(c,"transithub_3",0f,0f,1600f,1440f,scrollProgress(camera,TRANSIT.toFloat(),1440f))
            stationCards.forEach {card(c,it,TRANSIT)}
            c.restore()
        }
        if(camera+VH>SCIENCE-DIVIDER_HEIGHT && camera<SCIENCE) {
            art.image(c,"hub_divider.webp",0f,(SCIENCE-DIVIDER_HEIGHT).toFloat(),1600f,72f)
        }
        if(camera+VH>SCIENCE && camera<SCIENCE_END) scienceLab(c)
        if(camera+VH>WORKSHOP && camera<WORKSHOP+MODULE_HEIGHT) workshop(c)
        if(camera+VH>WORKSHOP+MODULE_HEIGHT && camera<WORKSHOP_END && workshopReady) {
            art.image(c,"toy_divider.webp",0f,(WORKSHOP+MODULE_HEIGHT).toFloat(),1600f,72f)
        }
        if(camera+VH>KITCHEN && camera<KITCHEN_END) kitchen(c)
        if(camera+VH>NURSERY && camera<NURSERY_END) nursery(c)
        if(camera+VH>GREENHOUSE && camera<GREENHOUSE_END) greenhouse(c)
        if(camera+VH>WRAPPING && camera<WRAPPING_END) wrapping(c)
        if(camera+VH>DISCO && camera<DISCO_END) disco(c)
        if(camera+VH>GYM && camera<GYM_END) gym(c)
        if(camera+VH>FINALE && camera<FINALE_END) finale(c)
        if(camera+VH>COLLECTION) collectionScene(c)
    }

    private fun scienceLab(c: Canvas) {
        c.save()
        c.translate(0f, SCIENCE.toFloat())
        c.clipRect(0, 0, VW, MODULE_HEIGHT)
        art.image(c,"sciencelab_0.webp",0f,0f,1600f,1440f)
        animation(c,"sciencelab_1",0f,0f,1600f,1440f,scienceLoopProgress(scienceTime))
        animation(c,"sciencelab_2",0f,0f,1600f,1440f,scienceProgress(camera))
        scienceCards.forEach { card(c,it,SCIENCE) }
        c.restore()
        if (camera + VH <= SCIENCE + MODULE_HEIGHT) return
        art.image(c,"science_divider.webp",0f,(SCIENCE+MODULE_HEIGHT).toFloat(),1600f,72f)
    }

    private fun workshop(c: Canvas) {
        c.save()
        c.translate(0f, WORKSHOP.toFloat())
        c.clipRect(0, 0, VW, MODULE_HEIGHT)
        c.drawColor(0xff00c1f2.toInt())
        if (workshopReady) {
            art.image(c,"toymaking_0.webp",0f,0f,1600f,1440f)
            // Center-crop the 1440 × 1300 scroll composition like xMidYMid slice.
            animation(c,"toymaking_2",0f,-2f,1600f,1444f,workshopProgress(camera))
            workshopCards.forEach { card(c,it,WORKSHOP) }
            art.image(c,"toymaking_4.webp",0f,840f,1600f,600f)
        } else label(c,ui["workshop"],800f,camera-WORKSHOP+450f,52f)
        c.restore()
    }

    private fun kitchen(c: Canvas) {
        c.save()
        c.translate(0f, KITCHEN.toFloat())
        c.clipRect(0, 0, VW, MODULE_HEIGHT)
        c.drawColor(0xfffdb0ca.toInt())
        if (kitchenReady) {
            art.image(c,"kitchen_0.webp",0f,0f,1600f,1440f)
            animation(c,"kitchen_1",0f,-2f,1600f,1444f,kitchenLoopProgress(kitchenTime))
            art.image(c,"kitchen_2.webp",0f,480f,1600f,780f)
            kitchenCards.forEach { card(c,it,KITCHEN) }
            art.image(c,"kitchen_4.webp",0f,680f,1600f,760f)
        } else label(c,ui["kitchen"],800f,camera-KITCHEN+450f,52f)
        c.restore()
        if (kitchenReady && camera + VH > KITCHEN + MODULE_HEIGHT) {
            art.image(c,"kitchen_divider.webp",0f,(KITCHEN+MODULE_HEIGHT).toFloat(),1600f,72f)
        }
    }

    private fun nursery(c: Canvas) {
        c.save()
        c.translate(0f, NURSERY.toFloat())
        c.clipRect(0, 0, VW, MODULE_HEIGHT + NURSERY_WALL)
        c.drawColor(0xff6bb4fd.toInt())
        if (nurseryReady) {
            val wall = NURSERY_WALL.toFloat()
            paint.color = 0xffffe24d.toInt()
            paint.style = Paint.Style.FILL
            c.drawRect(0f,0f,VW.toFloat(),wall,paint)
            art.image(c,"nursery_0.webp",0f,wall,1600f,1440f)
            animation(c,"nursery_1",0f,wall-2f,1600f,1444f,nurseryLoopProgress(nurseryTime))
            nurseryCards.forEach { card(c,it,NURSERY) }
            animation(c,"nursery_3",0f,wall-2f,1600f,1444f,nurseryProgress(camera))
        } else label(c,ui["nursery"],800f,camera-NURSERY+450f,52f)
        c.restore()
        if (nurseryReady && camera + VH > NURSERY_END - DIVIDER_HEIGHT) {
            art.image(c,"nursery_divider.webp",0f,(NURSERY_END-DIVIDER_HEIGHT).toFloat(),1600f,72f)
        }
    }

    private fun greenhouse(c: Canvas) {
        c.save()
        c.translate(0f, GREENHOUSE.toFloat())
        c.clipRect(0, 0, VW, MODULE_HEIGHT)
        c.drawColor(0xff94dae4.toInt())
        if (greenhouseReady) {
            greenhouseLayers(c, greenhouseProgress(camera), greenhouseLoopProgress(greenhouseTime))
            greenhouseCards.forEach { card(c, it, GREENHOUSE) }
        } else label(c, ui["greenhouse"], 800f, camera - GREENHOUSE + 450f, 52f)
        c.restore()
        if (greenhouseReady && camera + VH > GREENHOUSE_END - DIVIDER_HEIGHT) {
            art.image(c,"greenhouse_divider.webp",0f,(GREENHOUSE_END-DIVIDER_HEIGHT).toFloat(),1600f,72f)
        }
    }

    private fun wrapping(c: Canvas) {
        c.save()
        c.translate(0f, WRAPPING.toFloat())
        c.clipRect(0, 0, VW, MODULE_HEIGHT)
        c.drawColor(0xff5203c0.toInt())
        if (wrappingReady) {
            art.image(c,"wrapping_0.webp",0f,0f,1600f,1440f)
            animation(c,"wrapping_1",0f,0f,1600f,1440f,wrappingLoopProgress(wrappingTime))
            animation(c,"wrapping_2",0f,0f,1600f,1440f,wrappingProgress(camera))
            art.image(c,"wrapping_3.webp",0f,0f,1600f,1440f)
            wrappingCards.forEach { card(c, it, WRAPPING) }
        } else label(c, ui["wrapping"], 800f, camera - WRAPPING + 450f, 52f)
        c.restore()
        if (wrappingReady && camera + VH > WRAPPING_END - DIVIDER_HEIGHT) {
            art.image(c,"wrapping_divider.webp",0f,(WRAPPING_END-DIVIDER_HEIGHT).toFloat(),1600f,72f)
        }
    }

    private fun disco(c: Canvas) {
        c.save()
        c.translate(0f, DISCO.toFloat())
        c.clipRect(0, 0, VW, MODULE_HEIGHT)
        c.drawColor(0xffe5e5e5.toInt())
        if (discoReady) {
            art.image(c,"disco_0.webp",0f,0f,1600f,1440f)
            animation(c,"disco_1",0f,0f,1600f,1440f,discoLoopProgress(discoTime))
            animation(c,"disco_2",0f,0f,1600f,1440f,discoProgress(camera))
            discoCards.forEach { card(c, it, DISCO) }
        } else label(c, ui["disco"], 800f, camera - DISCO + 450f, 52f)
        c.restore()
        if (discoReady && camera + VH > DISCO_END - DIVIDER_HEIGHT) {
            art.image(c,"disco_divider.webp",0f,(DISCO_END-DIVIDER_HEIGHT).toFloat(),1600f,72f)
        }
    }

    private fun gym(c: Canvas) {
        c.save()
        c.translate(0f, GYM.toFloat())
        c.clipRect(0, 0, VW, MODULE_HEIGHT)
        c.drawColor(0xffe5e5e5.toInt())
        if (gymReady) {
            art.image(c,"gym_0.webp",0f,0f,1600f,1440f)
            animation(c,"gym_1",0f,0f,1600f,1440f,gymLoopProgress(gymTime,16))
            animation(c,"gym_2",0f,0f,1600f,1440f,gymLoopProgress(gymTime,72))
            gymCards.forEach { card(c, it, GYM) }
        } else label(c, ui["gym"], 800f, camera - GYM + 450f, 52f)
        c.restore()
        if (gymReady && camera + VH > GYM_END - DIVIDER_HEIGHT) {
            art.image(c,"gym_divider.webp",0f,(GYM_END-DIVIDER_HEIGHT).toFloat(),1600f,72f)
        }
    }

    private fun finale(c: Canvas) {
        c.save()
        c.translate(0f, FINALE.toFloat())
        c.clipRect(0, 0, VW, FINALE_HEIGHT)
        c.drawColor(0xff8ab8d4.toInt())
        if (finaleReady) art.image(c,"footer_0.webp",0f,0f,VW.toFloat(),FINALE_HEIGHT.toFloat())
        footerCards.forEach { card(c, it, FINALE) }
        c.restore()
    }

    private fun collectionScene(c: Canvas) {
        c.save()
        c.translate(0f, COLLECTION.toFloat())
        c.clipRect(0, 0, VW, VH)
        collection.drawScene(c, art, finaleReady)
        collectionCards.forEach { card(c, it, COLLECTION) }
        c.restore()
        returnButton(c)
    }

    private fun returnButton(c: Canvas) {
        c.save()
        c.translate(0f,RETURN_Y.toFloat())
        val button = bounds.getValue(Stop.TOP)
        val top = RectF(button).apply { offset(-button.exactCenterX(), -button.exactCenterY()) }
        c.translate(button.exactCenterX(),0f)
        shape(c,top,40f,0xff00798e)
        label(c,ui[Stop.TOP.labelKey],0f,10f,28f,bold,top.width()-40f)
        ring(c,Stop.TOP,top,40f)
        c.restore()
    }

    private fun pose(i:Int): Float {
        val card = animatedCards[i]
        val duration = when (card) {
            Stop.RAILROAD -> 11_000f / 24
            Stop.DODGE -> 13_000f / 29.97f
            else -> 500f
        }
        return cardPose(time-focusTime,poseStart[i],if(model.focus==card || card==previewCard)1f else 0f,duration)
    }

    private fun card(c:Canvas,k:Stop,start:Int) {
        val b=bounds.getValue(k)
        if (b.bottom+24 < camera || b.top-24 > camera+VH) return
        c.save()
        c.translate(b.exactCenterX(),b.exactCenterY()-start)
        val w=b.width()/2f
        val h=b.height()/2f
        if (model.focus == k) c.scale(CARD_FOCUS_SCALE, CARD_FOCUS_SCALE)
        val r=RectF(-w,-h,w,h)
        shape(c,RectF(-w-1,-h+6,w+1,h+7),21f,0x55001a2a)
        clip.rewind()
        clip.addRoundRect(r,20f,20f,Path.Direction.CW)
        c.save()
        c.clipPath(clip)
        when(k) {
            in collectionCards -> {
                c.drawColor(k.cardColor())
                c.translate(-w, -h)
                art.collectionIcon(k)?.let { collection.drawCard(c, k, it, w * 2, h * 2) }
            }
            in animatedCards -> {
                val background = when(k) {
                    Stop.BOATLOAD -> 0xff57c4e9
                    Stop.CODE -> 0xff2a57ad
                    Stop.GUMBALL -> 0xffbf8f68
                    Stop.RAILROAD -> 0xff8053fa
                    Stop.PRESENT -> 0xff29b6f6
                    Stop.EXPRESS -> 0xff32a658
                    Stop.SNOWBALL -> 0xff93dae4
                    Stop.TRADITIONS -> 0xff93dae4
                    Stop.TRANSLATIONS -> 0xff32a658
                    Stop.BUILD -> 0xfff8c328
                    Stop.SKETCH -> 0xff32a658
                    Stop.CANVAS, Stop.SNOWBOX -> 0xff1b69c1
                    Stop.JETPACK -> 0xff9d87f5
                    Stop.SEARCH -> 0xffe7ad03
                    Stop.DASH -> 0xff93dae4
                    Stop.SKI -> 0xff1b69c1
                    Stop.GIVING -> 0xff32a658
                    Stop.RACER, Stop.BATTLE -> 0xff2a57ad
                    Stop.BOOGIE -> 0xfff8c328
                    Stop.JAM -> 0xff6bb4fd
                    Stop.MERCATOR -> 0xffbf8f68
                    Stop.GLIDER -> 0xff7f54fa
                    Stop.RUNNER -> 0xffd92626
                    Stop.DODGE -> 0xfff8c328
                    Stop.DROP -> 0xff2c84db
                    Stop.SELFIE -> 0xff6bb4fd
                    else -> 0xff3399ff
                }
                c.drawColor(background.toInt())
                // Fit the web player's 1024 × 800 art into its 85% × 60% slot.
                val width = if (k == Stop.BOATLOAD || k.row >= Stop.CODE.row) h*1.2f*1024/800 else w*1.7f
                val top = if (k in longTitles) -h*.8f else -h*.7f
                animation(c,k.asset,-width/2,top,width,h*1.2f,pose(animatedCards.indexOf(k)))
            }
            else -> {
                art.image(c,k.asset+".png",-w,-h,w*2,h*2,true)
                c.save()
                c.translate(0f,-h)
                c.scale(1f,2*h/210f)
                if (k in playroomCards) {
                    // White lettering crosses bright areas in the cropped Web preview images.
                    paint.alpha = 255
                    paint.shader = playroomShadow
                } else paint.shader = cardShadow
                c.drawRect(-w,0f,w,210f,paint)
                paint.shader=null
                c.restore()
                if(k in films) {
                    // The artwork stays untouched. The circular glyph belongs to the TV layer.
                    paint.style = Paint.Style.FILL
                    paint.color = 0xe5163d53.toInt()
                    c.drawCircle(-w + 35f, -h + 35f, 22f, paint)
                    iconPlay(c, -w + 35f, -h + 35f, 10f)
                    posterBadge.set(-w+64f, -h+16f, -w+220f, -h+54f)
                    shape(c, posterBadge, 19f, 0xe5163d53)
                    label(c, ui["gallery_title"], posterBadge.centerX(), -h+42f, 19f, bold, 140f)
                }
            }
        }
        c.restore()
        if (k in longTitles) {
            val title = longTitles.getValue(k)
            c.save()
            c.translate(-title.width / 2f, h - 49f - title.height / 2f)
            title.draw(c)
            c.restore()
        } else label(c,ui[k.labelKey],0f,h-33f,32f,lobster,2*w-24)
        ring(c,k,r,20f)
        c.restore()
    }
    // Keep long translated names legible without shrinking a whole title to one line.
    private fun cardTitle(text: String, cardWidth: Int): StaticLayout {
        val font = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = lobster
            textLocale = ui.locale
            color = Color.WHITE
            textSize = 32f
            setShadowLayer(2f,0f,2.4f,0x65002338)
        }
        while (true) {
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, font, cardWidth - 30)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED)
                .setIncludePad(false).build()
            if ((layout.lineCount <= 2 && layout.height <= 82) || font.textSize <= 14f) return layout
            font.textSize -= 1f
        }
    }
    // The animation demo and village share the same four layers and bitmap cache.
    private fun greenhouseLayers(c: Canvas, scroll: Float, loop: Float?) {
        art.image(c,"greenhouse_0.png",0f,0f,1600f,1440f)
        animation(c,"greenhouse_1",0f,0f,1600f,1440f,loop)
        animation(c,"greenhouse_2",0f,0f,1600f,1440f,scroll)
        art.image(c,"greenhouse_3.png",0f,0f,1600f,1440f)
    }

    private fun drawLab(c:Canvas) {
        c.save()
        c.translate(0f,-labScroll*540f)
        if (greenhouseReady) greenhouseLayers(c, labScroll, null)
        c.restore()
        shape(c,RectF(376f,796f,1224f,862f),34f,0xdf052e4c)
        label(c,ui["greenhouse_demo"],800f,837f,23f,sans)
    }
}
