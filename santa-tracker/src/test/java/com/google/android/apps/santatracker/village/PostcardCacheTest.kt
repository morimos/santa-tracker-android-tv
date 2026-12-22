// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import java.util.concurrent.Executor
import org.junit.Assert.*
import org.junit.Test

class PostcardCacheTest {
    private val queue = ArrayDeque<Runnable>()
    private val worker = Executor { queue.addLast(it) }
    private val cache = PostcardCache(worker) { key, sample -> "$key-$sample" }

    @Test fun samplingPreservesDisplayedResolution() {
        assertEquals(4, postcardPreviewSample(1280))
        assertEquals(2, postcardPreviewSample(1920))
        assertEquals(1, postcardPreviewSample(3840))
        assertEquals(1, postcardPreviewSample(0))
    }

    @Test fun openingKeepsPreviewVisibleUntilFullFrontIsReady() {
        cache.request("hilo", 4)
        queue.removeFirst().run()
        cache.request("hilo", 1)
        assertEquals("hilo-4", cache.get("hilo"))
        queue.removeFirst().run()
        assertEquals("hilo-1", cache.get("hilo"))
        cache.request("hilo", 2)
        assertTrue(queue.isEmpty())
        assertEquals("hilo-1", cache.get("hilo"))
    }

    @Test fun rapidSteppingDecodesOnlyLatestAndEvictsLeastRecentlyViewed() {
        for (key in listOf("a", "b", "c")) {
            cache.request(key, 1)
            queue.removeFirst().run()
        }
        cache.get("a")
        for (key in listOf("d", "e", "f")) cache.request(key, 1)
        assertEquals(1, queue.size)
        queue.removeFirst().run()
        assertTrue(queue.isEmpty())
        assertNull(cache.get("b"))
        assertNull(cache.get("d"))
        assertNull(cache.get("e"))
        assertEquals("f-1", cache.get("f"))
        assertEquals("a-1", cache.get("a"))
        cache.clear()
        assertNull(cache.get("f"))
    }

    @Test fun promotionDuringDecodeRetainsPreviewAndCloseDiscardsLateResult() {
        lateinit var images: PostcardCache<Int>
        images = PostcardCache(worker) { city, sample ->
            if (sample == 2) images.request(city, 1) else images.close()
            sample
        }
        images.request("tokyo", 2)
        queue.removeFirst().run()
        assertEquals(2, images.get("tokyo"))
        queue.removeFirst().run()
        assertNull(images.get("tokyo"))
        images.request("new", 1)
        assertTrue(queue.isEmpty())
    }

    @Test fun supersededDecodeCannotReplaceNewDestination() {
        lateinit var images: PostcardCache<String>
        images = PostcardCache(worker) { city, _ ->
            if (city == "old") images.request("latest", 1)
            city
        }
        images.request("old", 1)
        queue.removeFirst().run()
        assertNull(images.get("old"))
        queue.removeFirst().run()
        assertEquals("latest", images.get("latest"))
    }
}
