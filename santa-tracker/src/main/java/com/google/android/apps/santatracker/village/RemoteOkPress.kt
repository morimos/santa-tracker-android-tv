// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.os.SystemClock
import android.view.KeyEvent
import android.view.View

/** Match the village map's timing, including remotes that never send key repeats. */
internal class RemoteOkPress(
    private val view: View,
    private val active: () -> Boolean,
    private val tap: () -> Unit,
    private val hold: () -> Unit
) {
    private val press = VillageMapPress()
    private val timer = Runnable {
        if (press.hold() && view.hasWindowFocus() && active()) hold()
    }

    fun cancel() {
        view.removeCallbacks(timer)
        press.cancel()
    }

    fun begin(event: KeyEvent) {
        cancel()
        if (event.isCanceled || !view.hasWindowFocus() || !active()) return
        press.begin(event.keyCode, event.deviceId, event.downTime)
        val remaining = event.downTime + VillageMapPress.HOLD_MS - SystemClock.uptimeMillis()
        view.postDelayed(timer, remaining.coerceAtLeast(0L))
    }

    fun repeat(event: KeyEvent): Boolean {
        if (event.repeatCount == 0 || !press.matches(event.keyCode, event.deviceId)) return false
        if (event.isCanceled) cancel()
        else if (event.isLongPress) {
            view.removeCallbacks(timer)
            timer.run()
        }
        return true
    }

    fun release(event: KeyEvent): Boolean {
        if (!press.matches(event.keyCode, event.deviceId)) return false
        view.removeCallbacks(timer)
        val held = press.release(event.eventTime)
        if (!event.isCanceled && view.hasWindowFocus() && active()) {
            if (held) hold() else tap()
        }
        return true
    }
}
