/* Apache-2.0. Native adaptation of Santa Tracker Web storybook, © 2020 Google LLC.
 * Attribution and transformations are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.content.Context
import android.graphics.*
import android.graphics.text.LineBreaker
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.animation.PathInterpolator
import com.google.android.apps.santatracker.R
import java.util.Locale
import kotlin.math.*

/** Per-page text areas from scene.scss, adjusted for the German verses in 16:9. */
internal class BookText(context:Context) {
    private val regular=Typeface.create(context.resources.getFont(R.font.sans),500,false)
    private val script=context.resources.getFont(R.font.lobster)
    private val easing=PathInterpolator(.19f,1f,.22f,1f)
    private val pages=context.assets.open("storybook/de.txt").bufferedReader().use {it.readText()}
        .trimEnd().split("\n\n").map {it.split('\n')}
    private class Verse(val block:StaticLayout,val x:Float,val y:Float,val order:Int)
    private val layouts=HashMap<Int,List<Verse>>()
    fun description(page:Int)=pages[page-1].joinToString(" ")

    private fun layout(text:String,size:Float,w:Int,title:Boolean):StaticLayout {
        val style=TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            textSize=size
            textLocale=Locale.GERMAN
            typeface=if(title) script else regular
            color=Color.WHITE
            setShadowLayer(if(title) 6f else 4f,0f,if(title) 5f else 2f,0xc025095d.toInt())
        }
        return StaticLayout.Builder.obtain(text,0,text.length,style,w)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setBreakStrategy(LineBreaker.BREAK_STRATEGY_BALANCED)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
            .setIncludePad(false)
            .setLineSpacing(0f,if(title) 1f else 1.09f)
            .build()
    }
    private fun compose(page:Int):List<Verse> {
        val parts=pages[page-1]
        val result=ArrayList<Verse>()
        // Coordinates in 1920 × 1080. Fit to a bounded space without clipping any lines.
        fun group(cx:Int,top:Int,w:Int,h:Int,ids:IntRange=parts.indices,size:Float=36.5f,
                  gap:Int=46,middle:Boolean=false,title:Boolean=false) {
            var font=size
            var lines:List<StaticLayout>
            var height:Int
            do {
                lines=ids.map {layout(parts[it],font,w,title)}
                height=lines.sumOf {it.height}+gap*(lines.size-1)
                font-=.5f
            } while(height>h && font>=22f)
            var y=top+if(middle) (h-height)*.5f else 0f
            for((i,block) in lines.withIndex()) {
                result.add(Verse(block,cx-w*.5f,y,ids.first+i))
                y+=block.height+gap
            }
        }
        when(page) {
            1 -> group(960,776,1560,199,size=150f,middle=true,title=true)
            2 -> {
                group(440,92,478,222,0..0)
                group(1480,92,478,222,1..1)
            }
            3 -> group(481,88,534,515)
            4 -> {
                group(484,89,539,555,0..1,gap=34)
                group(1434,616,515,322,2..2)
            }
            5 -> {
                group(455,97,465,318,0..0)
                group(455,422,567,312,1..1,53f)
            }
            6,7 -> group(960,82,550,546,gap=28)
            8,9 -> group(960,233,520,380,middle=true)
            in 10..13 -> group(960,193,538,324,middle=true)
            14 -> group(460,707,609,248,middle=true)
            15 -> {
                group(1376,522,718,215,0..0,63f,middle=true)
                group(1376,739,560,205,1..1,middle=true)
            }
            16 -> group(960,245,600,542,gap=40,middle=true)
            17 -> {
                group(960,208,875,228,0..0,78f,middle=true)
                group(960,613,578,280,1..1)
            }
            18 -> group(960,119,520,317)
            19 -> group(460,141,548,291)
            20 -> group(412,215,522,321)
            21 -> group(964,84,555,325)
            22 -> group(960,340,710,400,size=153.6f,middle=true,title=true)
        }
        return result
    }
    fun draw(c:Canvas,page:Int,elapsed:Long,fade:Float) {
        for(v in layouts.getOrPut(page) {compose(page)}) {
            val age=elapsed-2000L-v.order*1400L
            if(age<0) continue
            val show=(age/700f).coerceIn(0f,1f)
            val rise=easing.getInterpolation((age/1800f).coerceIn(0f,1f))
            val opacity=(255*fade*show).roundToInt().coerceIn(0,255)
            if(opacity==0) continue
            c.save()
            c.translate(v.x,v.y+(1-rise)*30f)
            v.block.paint.alpha=opacity
            v.block.draw(c)
            c.restore()
        }
    }
    fun settled(page:Int)=3800L+(pages[page-1].size-1)*1400L
}
