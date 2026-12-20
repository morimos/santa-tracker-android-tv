// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.tracker.JourneyMailbox

/** Capture the picture under the hint, even if it flies away before the long press completes. */
internal class PostcardPress {
    enum class Action { NONE, MENU, OPENED }

    private data class Press(val code: Int, val device: Int, val deadline: Long, val stop: Int)
    private var pending: Press? = null

    fun begin(code: Int, device: Int, downTime: Long, stop: Int) {
        pending = Press(code, device, downTime + 480L, stop)
    }

    fun matches(code: Int, device: Int) = pending?.let { it.code == code && it.device == device } == true

    fun cancel() { pending = null }

    /** A remote that never repeats OK can still open the picture before the key comes up. */
    fun tick(now: Long, mail: JourneyMailbox): Boolean {
        val press = pending ?: return false
        return now >= press.deadline && finish(now, mail) == Action.OPENED
    }

    /** A release between frames and Android's explicit long-press event also settle the gesture. */
    fun finish(now: Long, mail: JourneyMailbox, systemHold: Boolean = false): Action {
        val press = pending ?: return Action.NONE
        cancel()
        if (mail.open) return Action.NONE
        if (!systemHold && now < press.deadline) return Action.MENU
        if (mail.picture(press.stop) == null || !mail.showDelivered(press.stop)) return Action.NONE
        return Action.OPENED
    }
}
