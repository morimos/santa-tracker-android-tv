// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

// The end coordinate includes the divider. Audio crossfades follow the whole section,
// but a divider alone must never trigger the preceding room's animation buffers.
internal fun villageRoomVisible(camera: Float, start: Int, end: Int) =
    camera + VH > start && camera < end - DIVIDER_HEIGHT

internal fun villageDividerVisible(camera: Float, end: Int) =
    camera + VH > end - DIVIDER_HEIGHT && camera < end
