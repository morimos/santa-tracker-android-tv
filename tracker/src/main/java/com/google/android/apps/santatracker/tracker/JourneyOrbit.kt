/*
 * Copyright 2019. Google LLC
 * Copyright 2026 Christmas Village TV contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * TV adaptation of TrackerMapFragment.whirl. The offline camera controls
 * direction explicitly, so the two half-turns can finish exactly north-up.
 */
package com.google.android.apps.santatracker.tracker

import kotlin.math.PI
import kotlin.math.cos

/** An optional turn on top of the live camera. Uses uptime independently of the route clock. */
class JourneyOrbit {
    private var startMs = 0L
    var active = false
        private set

    fun start(nowMs: Long) {
        startMs = nowMs
        active = true
    }

    fun cancel() { active = false }

    fun bearing(nowMs: Long): Float {
        if (!active) return 0f
        val elapsed = (nowMs - startMs).coerceAtLeast(0L)
        if (elapsed >= 2 * HALF_MS) {
            cancel()
            return 0f
        }
        val progress = (elapsed % HALF_MS).toDouble() / HALF_MS
        val turn = 90.0 * (1.0 - cos(PI * progress))
        return (if (elapsed < HALF_MS) turn else 180.0 + turn).toFloat()
    }

    private companion object {
        const val HALF_MS = 2_000L
    }
}
