// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

/** Some TV remotes have no Menu key and never send a repeated OK. */
internal class VillageMapPress {
    private var code = -1
    private var device = -1
    private var deadline = 0L

    fun begin(code: Int, device: Int, time: Long) {
        this.code = code
        this.device = device
        deadline = time + HOLD_MS
    }

    fun matches(code: Int, device: Int) = this.code == code && this.device == device && code >= 0

    fun cancel() { code = -1 }

    fun hold(): Boolean {
        if (code < 0) return false
        cancel()
        return true
    }

    /** A key-up can arrive before the scheduled callback on a busy frame. */
    fun release(time: Long): Boolean {
        val held = code >= 0 && time >= deadline
        cancel()
        return held
    }

    companion object { const val HOLD_MS = 480L }
}
