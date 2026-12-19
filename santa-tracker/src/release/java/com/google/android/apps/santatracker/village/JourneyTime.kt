// SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import java.time.Instant

/** Production builds always follow the TV's wall clock. */
internal object JourneyTime {
    val hasControls = false
    val session = 0L
    val preview = false
    val rate = 1
    fun now(): Instant = Instant.now()
    fun configure(@Suppress("UNUSED_PARAMETER") activity: VillageScreen) = Unit
}
