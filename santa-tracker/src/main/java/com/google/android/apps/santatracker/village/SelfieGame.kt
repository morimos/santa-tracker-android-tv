/* Apache-2.0. Native adaptation of Santa Tracker Web santaselfie, © Google LLC.
 * Attribution and transformations are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import kotlin.math.*

internal enum class SelfieTool(val label:String,val image:String) {
    CLIP("Haarschneider","clipper"), GROW("Haarwuchs","hairgrow"),
    CLEAN("Reinigung","hairclean"), DRY("Föhn","hairdryer--left"),
    RED("Rot","spray--red"), ORANGE("Orange","spray--orange"),
    YELLOW("Gelb","spray--yellow"), GREEN("Grün","spray--green"),
    CYAN("Türkis","spray--cyan"), PURPLE("Lila","spray--purple"),
    PINK("Rosa","spray--pink"), BLUE("Blau","spray--blue"),
    CUSTOM("Eigene Farbe","spray--custom"), DOTS("Punkte","spray--whitedots"),
    WAVE("Wellen","spray--wave"), TRIANGLE("Dreiecke","spray--triangle"),
    CANE("Zuckerstange","decorations/candycane"), GINGER("Lebkuchen","decorations/gingerbread"),
    STAR("Stern","decorations/star"), TEDDY("Teddybär","decorations/teddybear"),
    SNOW("Schneemann","decorations/snowman"), BALL("Kugel","decorations/bauble"),
    BOW("Schleife","decorations/bow"), HOLLY("Stechpalme","decorations/holly"),
    BULB("Lämpchen","decorations/lightbulb"), FLAKE("Schneeflocke","decorations/snowflake"),
    GIFT("Geschenk","decorations/gift"), BELL("Glocke","decorations/bell"),
    TREE("Tannenbaum","decorations/tree"), WREATH("Kranz","decorations/wreath"),
    HAND("Bart ziehen","");

    val decoration get()=this in CANE..WREATH
}

internal enum class SelfieArea { TABS, TOOLS, EDIT, ACTIONS, COLOR, PHOTO, RESET }
internal enum class SelfieKey(val dx:Int=0,val dy:Int=0) { LEFT(-1), RIGHT(1), UP(0,-1), DOWN(0,1), OK, BACK, MENU }
internal enum class SelfieAction { NONE, CLICK, PICK, PLACE, START, STOP, CAPTURE, CLOSE, SAVE, EXIT, SOUND, LIMIT, MISS }

internal class SelfieGame {
    val beard=SelfieBeard()
    var area=SelfieArea.TOOLS
        private set
    var index=0
        private set
    var action=0
        private set
    var confirm=false
        private set
    var active=false
        private set
    var x=600f
        private set
    var y=870f
        private set
    var colorX=5
        private set
    var colorY=13
        private set
    var custom=0xffa0522d.toInt()
        private set
    val decor get()=index>=16
    val tool get()=if(area==SelfieArea.EDIT && hand) SelfieTool.HAND else SelfieTool.entries[index]
    val onFace get()=area==SelfieArea.EDIT
    val preview get()=area==SelfieArea.PHOTO || area==SelfieArea.RESET
    val nearNose get()=onFace && active && tool==SelfieTool.CLIP && hypot(x-600f,y-674f)<120f
    private var hand=false

    companion object {
        // colorpicker.js, including the neutral strip. On TV the marker has discrete positions.
        fun colorAt(col:Int,row:Int):Int {
            val fy=row/20.0
            val h=(col-1)/36.0*6
            val l=.92-fy*.80
            fun channel(offset:Int):Int {
                val pure=(abs((h+offset)%6-3)-1).coerceIn(0.0,1.0)
                val v=when { col==0 -> 1-fy; l>=.5 -> pure+(1-pure)*(2*l-1); else -> pure*2*l }
                return (v*255).roundToInt()
            }
            return -0x1000000 or (channel(0) shl 16) or (channel(4) shl 8) or channel(2)
        }
    }

    fun stop() { active=false; beard.endStroke() }
    fun tick() { beard.tick(if(active) tool else null,x,y) }
    fun move(key:SelfieKey,step:Float) {
        if(!onFace) return
        val oldX=x; val oldY=y
        x=(x+key.dx*step).coerceIn(270f,930f)
        y=(y+key.dy*step).coerceIn(390f,1250f)
        if(active) beard.stroke(tool,x,y,x-oldX,y-oldY,custom)
    }
    fun closeDialog() { area=SelfieArea.ACTIONS; confirm=false }
    private fun edit():SelfieAction {
        if(tool.decoration) {
            val p=beard.closest(x,y,true) ?: return SelfieAction.MISS
            p.ornament=index-15; p.ox=x-p.x; p.oy=y-p.y
            return SelfieAction.PLACE
        }
        if(active) { stop(); return SelfieAction.STOP }
        if(tool==SelfieTool.CUSTOM && !beard.canUse(custom)) return SelfieAction.LIMIT
        active=true
        beard.stroke(tool,x,y,0f,0f,custom)
        return SelfieAction.START
    }
    private fun back():SelfieAction {
        stop()
        when(area) {
            SelfieArea.EDIT -> {
                area=if(hand) SelfieArea.ACTIONS else SelfieArea.TOOLS
                hand=false
            }
            SelfieArea.COLOR,SelfieArea.TABS,SelfieArea.ACTIONS -> area=SelfieArea.TOOLS
            SelfieArea.PHOTO,SelfieArea.RESET -> { closeDialog(); return SelfieAction.CLOSE }
            SelfieArea.TOOLS -> return SelfieAction.EXIT
        }
        return SelfieAction.CLICK
    }
    fun press(key:SelfieKey):SelfieAction {
        if(key==SelfieKey.BACK) return back()
        if(key==SelfieKey.MENU && !preview) {
            stop(); hand=false
            area=if(area==SelfieArea.ACTIONS) SelfieArea.TOOLS else SelfieArea.ACTIONS
            action=0
            return SelfieAction.CLICK
        }
        val ok=key==SelfieKey.OK
        when(area) {
            SelfieArea.TABS -> when {
                key.dy>0 || ok -> area=SelfieArea.TOOLS
                key.dx<0 -> index=0
                key.dx>0 && decor -> { action=0; area=SelfieArea.ACTIONS }
                key.dx>0 -> index=16
            }
            SelfieArea.TOOLS -> {
                val top=if(decor) 16 else 0
                val end=if(decor) 29 else 15
                when {
                    ok -> {
                        area=if(tool==SelfieTool.CUSTOM) SelfieArea.COLOR else SelfieArea.EDIT
                        return SelfieAction.PICK
                    }
                    key.dy<0 && index<top+4 -> area=SelfieArea.TABS
                    key.dx>0 && (index%4==3 || index==end) -> {
                        action=(index-top)/4
                        area=SelfieArea.ACTIONS
                    }
                    key.dx<0 && index%4==0 -> { index=if(decor) 0 else 16 }
                    key.dy>0 && index>=top+12 -> return SelfieAction.NONE
                    else -> index=(index+key.dx+key.dy*4).coerceIn(top,end)
                }
            }
            SelfieArea.EDIT -> {
                if(ok) return edit()
                move(key,20f)
                return SelfieAction.NONE
            }
            SelfieArea.ACTIONS -> when {
                key.dx<0 -> area=SelfieArea.TOOLS
                key.dy!=0 -> action=(action+key.dy+4)%4
                ok -> when(action) {
                    0 -> { area=SelfieArea.PHOTO; confirm=false; return SelfieAction.CAPTURE }
                    1 -> { hand=true; area=SelfieArea.EDIT; return SelfieAction.PICK }
                    2 -> return SelfieAction.SOUND
                    3 -> { area=SelfieArea.RESET; confirm=false }
                }
            }
            SelfieArea.COLOR -> {
                if(ok) {
                    val chosen=colorAt(colorX,colorY)
                    if(!beard.canUse(chosen)) return SelfieAction.LIMIT
                    custom=chosen; area=SelfieArea.EDIT
                    return SelfieAction.PICK
                }
                colorX=(colorX+key.dx).coerceIn(0,36)
                colorY=(colorY+key.dy).coerceIn(0,20)
            }
            SelfieArea.PHOTO,SelfieArea.RESET -> {
                if(key.dx!=0) confirm=key.dx>0
                if(ok) {
                    if(confirm && area==SelfieArea.PHOTO) return SelfieAction.SAVE
                    if(confirm) {
                        beard.reset(); x=600f; y=870f
                        index=0; area=SelfieArea.TOOLS; confirm=false
                    } else closeDialog()
                    return SelfieAction.CLOSE
                }
            }
        }
        return SelfieAction.CLICK
    }
}
