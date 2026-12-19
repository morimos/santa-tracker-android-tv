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
internal const val RETURN_Y = WORKSHOP_END + 72

internal enum class Way { LEFT, RIGHT, UP, DOWN }
internal enum class Stop(val row:Int, val label:String, val asset:String = "") {
    MENU(-1,"Menü"), SOUND(-1,"Ton"), CLOCK(-1,"Abflugzeit"),
    PLAY(0,"Spielen"), FAMILY(0,"Leitfaden für Familien"), PICK(0,"Empfohlen"),
    LIGHT(1,"Knipst die Lichter aus!", "likealight"),
    LOG(1,"Christklotz", "yulelog"),
    PENGUIN(1,"Pinguin-Passwortschutz","penguinproof"),
    SELFIE(2,"Weihnachtsmann-Selfie","santaselfie"),
    ELF(2,"Wichtelkiste","elfmaker"),
    BOOK(2,"Ollie im Meer","storybook"),
    CODE(3,"Code-Labor","codelab"),
    GUMBALL(3,"Lolli-Flipper","gumball"),
    RAILROAD(3,"Bimmelbahnfahrt","railroad"),
    PRESENT(4,"Geschenkeautomat","presentbounce"),
    EXPRESS(4,"Wichtel-Express","elfexpress"),
    SNOWBALL(4,"Schneeballsturm","snowball"),
    TOP(4,"Zum Dorfanfang")
}
internal val films = listOf(Stop.LIGHT, Stop.LOG, Stop.PENGUIN)
internal val stationCards = listOf(Stop.SELFIE, Stop.ELF, Stop.BOOK)
internal val scienceCards = listOf(Stop.CODE, Stop.GUMBALL, Stop.RAILROAD)
internal val workshopCards = listOf(Stop.PRESENT, Stop.EXPRESS, Stop.SNOWBALL)
internal val animatedCards = listOf(Stop.SELFIE, Stop.ELF) + scienceCards + workshopCards

internal class VillageModel(
    var focus:Stop = Stop.PLAY,
    var page:Int = 0,
    var column:Int = 1,
    // Preserve the entry column in the lab. Two workshop cards share the left side.
    var workshopFocus: Stop = Stop.PRESENT,
    var workshopLeft: Stop = Stop.PRESENT
) {
    fun select(next:Stop) {
        focus = next
        if (next.row >= 0) page = next.row
        when(next) {
            in films -> column = films.indexOf(next)
            in stationCards -> column = stationCards.indexOf(next)
            in scienceCards -> column = scienceCards.indexOf(next)
            in workshopCards -> {
                workshopFocus = next
                if (next != Stop.SNOWBALL) workshopLeft = next
            }
            else -> Unit
        }
    }

    fun move(way:Way):Stop {
        val options = when (focus) {
            Stop.MENU -> listOf(Stop.MENU, Stop.SOUND, Stop.MENU, inPage())
            Stop.SOUND -> listOf(Stop.MENU, Stop.CLOCK, Stop.SOUND, inPage())
            Stop.CLOCK -> listOf(Stop.SOUND, Stop.CLOCK, Stop.CLOCK, inPage())
            Stop.PLAY -> listOf(Stop.FAMILY, Stop.PICK, Stop.MENU, films[column])
            Stop.FAMILY -> listOf(Stop.FAMILY, Stop.PLAY, Stop.MENU, films[0])
            Stop.PICK -> listOf(Stop.PLAY, Stop.PICK, Stop.CLOCK, films[2])
            Stop.LIGHT, Stop.LOG, Stop.PENGUIN ->
                listOf(films[maxOf(column-1,0)],films[minOf(column+1,2)],Stop.PLAY,stationCards[column])
            Stop.SELFIE, Stop.ELF, Stop.BOOK ->
                listOf(stationCards[maxOf(column-1,0)],stationCards[minOf(column+1,2)],films[column],scienceCards[column])
            Stop.CODE, Stop.GUMBALL, Stop.RAILROAD ->
                listOf(scienceCards[maxOf(column-1,0)],scienceCards[minOf(column+1,2)],stationCards[column],
                    if (focus == Stop.RAILROAD) Stop.SNOWBALL else Stop.PRESENT)
            Stop.PRESENT -> listOf(Stop.PRESENT, Stop.SNOWBALL, scienceCards[column], Stop.EXPRESS)
            Stop.EXPRESS -> listOf(Stop.EXPRESS, Stop.SNOWBALL, Stop.PRESENT, Stop.TOP)
            Stop.SNOWBALL -> listOf(workshopLeft, Stop.SNOWBALL, scienceCards[column], Stop.TOP)
            Stop.TOP -> listOf(Stop.EXPRESS, Stop.SNOWBALL, workshopFocus, Stop.TOP)
        }
        return options[way.ordinal]
    }

    private fun inPage() = when(page) {
        1 -> films[column]
        2 -> stationCards[column]
        3 -> scienceCards[column]
        4 -> workshopFocus
        else -> Stop.PLAY
    }
    fun back():Stop? = when {
        focus.row == -1 -> inPage()
        focus == Stop.TOP -> workshopFocus
        page == 4 -> scienceCards[column]
        page == 3 -> stationCards[column]
        page == 2 -> films[column]
        page == 1 || focus != Stop.PLAY -> Stop.PLAY
        else -> null
    }
    fun camera():Float = when (page) {
        1 -> MOVIES + 31f
        2 -> TRANSIT + when {
            column == 2 -> 0f
            column == 1 -> 146f
            else -> 270f
        }
        4 -> when {
            focus == Stop.TOP -> RETURN_Y + 72f - VH
            workshopFocus == Stop.EXPRESS -> WORKSHOP + 246f
            else -> WORKSHOP.toFloat()
        }
        3 -> when {
            column == 1 -> SCIENCE + 432f
            // Keep the upper-left card below the fixed menu and sound controls.
            else -> (SCIENCE - DIVIDER_HEIGHT).toFloat()
        }
        else -> 0f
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
