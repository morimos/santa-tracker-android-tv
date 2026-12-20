/* Licensed under Apache-2.0.
 * Native TV adaptation of Google Santa Tracker Web, Copyright 2020 Google LLC.
 * Original sources, modifications and credits are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow

internal const val VW = 1600
internal const val VH = 900
internal const val MODULE_HEIGHT = 1440
internal const val DIVIDER_HEIGHT = 72
internal const val PLAYROOM = 1122
internal const val MOVIES = PLAYROOM + MODULE_HEIGHT + DIVIDER_HEIGHT
internal const val TRANSIT = MOVIES + 889 + DIVIDER_HEIGHT
internal const val SCIENCE = TRANSIT + MODULE_HEIGHT + DIVIDER_HEIGHT
internal const val SCIENCE_END = SCIENCE + MODULE_HEIGHT + DIVIDER_HEIGHT
internal const val WORKSHOP = SCIENCE_END
internal const val WORKSHOP_END = WORKSHOP + MODULE_HEIGHT + DIVIDER_HEIGHT
internal const val KITCHEN = WORKSHOP_END
internal const val KITCHEN_END = KITCHEN + MODULE_HEIGHT + DIVIDER_HEIGHT
internal const val NURSERY = KITCHEN_END
// Extend the yellow wall behind the TV row without stretching the nursery artwork.
internal const val NURSERY_WALL = 208
internal const val NURSERY_END = NURSERY + NURSERY_WALL + MODULE_HEIGHT + DIVIDER_HEIGHT
internal const val GREENHOUSE = NURSERY_END
internal const val GREENHOUSE_END = GREENHOUSE + MODULE_HEIGHT + DIVIDER_HEIGHT
internal const val WRAPPING = GREENHOUSE_END
internal const val WRAPPING_END = WRAPPING + MODULE_HEIGHT + DIVIDER_HEIGHT
internal const val DISCO = WRAPPING_END
internal const val DISCO_END = DISCO + MODULE_HEIGHT + DIVIDER_HEIGHT
internal const val GYM = DISCO_END
internal const val GYM_END = GYM + MODULE_HEIGHT + DIVIDER_HEIGHT
internal const val FINALE = GYM_END
internal const val FINALE_HEIGHT = VW * 1000 / 1440
internal const val FINALE_END = FINALE + FINALE_HEIGHT
// Leave enough room to scroll the last card row completely above the return view.
internal const val FOOTER_HEIGHT = 288
internal const val RETURN_Y = FINALE_END + FOOTER_HEIGHT / 2

internal enum class Way { LEFT, RIGHT, UP, DOWN }
internal enum class Stop(val labelKey:String, val asset:String = "") {
    MENU("menu"), SOUND("sound"), CLOCK("departure"),
    PLAY("play"), FAMILY("scene_family"), PICK("featured"),
    BOATLOAD("scene_boatload", "boatload"), MATCHING("scene_matching", "matching"),
    POSTCARD("scene_postcard", "postcard"), LATLONG("scene_latlong", "latlong"),
    LIGHT("scene_videoscene_likealight", "likealight"),
    LOG("scene_videoscene_yulelog", "yulelog"),
    PENGUIN("scene_videoscene_penguinproof","penguinproof"),
    SELFIE("scene_santaselfie","santaselfie"),
    ELF("scene_elfmaker","elfmaker"),
    BOOK("scene_ollieundersea","storybook"),
    CODE("scene_codelab","codelab"),
    GUMBALL("scene_gumball","gumball"),
    RAILROAD("scene_railroad","railroad"),
    PRESENT("scene_presentbounce","presentbounce"),
    EXPRESS("scene_elfexpress","elfexpress"),
    SNOWBALL("scene_snowball","snowball"),
    TRADITIONS("scene_traditions","traditions"),
    TRANSLATIONS("scene_translations","translations"),
    BUILD("scene_build","buildandbolt"),
    SKETCH("scene_quickdraw","speedsketch"),
    CANVAS("scene_canvas","santascanvas"),
    SNOWBOX("scene_snowbox","snowbox"),
    JETPACK("scene_jetpack","jetpack"),
    SEARCH("scene_santasearch","santasearch"),
    DASH("scene_dash","penguindash"),
    SKI("scene_elfski","elfski"),
    GIVING("scene_seasonofgiving","seasonofgiving"),
    RACER("scene_racer","racer"),
    BOOGIE("scene_codeboogie","codeboogie"),
    JAM("scene_jamband","jamband"),
    BATTLE("scene_wrap","wrapbattle"),
    MERCATOR("scene_mercator","mercator"),
    GLIDER("scene_glider","glider"),
    RUNNER("scene_runner","runner"),
    DODGE("scene_snowdodgeball","snowdodgeball"),
    DROP("scene_presentdrop","presentdrop"),
    TOP("top")
}
// animationSoundTriggers.js plays the laugh when the first loop reaches frame 40 of 96.
internal fun playroomLaugh(before: Long, now: Long): Boolean =
    (before * 24 + 56000) / 96000 != (now * 24 + 56000) / 96000

internal val playroomCards = listOf(Stop.BOATLOAD, Stop.MATCHING, Stop.POSTCARD, Stop.LATLONG)
internal val pictureCards = listOf(Stop.BOOK, Stop.MATCHING, Stop.POSTCARD, Stop.LATLONG)
internal val films = listOf(Stop.LIGHT, Stop.LOG, Stop.PENGUIN)
internal val stationCards = listOf(Stop.SELFIE, Stop.ELF, Stop.BOOK)
internal val scienceCards = listOf(Stop.CODE, Stop.GUMBALL, Stop.RAILROAD)
internal val workshopCards = listOf(Stop.PRESENT, Stop.EXPRESS, Stop.SNOWBALL)
internal val kitchenCards = listOf(Stop.TRADITIONS, Stop.TRANSLATIONS, Stop.BUILD)
internal val nurseryCards = listOf(Stop.SKETCH, Stop.CANVAS, Stop.SNOWBOX)
internal val greenhouseCards = listOf(Stop.JETPACK, Stop.SEARCH, Stop.DASH)
internal val wrappingCards = listOf(Stop.SKI, Stop.GIVING, Stop.RACER)
internal val discoCards = listOf(Stop.BOOGIE, Stop.JAM, Stop.BATTLE)
internal val gymCards = listOf(Stop.MERCATOR, Stop.GLIDER, Stop.RUNNER)
internal val footerCards = listOf(Stop.DODGE, Stop.DROP)
internal val animatedCards = listOf(Stop.BOATLOAD, Stop.SELFIE, Stop.ELF) + scienceCards + workshopCards + kitchenCards + nurseryCards + greenhouseCards + wrappingCards + discoCards + gymCards + footerCards

internal const val CARD_WIDTH = 416
internal const val CARD_HEIGHT = 312
internal const val CARD_FOCUS_SCALE = 1.055f

// The same ordered cards drive D-pad movement, the village menu and Android focus targets.
internal class VillageSection(
    val titleKey: String,
    val cards: List<Stop>,
    val cameraY: Int,
    private val sideY: Int,
    private val middleOffset: Int = 0,
    val cardWidth: Int = CARD_WIDTH,
    val cardHeight: Int = CARD_HEIGHT
) {
    init { require(cards.size in 2..4) }

    // Keep three vertical lanes. The two inner playroom cards share the middle lane.
    fun cardForColumn(column: Int, inner: Int = 1): Stop = when (cards.size) {
        2 -> if (column == 2) cards.last() else cards.first()
        4 -> cards[when (column) { 0 -> 0; 2 -> 3; else -> inner }]
        else -> cards[column]
    }

    fun centerX(column: Int) = when (cards.size) {
        2 -> 334 + column * 932
        4 -> 266 + column * 356
        else -> VW / 2 + (column - 1) * 486
    }
    fun centerY(column: Int) = cameraY + sideY + if (column == 1) middleOffset else 0
}

internal val villageSections = listOf(
    // Keep the entire back row of faces below the cards throughout the loop.
    VillageSection("playroom", playroomCards, PLAYROOM + 328, 234,
        cardWidth = 304, cardHeight = 228),
    VillageSection("cinema", films, MOVIES + 12, 384),
    VillageSection("station", stationCards, TRANSIT + 320, 438, -24),
    VillageSection("lab", scienceCards, SCIENCE, 300, 22),
    VillageSection("workshop", workshopCards, WORKSHOP + 96, 562, 42),
    // Keep the stove and the moving cook below the focused middle card.
    VillageSection("kitchen", kitchenCards, KITCHEN - DIVIDER_HEIGHT, 308, -34),
    // Keep the teacher and the young reindeer in view under the middle card.
    VillageSection("nursery", nurseryCards, NURSERY - DIVIDER_HEIGHT, 304, -30),
    VillageSection("greenhouse", greenhouseCards, GREENHOUSE + 110, 340, -38),
    VillageSection("wrapping", wrappingCards, WRAPPING + 302, 308, -24),
    // Leave the DJ and the dancers visible below the centre card.
    VillageSection("disco", discoCards, DISCO - DIVIDER_HEIGHT, 314, -42),
    // Keep the pool and the exercising reindeer above the card row.
    VillageSection("gym", gymCards, GYM - DIVIDER_HEIGHT, 653, -10),
    // Keep Santa visible between the two games and the sleigh below them.
    VillageSection("footer", footerCards, FINALE, 302)
)

private val rows = buildMap {
    for (stop in listOf(Stop.MENU, Stop.SOUND, Stop.CLOCK)) put(stop, -1)
    for (stop in listOf(Stop.FAMILY, Stop.PLAY, Stop.PICK)) put(stop, 0)
    villageSections.forEachIndexed { index, section ->
        section.cards.forEach { put(it, index + 1) }
    }
    put(Stop.TOP, villageSections.size + 1)
}
internal val Stop.row: Int get() = rows.getValue(this)

internal class VillageModel(
    var focus: Stop = Stop.PLAY,
    var page: Int = 0,
    var column: Int = 1,
    var playroomInner: Int = 1
) {
    fun select(next: Stop) {
        focus = next
        if (next.row >= 0) page = next.row
        if (next.row in 1..villageSections.size) {
            val section = villageSections[page - 1]
            // Preserve the entry column for Up/Back until the user actually switches sides.
            if (section.cards.size == 4) {
                val index = section.cards.indexOf(next)
                if (index in 1..2) playroomInner = index
                column = when (index) { 0 -> 0; 3 -> 2; else -> 1 }
            } else if (section.cardForColumn(column) != next) {
                column = if (next == section.cards.last()) 2 else section.cards.indexOf(next)
            }
        }
    }

    fun move(way: Way, showPick: Boolean = true): Stop {
        val section = villageSections.getOrNull(focus.row - 1)
        if (section != null) {
            val index = section.cards.indexOf(focus)
            return when (way) {
                Way.LEFT -> section.cards[maxOf(0, index - 1)]
                Way.RIGHT -> section.cards[minOf(section.cards.lastIndex, index + 1)]
                Way.UP -> inPage(page - 1)
                Way.DOWN -> inPage(page + 1)
            }
        }
        // Only the entrance, header and single return button have special controls.
        val options = when (focus) {
            Stop.MENU -> listOf(Stop.MENU, Stop.SOUND, Stop.MENU, inPage(page))
            Stop.SOUND -> listOf(Stop.MENU, Stop.CLOCK, Stop.SOUND, inPage(page))
            Stop.CLOCK -> listOf(Stop.SOUND, Stop.CLOCK, Stop.CLOCK, inPage(page))
            Stop.PLAY -> listOf(Stop.FAMILY, if (showPick) Stop.PICK else Stop.PLAY, Stop.MENU, inPage(1))
            Stop.FAMILY -> listOf(Stop.FAMILY, Stop.PLAY, Stop.MENU, playroomCards.first())
            Stop.PICK -> listOf(Stop.PLAY, Stop.PICK, Stop.CLOCK, playroomCards.last())
            Stop.TOP -> listOf(Stop.TOP, Stop.TOP, inPage(page - 1), Stop.TOP)
            else -> error("Unregistered village stop: $focus")
        }
        return options[way.ordinal]
    }

    fun inPage(target: Int): Stop = when (target) {
        0 -> Stop.PLAY
        Stop.TOP.row -> Stop.TOP
        else -> villageSections[target - 1].cardForColumn(column, playroomInner)
    }

    fun back(): Stop? = when {
        focus.row == -1 -> inPage(page)
        page > 0 -> inPage(page - 1)
        focus != Stop.PLAY -> Stop.PLAY
        else -> null
    }

    fun camera(): Float = when (page) {
        0 -> 0f
        Stop.TOP.row -> (FINALE_END + FOOTER_HEIGHT - VH).toFloat()
        else -> villageSections[page - 1].cameraY.toFloat()
    }
}

// As in modvil/index.html. Scroll effects run in both directions, including after a jump.
internal fun scrollProgress(scroll:Float, top:Float, height:Float):Float {
    val progress = ((scroll-top+VH)/(height+VH)).coerceIn(0f,1f)
    return ((1 - cos(PI*progress)) * 0.5).toFloat()
}

internal fun countdown(ms:Long):List<String> {
    val t = (ms.coerceAtLeast(0) + 999L) / 1000
    return listOf(t/86400,t/3600%24,t/60%60,t%60).map { it.toString().padStart(2,'0') }
}

// Original card players ease toward a final pose on focus. They never loop at 2 Hz.
internal fun cardPose(elapsed:Long,from:Float,to:Float,duration:Float=500f):Float {
    val phase=(elapsed/duration).coerceIn(0f,1f)
    if(phase==1f)return to
    return from+(to-from)*(1f-2f.pow(-10f*phase))
}

// modvil/animationSoundTriggers.js cues the drop at frame 28 of a 35-frame, 15 fps loop.
internal fun scienceLoopProgress(ms: Long) = (ms * 15 % 35000) / 35000f

internal fun scienceDrip(before: Long, now: Long): Boolean {
    fun drops(ms: Long) = (ms * 15 + (35 - 28) * 1000) / 35000
    return drops(now) > drops(before)
}

internal fun scienceProgress(camera: Float) =
    scrollProgress(camera, SCIENCE.toFloat(), (SCIENCE_END - SCIENCE).toFloat())

internal fun scienceGain(progress: Float) = 1f - kotlin.math.abs(2f * progress - 1f)

internal fun workshopProgress(camera: Float) =
    scrollProgress(camera, WORKSHOP.toFloat(), (WORKSHOP_END - WORKSHOP).toFloat())

internal fun kitchenGain(camera: Float) =
    scienceGain(scrollProgress(camera, KITCHEN.toFloat(), (KITCHEN_END - KITCHEN).toFloat()))

// modvil's desktop kitchen plays layer 1 at 24 fps. Its fire cue is at frame 20.
// Count crossings so a skipped frame or a wrap never repeats the cue.
internal fun kitchenLoopProgress(ms: Long) = (ms % 7000L) / 7000f

internal fun kitchenFire(before: Long, now: Long): Boolean {
    fun crossings(ms: Long) = (ms * 24 + (168 - 20) * 1000) / 168000
    return crossings(now) > crossings(before)
}

internal fun nurseryProgress(camera: Float) =
    scrollProgress(camera, NURSERY.toFloat(), (NURSERY_END - NURSERY).toFloat())

internal fun nurseryLoopProgress(ms: Long) = (ms * 24 % 121000) / 121000f

// The three claps in the 121-frame loop have independent sound triggers.
internal fun nurseryClap(before: Long, now: Long): Boolean {
    fun crossed(frame: Int): Boolean {
        val offset = (121 - frame) * 1000
        return (now * 24 + offset) / 121000 > (before * 24 + offset) / 121000
    }
    return crossed(45) || crossed(65) || crossed(80)
}

internal fun greenhouseProgress(camera: Float) =
    scrollProgress(camera, GREENHOUSE.toFloat(), (GREENHOUSE_END - GREENHOUSE).toFloat())

internal fun greenhouseLoopProgress(ms: Long) = (ms % 5000L) / 5000f

// The swing follows the 73-frame scroll layer, not the 120-frame room loop.
// Detect crossings in either direction and debounce a rapid reversal.
internal class GreenhouseSwing {
    private var previous = Float.NaN
    private var lastSound = -1001L

    fun advance(progress: Float, time: Long): Boolean {
        val frame = progress * 73f
        val before = previous
        previous = frame
        if (before.isNaN() || time - lastSound <= 1000L) return false
        if ((before < 25f) == (frame < 25f)) return false
        lastSound = time
        return true
    }
}

internal fun gymProgress(camera: Float) =
    scrollProgress(camera, GYM.toFloat(), (GYM_END - GYM).toFloat())

// Both gym layers loop at 30 fps. Avoid rounding a frame to an integer millisecond.
internal fun gymLoopProgress(ms: Long, frames: Int): Float {
    val span = frames * 1000L
    return (ms * 30L % span).toFloat() / span
}

// The Web sound group plays on frame 1 of every third 16-frame push-up.
internal fun gymPushUp(before: Long, now: Long): Boolean =
    (before * 30L + 47000L) / 48000L != (now * 30L + 47000L) / 48000L

internal fun discoProgress(camera: Float) =
    scrollProgress(camera, DISCO.toFloat(), (DISCO_END - DISCO).toFloat())

internal fun discoLoopProgress(ms: Long) = (ms % 1000L) / 1000f

// The Web mix loops the kick at 60/101 seconds. Base each beat on the
// elapsed clock so a skipped frame cannot change the tempo.
internal fun discoBeat(ms: Long) = ms * 101L / 60_000L

internal fun wrappingProgress(camera: Float) =
    scrollProgress(camera, WRAPPING.toFloat(), (WRAPPING_END - WRAPPING).toFloat())

internal fun wrappingLoopProgress(ms: Long) = (ms * 24 % 124000) / 124000f

// Detect each animationSoundTriggers.js cue even when the TV skips frames.
// Only the press follows the camera. The two belts and the slide follow the room clock.
internal class WrappingCues {
    private var previous = Float.NaN
    private var lastPress = -1001L

    fun advance(before: Long, now: Long, progress: Float, time: Long): Int {
        fun crossed(frame: Int): Boolean {
            val offset = (124 - frame) * 1000
            return (now * 24 + offset) / 124000 > (before * 24 + offset) / 124000
        }
        var result = 0
        if (crossed(35) || crossed(110)) result = result or SLIDE
        if (crossed(25) || crossed(38) || crossed(95)) result = result or FIRST
        if (crossed(53) || crossed(63) || crossed(68) || crossed(88)) result = result or SECOND
        val frame = progress * 72f
        if (!previous.isNaN() && (previous < 33.5f) != (frame < 33.5f) && time - lastPress > 1000L) {
            result = result or PRESS
            lastPress = time
        }
        previous = frame
        return result
    }

    companion object {
        const val SLIDE = 1
        const val FIRST = 2
        const val SECOND = 4
        const val PRESS = 8
    }
}

// The Web scene checks frames 38 and 74 of its scroll layer. Catch crossings in
// either direction even on a TV that skips the five-frame trigger window.
internal class WorkshopCues {
    private var lastSnow = -1001L
    private var lastJump = -1001L
    private var previous = Float.NaN

    fun advance(progress: Float, time: Long): Int {
        val frame = progress * 178f
        val before = previous
        previous = frame
        if (before.isNaN()) return 0
        val low = minOf(before, frame)
        val high = maxOf(before, frame)
        var cues = 0
        if (low < 38 && high >= 38 && time - lastSnow > 1000) {
            cues = cues or SNOW
            lastSnow = time
        }
        if (low < 74 && high >= 74 && time - lastJump > 1000) {
            cues = cues or JUMP
            lastJump = time
        }
        return cues
    }

    companion object {
        const val SNOW = 1
        const val JUMP = 2
    }
}
