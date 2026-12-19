package com.google.android.apps.santatracker.village

import org.junit.Assert.*
import org.junit.Test
import java.util.Base64
import kotlin.random.Random

class MakerModelTest {
    private val counts=intArrayOf(7,0,39,3,9,10,10,10)
    private val colors=listOf("red","orange","yellow","green","blue","cyan","indigo","purple","pink","brown")
    private val palettes=listOf((0..4).map{"skin$it"},colors,
        listOf("blonde","copper","strawberry","h.red","burgundy","brunette","black"),
        listOf("black","indigo","pink","gray","white"),colors,colors,colors,emptyList())
    private fun model()=MakerModel(counts,palettes,Random(38))
    private fun b64(value:String)=Base64.getEncoder().encodeToString(value.toByteArray())

    @Test fun compatibleWithWebSerializationAndPropertyOrder() {
        val code=b64("3,25,2,7,9,6,8,|,skin2,h.red,cyan,white,purple,yellow,red")
        val m=model()
        assertTrue(m.restore(code))
        assertArrayEquals(intArrayOf(3,0,25,2,7,9,6,8),m.choices)
        assertArrayEquals(intArrayOf(2,5,3,4,7,2,0,0),m.colors)
        assertEquals(code,m.encode())
    }
    @Test fun invalidPresetsCannotPartiallyOverwriteAnElf() {
        val m=model()
        val before=m.encode()
        for(data in listOf(null,"*","",b64("3,39,2,7,9,6,8,|,skin2,h.red,cyan,white,purple,yellow,red"),
            b64("3,25,2,7,9,6,8,|,skin2,h.red,cyan,white,purple,yellow,unknown"))) {
            assertFalse(m.restore(data))
            assertEquals(before,m.encode())
        }
    }
    @Test fun everyCategoryItemAndSwatchIsReachable() {
        for(i in 0..7) {
            val m=model()
            if(i>=4) m.press(MakerKey.DOWN)
            repeat(i%4) { m.press(MakerKey.RIGHT) }
            assertEquals(i,m.category)
            m.press(MakerKey.OK)
            if(m.hasColors) {
                val n=palettes[i].size
                val width=(n+1)/2
                val seen=mutableSetOf<Int>()
                m.colors[i]=0
                repeat(width) {
                    seen+=m.color
                    if(it+1<width) m.press(MakerKey.RIGHT)
                }
                m.press(MakerKey.DOWN)
                repeat(n-width) {
                    seen+=m.color
                    if(it+1<n-width) m.press(MakerKey.LEFT)
                }
                assertEquals((0 until n).toSet(),seen)
                m.press(MakerKey.OK)
            }
            if(m.hasItems) {
                for(j in 0 until counts[i]) {
                    assertEquals(MakerArea.ITEM,m.area)
                    assertEquals(j,m.item)
                    m.press(MakerKey.RIGHT)
                }
                assertEquals(0,m.item)
                m.press(MakerKey.OK)
            }
            assertEquals(MakerArea.CATEGORY,m.area)
        }
    }
    @Test fun photoOnlySavesOnExplicitSelection() {
        val m=model()
        m.press(MakerKey.MENU)
        assertEquals(MakerAction.CAPTURE,m.press(MakerKey.OK))
        m.press(MakerKey.RIGHT)
        assertEquals(MakerAction.CLOSE,m.press(MakerKey.OK))
        assertEquals(MakerArea.CAMERA,m.area)
        m.press(MakerKey.OK)
        assertEquals(MakerAction.CLOSE,m.press(MakerKey.BACK))
        m.press(MakerKey.OK)
        assertEquals(MakerAction.SAVE,m.press(MakerKey.OK))
        m.closePhoto()
        assertEquals(MakerAction.NONE,m.press(MakerKey.BACK))
        assertEquals(MakerAction.EXIT,m.press(MakerKey.BACK))
    }
    @Test fun shuffleProducesRestorableChoicesAndDanceDoesNotChangeThem() {
        val m=model()
        m.press(MakerKey.UP); m.press(MakerKey.UP)
        val variants=mutableSetOf<String>()
        repeat(128) {
            assertEquals(MakerAction.SHUFFLE,m.press(MakerKey.OK))
            val code=m.encode()
            assertTrue(model().restore(code))
            variants+=code
        }
        assertTrue(variants.size>120)
        val stable=m.encode()
        m.press(MakerKey.RIGHT)
        assertEquals(MakerAction.DANCE,m.press(MakerKey.OK))
        m.press(MakerKey.RIGHT)
        assertEquals(MakerAction.SOUND,m.press(MakerKey.OK))
        assertEquals(stable,m.encode())
    }
    @Test fun restoredFocusHasAnExitAndNeverTargetsAMissingPalette() {
        for(c in 0..7) for(a in MakerArea.entries) {
            val m=model()
            m.restoreFocus(c,a.name)
            if(m.area==MakerArea.ITEM) assertTrue(m.hasItems)
            if(m.area==MakerArea.COLOR) assertTrue(m.hasColors)
            assertNotEquals(MakerArea.PHOTO,m.area)
            if(m.area!=MakerArea.CATEGORY) m.press(MakerKey.BACK)
            assertEquals(MakerAction.EXIT,m.press(MakerKey.BACK))
        }
    }
}
