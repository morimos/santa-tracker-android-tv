/* Licensed under Apache-2.0.
 * Native TV adaptation of Google Santa Tracker Web, Copyright 2020 Google LLC.
 * Original sources, modifications and credits are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow

internal const val VW = 1600
internal const val VH = 900
internal const val MOVIES = 1122
internal const val TRANSIT = 2083
internal const val MODULE_HEIGHT = 1440
internal const val DIVIDER_HEIGHT = 72
internal const val SCIENCE = TRANSIT + MODULE_HEIGHT + DIVIDER_HEIGHT
internal const val SCIENCE_END = SCIENCE + MODULE_HEIGHT + DIVIDER_HEIGHT
internal const val WORKSHOP = SCIENCE_END
internal const val WORKSHOP_END = WORKSHOP + MODULE_HEIGHT + DIVIDER_HEIGHT
// Leave enough room to scroll the last card row completely above the return view.
internal const val FOOTER_HEIGHT = 288
internal const val RETURN_Y = WORKSHOP_END + FOOTER_HEIGHT / 2

internal enum class Way { LEFT, RIGHT, UP, DOWN }
internal enum class Stop(val label:String, val asset:String = "") {
    MENU("Menü"), SOUND("Ton"), CLOCK("Abflugzeit"),
    PLAY("Spielen"), FAMILY("Leitfaden für Familien"), PICK("Empfohlen"),
    LIGHT("Knipst die Lichter aus!", "likealight"),
    LOG("Christklotz", "yulelog"),
    PENGUIN("Pinguin-Passwortschutz","penguinproof"),
    SELFIE("Weihnachtsmann-Selfie","santaselfie"),
    ELF("Wichtelkiste","elfmaker"),
    BOOK("Ollie im Meer","storybook"),
    CODE("Code-Labor","codelab"),
    GUMBALL("Lolli-Flipper","gumball"),
    RAILROAD("Bimmelbahnfahrt","railroad"),
    PRESENT("Geschenkeautomat","presentbounce"),
    EXPRESS("Wichtel-Express","elfexpress"),
    SNOWBALL("Schneeballsturm","snowball"),
    TOP("Zum Dorfanfang")
}
internal val films = listOf(Stop.LIGHT, Stop.LOG, Stop.PENGUIN)
internal val stationCards = listOf(Stop.SELFIE, Stop.ELF, Stop.BOOK)
internal val scienceCards = listOf(Stop.CODE, Stop.GUMBALL, Stop.RAILROAD)
internal val workshopCards = listOf(Stop.PRESENT, Stop.EXPRESS, Stop.SNOWBALL)
internal val previewCards = listOf(Stop.EXPRESS, Stop.SNOWBALL)
internal val animatedCards = listOf(Stop.SELFIE, Stop.ELF) + scienceCards + workshopCards

internal const val CARD_WIDTH = 416
internal const val CARD_HEIGHT = 312
internal const val CARD_FOCUS_SCALE = 1.055f

// The same ordered cards drive D-pad movement, the village menu and Android focus targets.
internal class VillageSection(
    val title: String,
    val cards: List<Stop>,
    val cameraY: Int,
    private val sideY: Int,
    private val middleOffset: Int = 0
) {
    init { require(cards.size == 3) }
    fun centerX(column: Int) = VW / 2 + (column - 1) * 486
    fun centerY(column: Int) = cameraY + sideY + if (column == 1) middleOffset else 0
}

internal val villageSections = listOf(
    VillageSection("Weihnachtskino", films, MOVIES + 12, 384),
    VillageSection("Wichtelbahnhof", stationCards, TRANSIT + 320, 438, -24),
    VillageSection("Forschungslabor", scienceCards, SCIENCE, 300, 22),
    VillageSection("Spielzeugwerkstatt", workshopCards, WORKSHOP + 96, 562, 42)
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
    var column: Int = 1
) {
    fun select(next: Stop) {
        focus = next
        if (next.row >= 0) page = next.row
        if (next.row in 1..villageSections.size) {
            column = villageSections[page - 1].cards.indexOf(next)
        }
    }

    fun move(way: Way): Stop {
        val section = villageSections.getOrNull(focus.row - 1)
        if (section != null) {
            return when (way) {
                Way.LEFT -> section.cards[maxOf(0, column - 1)]
                Way.RIGHT -> section.cards[minOf(section.cards.lastIndex, column + 1)]
                Way.UP -> inPage(page - 1)
                Way.DOWN -> inPage(page + 1)
            }
        }
        // Only the entrance, header and single return button have special controls.
        val options = when (focus) {
            Stop.MENU -> listOf(Stop.MENU, Stop.SOUND, Stop.MENU, inPage(page))
            Stop.SOUND -> listOf(Stop.MENU, Stop.CLOCK, Stop.SOUND, inPage(page))
            Stop.CLOCK -> listOf(Stop.SOUND, Stop.CLOCK, Stop.CLOCK, inPage(page))
            Stop.PLAY -> listOf(Stop.FAMILY, Stop.PICK, Stop.MENU, inPage(1))
            Stop.FAMILY -> listOf(Stop.FAMILY, Stop.PLAY, Stop.MENU, films.first())
            Stop.PICK -> listOf(Stop.PLAY, Stop.PICK, Stop.CLOCK, films.last())
            Stop.TOP -> listOf(Stop.TOP, Stop.TOP, inPage(page - 1), Stop.TOP)
            else -> error("Unregistered village stop: $focus")
        }
        return options[way.ordinal]
    }

    fun inPage(target: Int): Stop = when (target) {
        0 -> Stop.PLAY
        Stop.TOP.row -> Stop.TOP
        else -> villageSections[target - 1].cards[column]
    }

    fun back(): Stop? = when {
        focus.row == -1 -> inPage(page)
        page > 0 -> inPage(page - 1)
        focus != Stop.PLAY -> Stop.PLAY
        else -> null
    }

    fun camera(): Float = when (page) {
        0 -> 0f
        Stop.TOP.row -> (WORKSHOP_END + FOOTER_HEIGHT - VH).toFloat()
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
