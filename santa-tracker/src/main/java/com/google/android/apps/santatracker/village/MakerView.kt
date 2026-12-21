/* Apache-2.0. Native adaptation of Santa Tracker Web elfmaker, © Google LLC.
 * Attribution and transformations are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.graphics.*
import android.os.SystemClock
import android.view.View
import androidx.core.graphics.PathParser
import com.google.android.apps.santatracker.R
import kotlin.math.*

// Keep the editor's controls above the lower TV margin. The portrait uses the full scene.
private const val EDITOR_LIFT = 48f

internal class MakerView(context: android.content.Context) : View(context) {
    private val ui = context.viewText()
    private val returnHint = ui[context.studioReturn("category_nav", "cinema_category_nav")]
    val art=MakerArt(context.assets)
    private val m=art.model
    private val brush=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val bold=Typeface.create(resources.getFont(R.font.sans),720,false)
    private val script=resources.getFont(R.font.lobster)
    private val ink=0xff20355b.toInt()
    private val blue=0xff2054cb.toInt()
    private val teal=0xff25becb.toInt()
    private val purple=0xff824eff.toInt()
    private val red=0xffff3333.toInt()
    private val white=Color.WHITE
    private val yellow=0xffffd039.toInt()
    private val categories=listOf(ui["body"],ui["suit"],ui["hair"],ui["glasses"],ui["earrings"],ui["hats"],ui["accessories"],ui["background"])
    private val colorNames=listOf(ui["skin"],ui["suit_color"],ui["hair_color"],ui["glasses_color"],ui["color"],ui["color"],ui["color"],"")
    private val previewNames=listOf(ui["character"],"",ui["style"],ui["glasses"],ui["earwear"],ui["headwear"],ui["accessories"],ui["background"])
    private val box=RectF()
    private val clip=Path()
    private val bar=Picture()
    private var barChanged=true
    fun selectionChanged() {
        barChanged=true
        contentDescription=when(m.area) {
            MakerArea.CATEGORY -> ui["category"]+" "+categories[m.category]
            MakerArea.COLOR -> colorNames[m.category]+" "+ui("number_of",m.color+1,m.palettes[m.category].size)
            MakerArea.ITEM -> previewNames[m.category]+" "+ui("number_of",m.item+1,m.counts[m.category])
            MakerArea.SHUFFLE -> ui["random"]
            MakerArea.CAMERA -> ui["photo"]
            MakerArea.DANCE -> ui["dance"]
            MakerArea.SOUND -> if(muted) ui["unmute_sound"] else ui["mute_sound"]
            MakerArea.PHOTO -> if(m.photoOption==0) ui["save"] else ui["continue_edit"]
        }
        invalidate()
    }
    private val picture=RectF(0f,10f,1600f,626f)
    private val instructions=LinearGradient(0f,634f,0f,650f,0x00000000,0x1e000000,Shader.TileMode.CLAMP)
    private val iconCamera=icon("M9 3L7 5H4A2 2 0 0 0 2 7V19A2 2 0 0 0 4 21H20A2 2 0 0 0 22 19V7A2 2 0 0 0 20 5H17L15 3H9ZM12 8A5 5 0 1 1 12 18A5 5 0 1 1 12 8M12 9.8A3.2 3.2 0 1 1 12 16.2A3.2 3.2 0 1 1 12 9.8")
    private val iconRandom=icon("M10.59 9.17L5.41 4 4 5.41 9.17 10.59ZM14.5 4L16.54 6.04 4 18.59 5.41 20 17.96 7.46 20 9.5V4ZM14.83 13.41L13.41 14.83 16.55 17.97 14.5 20H20V14.5L17.96 16.54Z")
    private val iconSpeaker=icon("M3 9V15H7L12 20V4L7 9ZM14 8.82V15.18C16.66 13.95 16.66 10.05 14 8.82ZM14 3.23V5.3C21.28 7.41 21.28 16.59 14 18.7V20.77C23.35 18.7 23.35 5.3 14 3.23Z")
    private val iconMute=icon("M2 4.27L3.27 3 21 20.73 19.73 22 12 14.27V20L7 15H3V9H6.73ZM12 4V8.46L9.77 6.23ZM14 3.23V5.3C18 6.43 20.1 10.54 18.73 15.18L20.24 16.69C23 10.71 19.75 4.52 14 3.23ZM14 8.82V10.46L16.2 12.66C16.56 11.08 15.54 9.45 14 8.82Z")
    private fun icon(path:String)=checkNotNull(PathParser.createPathFromPathData(path)).apply {fillType=Path.FillType.EVEN_ODD}
    var muted=true
    var playing=false
        set(value) { field=value;previous=0L;invalidate() }
    private var previous=0L
    private var shot:Bitmap?=null
    private var captured=0L
    var saving=false
        set(value) {field=value;invalidate()}
    fun capture() {
        shot=art.photo()
        captured=SystemClock.uptimeMillis()
    }
    fun snapshot()=shot
    fun dismiss() {shot=null}
    private fun Canvas.fill(x:Float,y:Float,w:Float,h:Float,r:Float,color:Int) {
        brush.color=color
        drawRoundRect(x,y,x+w,y+h,r,r,brush)
    }
    private fun Canvas.word(text:String,x:Float,y:Float,size:Float,color:Int=ink,font:Typeface=bold,limit:Float=260f) {
        brush.typeface=font
        brush.textAlign=Paint.Align.CENTER
        brush.textSize=size
        brush.fitLabel(text,limit)
        brush.color=color
        drawText(text,x,y,brush)
    }
    private fun Canvas.ring(x:Float,y:Float,r:Float) {
        brush.style=Paint.Style.STROKE
        brush.strokeWidth=10f;brush.color=white
        drawCircle(x,y,r,brush)
        brush.strokeWidth=5f;brush.color=blue
        drawCircle(x,y,r,brush)
        brush.style=Paint.Style.FILL
    }
    private fun Canvas.action(area:MakerArea,x:Float,y:Float,label:String,color:Int,icon:Path) {
        val active=m.area==area
        val radius=if(active) 43f else 37f
        brush.color=0x45173767
        drawCircle(x+9,y+13,radius,brush)
        brush.color=color
        drawCircle(x,y+6,radius,brush)
        brush.color=0x33000000
        drawCircle(x,y+6,radius,brush)
        brush.color=color
        drawCircle(x,y,radius,brush)
        if(active) {
            ring(x,y,radius+6f)
            val direction=if(x<800) 1 else -1
            val cx=x+direction*164f
            fill(cx-98,y-24,196f,48f,24f,ink)
            word(label,cx,y+8,21f,white,limit=170f)
        }
        save()
        translate(x-22f,y-22f);scale(44f/24f,44f/24f)
        brush.color=white
        drawPath(icon,brush)
        restore()
    }
    private fun Canvas.tools() {
        art.image(this,"tray",34f,174f,126f,315f)
        action(MakerArea.SHUFFLE,97f,260f,ui["random"],0xffad00ad.toInt(),iconRandom)
        action(MakerArea.CAMERA,97f,377f,ui["photo"],red,iconCamera)
        action(MakerArea.SOUND,1500f,317f,if(muted)ui["unmute_sound"] else ui["mute_sound"],
            0xff2aab5d.toInt(),if(muted)iconMute else iconSpeaker)
        if(m.area==MakerArea.DANCE) {
            fill(1010f,270f,212f,52f,26f,blue)
            word(ui["dance_key"],1116f,304f,24f,white)
        }
    }

    private fun Canvas.categories() {
        fill(0f,650f,366f,250f,0f,0xfff0f2f5.toInt())
        word(categories[m.category],198f,688f,30f,ink,script)
        for(i in 0..7) {
            val x=85f+(i%4)*75
            val y=739f+(i/4)*75
            if(i==m.category) {
                brush.color=yellow
                drawCircle(x,y,31f,brush)
                if(m.area==MakerArea.CATEGORY) ring(x,y,34f)
            }
            art.image(this,"icon$i",x-29f,y-29f,58f,58f)
        }
    }
    private fun Canvas.swatches(start:Float,end:Float) {
        val n=art.model.palettes[m.category].size
        val wide=m.category==1
        val cols=if(wide) 5 else (n+1)/2
        val step=if(wide) 120f else 68f
        val mid=(start+end)/2f
        word(colorNames[m.category],mid,687f,22f)
        for(i in 0 until n) {
            val x=mid+step*(i%cols-(cols-1)/2f)
            val y=739f+(i/cols)*75
            val tint=art.color(m.category,i)
            brush.color=tint
            drawCircle(x,y,26f,brush)
            if(i==m.color) {
                if(m.area==MakerArea.COLOR) ring(x,y,32f)
                brush.strokeWidth=8f
                brush.strokeCap=Paint.Cap.ROUND
                brush.color=0x55000000
                drawLine(x-10,y,x-3,y+7,brush)
                drawLine(x-3,y+7,x+11,y-8,brush)
                brush.strokeWidth=4.5f
                brush.color=white
                drawLine(x-10,y-1,x-3,y+6,brush)
                drawLine(x-3,y+6,x+11,y-9,brush)
                brush.strokeCap=Paint.Cap.BUTT
            }
        }
    }
    private fun Canvas.items(left:Float) {
        val total=m.counts[m.category]
        val width=1540f-left
        val count=min(total,(width/112f).toInt())
        val first=(m.item-count/2).coerceIn(0,total-count)
        val step=min(154f,width/count)
        val mid=left+width/2
        word(previewNames[m.category]+"   ·   "+(m.item+1)+" / "+total,mid,687f,22f)
        val x0=mid-step*count/2
        if(first>0) word("‹",x0-18f,787f,42f,blue)
        if(first+count<total) word("›",x0+step*count+18f,787f,42f,blue)
        for(i in first until first+count) {
            val selected=m.item==i
            val x=x0+(i-first)*step+6
            val w=step-12f
            val focus=selected&&m.area==MakerArea.ITEM
            if(selected) fill(x-5,700f,w+10,146f,18f,if(focus)blue else teal)
            fill(x,705f,w,136f,13f,if(focus)0xffe6f4ff.toInt() else 0xfff3f3f3.toInt())
            box.set(x,705f,x+w,841f)
            clip.rewind()
            clip.addRoundRect(box,13f,13f,Path.Direction.CW)
            save()
            clipPath(clip)
            art.preview(this,box,i)
            restore()
        }
    }
    private fun Canvas.footer() {
        save()
        translate(0f,-EDITOR_LIFT)
        fill(0f,650f,1600f,250f,0f,white)
        categories()
        val end=when(m.category) {0,3->622f;1->1550f;2->693f;7->370f;else->755f}
        if(m.hasColors) swatches(366f,end)
        if(m.hasItems) items(end+34f)
        restore()
        fill(0f,855f-EDITOR_LIFT,1600f,45f+EDITOR_LIFT,0f,0xfff0f2f5.toInt())
        val hint=when(m.area) {
            MakerArea.CATEGORY -> returnHint
            MakerArea.COLOR -> ui("color_nav",if(m.hasItems) ui["next_button"] else ui["apply"])
            MakerArea.ITEM -> ui["item_nav"]
            else -> ui["action_nav"]
        }
        word(hint,800f,841f,27f,ink,limit=1440f)
    }
    private fun Canvas.polaroid(bitmap:Bitmap,now:Long) {
        drawColor(0x630b2144)
        val t=(now-captured).toFloat()
        val f=((t-120)/630f).coerceIn(0f,1f)
        val ease=1f-(1f-f).pow(4)
        save()
        translate(1175f,316f-620f*(1f-ease))
        rotate(360f*(1-ease)+sin(t*.00157f)*2f)
        scale(ease,ease)
        fill(-172f,-253f,360f,550f,5f,0x42000000)
        fill(-181f,-267f,362f,551f,5f,white)
        box.set(-169f,-255f,169f,273.125f)
        drawBitmap(bitmap,null,box,brush)
        restore()
        fill(0f,650f,1600f,250f,0f,white)
        word(if(saving)ui["saving"] else ui["portrait"],800f,715f,42f,ink,script,630f)
        for(i in 0..1) {
            val x=620f+i*360
            if(m.photoOption==i) fill(x-174,748f,348f,81f,42f,blue)
            fill(x-168,754f,336f,69f,35f,white)
            val focus=m.photoOption==i
            fill(x-163,759f,326f,59f,30f,if(focus)purple else 0xffe9eef8.toInt())
            word(if(i==0)ui["save"] else ui["continue_edit"],x,797f,23f,if(focus)white else ink)
        }
        if(t<300) drawColor(((1f-abs(t/150f-1f))*255).toInt().shl(24) or 0xffffff)
    }

    override fun onDraw(canvas:Canvas)=with(canvas) {
        val now=SystemClock.uptimeMillis()
        if(previous!=0L && playing) art.moves.advance(min((now-previous)/1000f,.1f))
        previous=now
        scale(width/1600f,height/900f)
        val image=shot
        val lift=if(image==null) EDITOR_LIFT else 0f
        save()
        clipRect(0f,0f,1600f,650f-lift)
        art.background(this,1600f,650f-lift)
        picture.bottom=626f-lift
        art.live(this,picture)
        translate(0f,-lift)
        brush.shader=instructions
        drawRect(0f,634f,1600f,650f,brush)
        brush.shader=null
        restore()
        if(image!=null) polaroid(image,now)
        else {
            tools()
            // Record once per edit. Idle movement only redraws the main figure.
            if(barChanged) {
                val layer=bar.beginRecording(1600,900)
                layer.footer()
                bar.endRecording()
                barChanged=false
            }
            drawPicture(bar)
        }
        if(playing) postInvalidateDelayed(25L)
    }
}
