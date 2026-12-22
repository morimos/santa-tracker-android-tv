// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import java.util.concurrent.Executor

internal const val PREVIEW_SCALE = .334f

/** Bundled fronts are 1200 px wide. Keep at least one source pixel per displayed pixel. */
internal fun postcardPreviewSample(screenWidth: Int): Int {
    val width = screenWidth * (852f * PREVIEW_SCALE / 1600f)
    return when {
        screenWidth <= 0 -> 1
        width <= 300f -> 4
        width <= 600f -> 2
        else -> 1
    }
}

/** Cache by city. A small preview remains drawable until the full front is ready. */
internal class PostcardCache<T : Any>(
    private val worker: Executor, private val decode: (String, Int) -> T
) {
    private class Front<T>(val image: T, val sample: Int)
    private val fronts = LinkedHashMap<String, Front<T>>(4, .75f, true)
    private var wanted: String? = null
    private var sample = 1
    private var pending = false
    private var closed = false

    @Synchronized fun get(key: String) = fronts[key]?.image

    @Synchronized fun request(key: String?, sample: Int) {
        if (closed || (wanted == key && this.sample == sample)) return
        wanted = key
        this.sample = sample
        schedule()
    }

    private fun schedule() {
        val key = wanted ?: return
        if (pending || (fronts[key]?.sample ?: Int.MAX_VALUE) <= sample) return
        pending = true
        worker.execute {
            val city: String
            val size: Int
            synchronized(this) {
                val latest = wanted
                if (latest == null || (fronts[latest]?.sample ?: Int.MAX_VALUE) <= sample) {
                    pending = false
                    return@execute
                }
                city = latest
                size = sample
            }
            val image = decode(city, size)
            synchronized(this) {
                if (wanted == city) {
                    fronts[city] = Front(image, size)
                    if (fronts.size > 3) fronts.remove(fronts.keys.first())
                }
                pending = false
                // The user may have opened a preview or selected another city during decoding.
                schedule()
            }
        }
    }

    @Synchronized fun clear() {
        wanted = null
        fronts.clear()
    }

    @Synchronized fun close() {
        closed = true
        clear()
    }
}
