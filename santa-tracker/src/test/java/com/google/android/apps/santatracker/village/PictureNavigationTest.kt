// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import org.junit.Assert.*
import org.junit.Test

class PictureNavigationTest {
    private val newestFirst = (10L downTo 1L).toList()
    private val nav = PictureNavigation().apply { replace(newestFirst) }

    @Test fun emptyGalleryCannotOpenOrSelectAnItem() {
        nav.replace(emptyList())
        nav.actions()
        Way.values().forEach(nav::move)
        assertTrue(nav.activate().isEmpty())
        assertNull(nav.focus)
        assertTrue(nav.visible.isEmpty())
        assertFalse(nav.fullscreen)
        assertFalse(nav.back())
    }

    @Test fun shortLastRowKeepsColumnAndViewportBounded() {
        repeat(5) { nav.move(Way.RIGHT) }
        assertEquals(3, nav.index)
        nav.move(Way.DOWN)
        assertEquals(7, nav.index)
        assertEquals(0..7, nav.visible)
        repeat(5) { nav.move(Way.DOWN) }
        assertEquals(9, nav.index)
        assertEquals(4..9, nav.visible)
        nav.move(Way.UP)
        assertEquals(7, nav.index)
        nav.move(Way.UP)
        assertEquals(0..7, nav.visible)
        assertEquals(3, nav.index)
    }

    @Test fun fullscreenCrossesRowsWithoutWrappingAndBackRestoresCurrentPicture() {
        nav.activate()
        assertTrue(nav.fullscreen)
        nav.move(Way.LEFT)
        assertEquals(10L, nav.focus)
        repeat(12) { nav.move(Way.RIGHT) }
        assertEquals(1L, nav.focus)
        assertTrue(nav.back())
        assertFalse(nav.fullscreen)
        assertTrue(nav.index in nav.visible)
        assertEquals(1L, nav.focus)
        assertFalse(nav.back())
    }

    @Test fun selectionRequestsOnlyMarkedRecordsAndCanBeCancelled() {
        nav.move(Way.UP)
        assertTrue(nav.header)
        assertTrue(nav.activate().isEmpty())
        assertTrue(nav.selecting)
        nav.activate()
        nav.move(Way.RIGHT)
        nav.activate()
        nav.activate()
        nav.move(Way.DOWN)
        nav.activate()
        nav.actions()
        val request = nav.activate()
        assertEquals(setOf(10L, 5L), request)
        assertEquals(request, nav.selected)
        nav.move(Way.DOWN)
        assertFalse(nav.header)
        assertTrue(nav.back())
        assertEquals(5L, nav.focus)
        assertTrue(nav.selected.isEmpty())
        assertEquals(setOf(10L, 5L), request)
        assertFalse(nav.selecting)
    }

    @Test fun resumeKeepsOnlySurvivingIdsWhenNewPicturesArriveOrDeletionPartiallySucceeds() {
        val restored = PictureNavigation(8L, listOf(9L, 8L), selecting = true, header = true)
        restored.replace(listOf(12L, 11L, 10L, 8L))
        assertEquals(3, restored.index)
        assertEquals(setOf(8L), restored.activate())
        restored.replace(listOf(12L, 11L))
        assertEquals(11L, restored.focus)
        assertTrue(restored.selected.isEmpty())
        assertTrue(restored.activate().isEmpty())
        assertFalse(restored.selecting)
    }

    @Test fun losingCurrentImageClosesViewerAndFocusesClosestRemainingCard() {
        nav.activate()
        repeat(9) { nav.move(Way.RIGHT) }
        nav.replace(newestFirst.take(8))
        assertFalse(nav.fullscreen)
        assertEquals(7, nav.index)
        assertEquals(0..7, nav.visible)
        assertEquals(3L, nav.focus)
    }
}
