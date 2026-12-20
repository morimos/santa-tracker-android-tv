/*
 * Copyright 2020 Google LLC
 * Copyright 2026 Christmas Village TV contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Adapted from Google Santa Tracker Web, modvil/elements/modvil-tracker-stats.js.
 * Use the selected city's scheduled arrival and integer milliseconds on TV.
 */
package com.google.android.apps.santatracker.tracker

object ArrivalEstimate {
    private const val MINUTE = 60_000L
    private const val HOUR = 60 * MINUTE

    /** A null result tells the compact panel to show the distance travelled instead. */
    fun format(remainingMs: Long?, one: String, many: String): String? {
        if (remainingMs == null || remainingMs <= 10 * MINUTE) return null
        if (remainingMs < 90 * MINUTE) return one

        val hours = remainingMs / HOUR
        val remainder = remainingMs % HOUR
        // The Web tracker rounds exact quarter-hour ties down.
        val value = when {
            remainder > 45 * MINUTE -> (hours + 1).toString()
            remainder > 15 * MINUTE -> "${hours}½"
            else -> hours.toString()
        }
        return many.replace("{{hours}}", value)
    }
}
