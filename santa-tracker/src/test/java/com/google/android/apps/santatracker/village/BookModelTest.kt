package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.village.BookKey.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class BookModelTest {
    @Test fun helpPreservesTheCurrentPageAndTheNextTapAction() {
        for (page in 1..BookModel.COUNT) {
            val book = BookModel(page)
            assertEquals(BookEvent.HELP, book.press(MENU))
            assertEquals(page, book.page)
            assertEquals(BookMode.READ, book.mode)
            book.press(OK)
            if (BookModel.underwater(page)) {
                assertEquals(BookMode.WATER, book.mode)
                assertEquals(page, book.page)
            } else assertEquals(page + 1, book.page)
        }
    }

    @Test fun rightAndLeftReachEveryPageAndRestartAtEnd() {
        val book=BookModel()
        assertEquals(BookEvent.STAY,book.press(LEFT))
        for(i in 2..22) {
            assertEquals(BookEvent.TURN,book.press(RIGHT))
            assertEquals(i,book.page)
        }
        for(i in 21 downTo 1) {
            assertEquals(BookEvent.TURN,book.press(LEFT))
            assertEquals(i,book.selection)
        }
        val end=BookModel(22)
        end.press(RIGHT)
        assertEquals(1,end.page)
        assertEquals(BookEvent.EXIT,end.press(BACK))
    }
    @Test fun seekDoesNotTurnOrChangeMusicUntilConfirmed() {
        val book=BookModel(14)
        book.press(DOWN)
        repeat(30) { book.press(RIGHT) }
        assertEquals(22,book.selection)
        assertEquals(14,book.page)
        assertFalse(book.lullaby)
        book.press(BACK)
        assertEquals(14,book.selection)
        assertEquals(BookMode.READ,book.mode)
        for(page in 1..22) {
            book.press(DOWN)
            repeat(25) {book.press(LEFT)}
            repeat(page-1) {book.press(RIGHT)}
            book.press(OK)
            assertEquals(page,book.page)
            assertEquals(BookMode.READ,book.mode)
        }
    }
    @Test fun waterIsAvailableOnlyOnOriginalWebGLPages() {
        for(i in 1..22) {
            val b=BookModel(i)
            val water=i==1 || i in 7..19 || i==22
            assertEquals(water,BookModel.underwater(i))
            b.press(OK)
            if(!water) {
                assertEquals(i+1,b.page)
                continue
            }
            assertEquals(BookMode.WATER,b.mode)
            repeat(120) { b.press(UP);b.press(LEFT) }
            assertEquals(i,b.page)
            assertTrue(b.x>0 && b.y>0)
            b.drift(9f,9f)
            assertTrue(b.x<1 && b.y<1)
            assertTrue(b.muted)
            b.press(OK)
            assertEquals(BookMode.READ,b.mode)
            b.press(OK); b.press(BACK)
            assertEquals(BookMode.READ,b.mode)
        }
    }
    @Test fun directionAndJumpUseTheSameLullabyBoundary() {
        val book=BookModel(18)
        book.press(RIGHT)
        assertFalse(book.lullaby)
        book.press(RIGHT)
        assertTrue(book.lullaby)
        book.press(LEFT)
        assertTrue(book.lullaby)
        assertTrue(BookModel(book.page,false,book.lullaby).lullaby)
        book.press(LEFT)
        assertFalse(book.lullaby)
        book.press(DOWN);book.press(RIGHT);book.press(RIGHT);book.press(OK)
        assertTrue(book.lullaby)
        book.press(RIGHT);book.press(RIGHT);book.press(RIGHT)
        assertFalse(book.lullaby)
    }
    @Test fun muteIsSessionLocalAndBackOnlyExitsFromReading() {
        val book=BookModel(1,true)
        assertEquals(BookEvent.SOUND,book.press(UP))
        assertFalse(book.muted)
        book.press(DOWN);book.press(RIGHT)
        assertEquals(BookEvent.STAY,book.press(BACK))
        assertEquals(1,book.page)
        assertEquals(BookEvent.HELP,book.press(MENU))
        assertEquals(BookEvent.EXIT,book.press(BACK))
        assertTrue(BookModel().muted)
    }
    @Test fun rippleMovesTheMeshAndSettlesWithoutMovingTheEdges() {
        val water=BookWater()
        water.buildMesh()
        val flat=water.mesh.copyOf()
        water.touch(.5f,.5f)
        assertFalse(water.moving)
        water.touch(.54f,.5f)
        water.advance(160)
        water.buildMesh()
        assertFalse(flat.contentEquals(water.mesh))
        for(j in 0..64) for(i in 0..64) if(i==0 || i==64 || j==0 || j==64) {
            val a=2*(65*j+i)
            assertEquals(flat[a],water.mesh[a],0f)
            assertEquals(flat[a+1],water.mesh[a+1],0f)
        }
        repeat(80) {water.advance(16)}
        assertFalse(water.moving)
        water.buildMesh()
        assertArrayEquals(flat,water.mesh,0f)
    }
    @Test fun selectedCropLeavesNoPaddingAndAssetsCoverAllPages() {
        val assets=File("src/main/assets/storybook")
        val pages=File(assets,"de.txt").readText().trimEnd().split("\n\n")
        assertEquals(22,pages.size)
        assertEquals(32,pages.sumOf { it.lines().size })
        assertEquals("Ollie im Meer",pages.first())
        assertEquals("Ende",pages.last())
        for(page in 1..22) {
            assertTrue(File(assets,"chapter-$page.jpg").length()>1000)
            assertEquals(if(page==1 || page==19) 296 else 448,BookModel.cropTop(page))
            assertTrue(BookModel.cropTop(page)+1152<=1752)
        }
    }
}
