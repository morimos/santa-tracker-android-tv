/* Apache-2.0. Native adaptation of Santa Tracker Web elfmaker, © Google LLC.
 * Attribution and transformations are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import java.util.Base64
import kotlin.random.Random

internal enum class MakerArea { CATEGORY, COLOR, ITEM, SHUFFLE, CAMERA, DANCE, SOUND, PHOTO }
internal enum class MakerKey { LEFT, RIGHT, UP, DOWN, OK, BACK, MENU }
internal enum class MakerAction { NONE, TYPE, COLOR, ITEM, SHUFFLE, CAPTURE, CLOSE, SAVE, DANCE, SOUND, EXIT }

/** The displayed order includes Suit. In the web format it has a colour but no item. */
internal class MakerModel(val counts:IntArray,val palettes:List<List<String>>,val random:Random=Random.Default) {
    var area=MakerArea.CATEGORY
        private set
    var category=0
        private set
    var photoOption=0
        private set
    val choices=IntArray(8)
    val colors=IntArray(8) {if(palettes[it].isEmpty()) 0 else random.nextInt(palettes[it].size)}
    val item get()=choices[category]
    val color get()=colors[category]
    val hasColors get()=palettes[category].isNotEmpty()
    val hasItems get()=counts[category]>0
    private val slots=listOf(0,2,3,4,5,6,7)
    private val tones=listOf(0,2,1,3,4,5,6)
    fun encode():String {
        val fields=slots.map {choices[it].toString()}+"|"+tones.map {palettes[it][colors[it]]}
        return Base64.getEncoder().encodeToString(fields.joinToString(",").toByteArray())
    }
    fun restore(data:String?):Boolean {
        if(data==null || data.length>300) return false
        val parts=try { String(Base64.getDecoder().decode(data)).split(",") }
            catch(_:IllegalArgumentException) { return false }
        if(parts.size!=15 || parts[7]!="|") return false
        val selected=slots.mapIndexed { i,k ->
            val n=parts[i].toIntOrNull() ?: return false
            if(n !in 0 until counts[k]) return false
            n
        }
        val swatches=tones.mapIndexed { i,k ->
            palettes[k].indexOf(parts[8+i]).also { if(it<0) return false }
        }
        slots.forEachIndexed { i,k->choices[k]=selected[i] }
        tones.forEachIndexed { i,k->colors[k]=swatches[i] }
        return true
    }
    fun restoreFocus(index:Int,section:String?) {
        category=index.coerceIn(0,7)
        val a=MakerArea.entries.firstOrNull { it.name==section } ?: return
        area=when {
            a==MakerArea.PHOTO -> MakerArea.CAMERA
            a==MakerArea.COLOR && !hasColors || a==MakerArea.ITEM && !hasItems -> MakerArea.CATEGORY
            else -> a
        }
    }
    private fun shuffle() {
        // Web version gives the first entry double weight.
        slots.forEach { choices[it]=random.nextInt(counts[it]+1)%counts[it] }
        tones.forEach { colors[it]=random.nextInt(palettes[it].size) }
    }
    fun closePhoto() { area=MakerArea.CAMERA }
    private fun enter() { area=if(hasColors) MakerArea.COLOR else MakerArea.ITEM }
    fun press(key:MakerKey):MakerAction {
        val oldCategory=category
        val oldItem=item
        val oldColor=color
        if(area==MakerArea.PHOTO) {
            when(key) {
                MakerKey.BACK -> {closePhoto(); return MakerAction.CLOSE}
                MakerKey.OK -> {
                    if(photoOption==0) return MakerAction.SAVE
                    closePhoto()
                    return MakerAction.CLOSE
                }
                MakerKey.MENU -> return MakerAction.NONE
                else -> photoOption=1-photoOption
            }
            return MakerAction.NONE
        }
        if(key==MakerKey.BACK) {
            if(area==MakerArea.CATEGORY) return MakerAction.EXIT
            area=MakerArea.CATEGORY
            return MakerAction.NONE
        }
        if(key==MakerKey.MENU) {
            area=if(area==MakerArea.CAMERA) MakerArea.CATEGORY else MakerArea.CAMERA
            return MakerAction.NONE
        }
        val x=when(key) { MakerKey.LEFT->-1; MakerKey.RIGHT->1; else->0 }
        val y=when(key) { MakerKey.UP->-1; MakerKey.DOWN->1; else->0 }
        when(area) {
            MakerArea.CATEGORY -> when {
                key==MakerKey.OK -> enter()
                y<0 && category<4 -> area=MakerArea.CAMERA
                y!=0 -> category=(category+4)%8
                x>0 && category%4==3 -> enter()
                x<0 && category%4==0 -> area=MakerArea.CAMERA
                else -> category+=x
            }
            MakerArea.COLOR -> {
                val n=palettes[category].size
                val width=(n+1)/2
                val col=color%width
                when {
                    key==MakerKey.OK -> area=if(hasItems) MakerArea.ITEM else MakerArea.CATEGORY
                    x<0 && col==0 -> area=MakerArea.CATEGORY
                    x>0 && (col==width-1 || color==n-1) -> area=if(hasItems) MakerArea.ITEM else MakerArea.CATEGORY
                    x!=0 -> colors[category]+=x
                    y<0 && color<width -> area=MakerArea.DANCE
                    y>0 && color>=width -> area=if(hasItems) MakerArea.ITEM else MakerArea.CATEGORY
                    y!=0 -> colors[category]=(color+width*y).coerceIn(0,n-1)
                }
            }
            MakerArea.ITEM -> when {
                y<0 -> area=MakerArea.DANCE
                y>0 || key==MakerKey.OK -> area=MakerArea.CATEGORY
                x<0 && item==0 -> area=if(hasColors) MakerArea.COLOR else MakerArea.CATEGORY
                x!=0 -> choices[category]=(item+x)%counts[category]
            }
            MakerArea.CAMERA,MakerArea.SHUFFLE,MakerArea.DANCE,MakerArea.SOUND -> when {
                key==MakerKey.OK -> return when(area) {
                    MakerArea.CAMERA -> { area=MakerArea.PHOTO; photoOption=0; MakerAction.CAPTURE }
                    MakerArea.SHUFFLE -> { shuffle(); MakerAction.SHUFFLE }
                    MakerArea.SOUND -> MakerAction.SOUND
                    else -> MakerAction.DANCE
                }
                y<0 -> area=MakerArea.SHUFFLE
                y>0 -> area=if(area==MakerArea.SHUFFLE) MakerArea.CAMERA else MakerArea.CATEGORY
                x!=0 -> area=when(area) {
                    MakerArea.CAMERA,MakerArea.SHUFFLE -> if(x>0) MakerArea.DANCE else MakerArea.SOUND
                    MakerArea.DANCE -> if(x>0) MakerArea.SOUND else MakerArea.CAMERA
                    else -> if(x>0) MakerArea.CAMERA else MakerArea.DANCE
                }
            }
            MakerArea.PHOTO -> error("handled above")
        }
        return when {
            category!=oldCategory -> MakerAction.TYPE
            item!=oldItem -> MakerAction.ITEM
            color!=oldColor -> MakerAction.COLOR
            else -> MakerAction.NONE
        }
    }
}
