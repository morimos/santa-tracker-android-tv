/*
 * Copyright 2019. Google LLC
 * Copyright 2026 Christmas Village TV contributors
 * Licensed under the Apache License, Version 2.0. See LICENSE.
 * Adapted from Google Santa Tracker Android's tracker/ui/TrackerActivity.kt.
 */
package com.google.android.apps.santatracker.village

import android.view.Window
import android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON

/** Grant five minutes of screen time on entry and after input, independent of the route clock. */
internal class JourneyScreenTimer(
    private val keepScreenOn: (Boolean) -> Unit,
    private val post: (Runnable, Long) -> Unit,
    private val remove: (Runnable) -> Unit
) : AutoCloseable {
    constructor(window: Window) : this(
        { keep -> window.setFlags(if (keep) FLAG_KEEP_SCREEN_ON else 0, FLAG_KEEP_SCREEN_ON) },
        { task, delay -> window.decorView.postDelayed(task, delay) },
        { task -> window.decorView.removeCallbacks(task) }
    )

    private var active = false
    private var closed = false
    private var expiry: Runnable? = null

    /** A frame refresh must never extend the deadline or restart an expired timer. */
    fun visible(active: Boolean) {
        if (closed || this.active == active) return
        this.active = active
        if (active) {
            interact()
        } else {
            expiry?.let {
                remove(it)
                expiry = null
                keepScreenOn(false)
            }
        }
    }

    fun interact() {
        if (!active) return
        val previous = expiry
        if (previous == null) keepScreenOn(true) else remove(previous)
        val next = object : Runnable {
            override fun run() {
                if (expiry !== this) return
                expiry = null
                keepScreenOn(false)
            }
        }
        expiry = next
        post(next, 5 * 60_000L)
    }

    override fun close() {
        visible(false)
        closed = true
    }
}
