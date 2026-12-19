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
    TOP(2,"Zum Dorfanfang")
}
internal val films = listOf(Stop.LIGHT, Stop.LOG, Stop.PENGUIN)
internal val previews = listOf(Stop.SELFIE, Stop.ELF, Stop.BOOK)

internal class VillageModel(
    var focus:Stop = Stop.PLAY,
    var page:Int = 0,
    var column:Int = 1
) {
    fun select(next:Stop) {
        focus = next
        if (next.row >= 0) page = next.row
        when(next) {
            in films -> column = films.indexOf(next)
            in previews -> column = previews.indexOf(next)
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
                listOf(films[maxOf(column-1,0)],films[minOf(column+1,2)],Stop.PLAY,previews[column])
            Stop.SELFIE, Stop.ELF, Stop.BOOK ->
                listOf(previews[maxOf(column-1,0)],previews[minOf(column+1,2)],films[column],Stop.TOP)
            Stop.TOP -> listOf(Stop.SELFIE,Stop.BOOK,previews[column],Stop.TOP)
        }
        return options[way.ordinal]
    }

    private fun inPage() = when(page) { 1 -> films[column]; 2 -> previews[column]; else -> Stop.PLAY }
    fun back():Stop? = when {
        focus.row == -1 -> inPage()
        page == 2 -> films[column]
        page == 1 || focus != Stop.PLAY -> Stop.PLAY
        else -> null
    }
    fun camera():Float = when (page) {
        1 -> MOVIES + 31f
        2 -> TRANSIT + when {
            focus == Stop.TOP -> 540f
            column == 2 -> 0f
            column == 1 -> 146f
            else -> 270f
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
internal fun cardPose(elapsed:Long,from:Float,to:Float):Float {
    val phase=(elapsed/500f).coerceIn(0f,1f)
    if(phase==1f)return to
    return from+(to-from)*(1f-2f.pow(-10f*phase))
}
