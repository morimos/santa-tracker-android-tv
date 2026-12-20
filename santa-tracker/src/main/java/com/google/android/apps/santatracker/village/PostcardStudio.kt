/* SPDX-License-Identifier: Apache-2.0
 * Google Santa Tracker Web, Copyright 2015 Google Inc. All rights reserved.
 * TV adaptation of postcard/js/{controls,picker,slider}.js with a local preview. */
package com.google.android.apps.santatracker.village

internal enum class StudioKey(val dx: Int = 0, val dy: Int = 0) {
    LEFT(-1), RIGHT(1), UP(dy = -1), DOWN(dy = 1), OK, BACK, MENU
}

internal enum class StudioMode { COMPOSE, PREVIEW_SOUND, PREVIEW_EDIT, PREVIEW_SAVE, SAVING }
internal enum class StudioAction { NONE, UPDATE, MOVE, AUDIO, SAVE, EXIT }

/** The two Web selectors are independent. The journey and its mailbox do not participate. */
internal class PostcardStudio(
    muted: Boolean,
    background: Int = 0,
    character: Int = 0,
    preview: Boolean = false
) {
    companion object {
        const val COUNT = 8
        const val SLIDE_MS = 500L
    }

    var background = background.takeIf { it in 0 until COUNT } ?: 0
        private set
    var character = character.takeIf { it in 0 until COUNT } ?: 0
        private set
    var muted = muted
        private set
    // Never arm the save action on opening or restoring a preview.
    var mode = if (preview) StudioMode.PREVIEW_EDIT else StudioMode.COMPOSE
        private set
    val preview get() = mode != StudioMode.COMPOSE
    private var nextRepeat = 0L

    fun press(key: StudioKey, time: Long, repeated: Boolean = false): StudioAction {
        if (mode == StudioMode.SAVING) return StudioAction.NONE
        val arrow = key.dx != 0 || key.dy != 0
        if (repeated && (preview || !arrow || time < nextRepeat)) return StudioAction.NONE
        if (key == StudioKey.MENU || (mode == StudioMode.PREVIEW_SOUND && key == StudioKey.OK)) {
            muted = !muted
            return StudioAction.AUDIO
        }
        if (!preview) {
            if (key == StudioKey.BACK) return StudioAction.EXIT
            if (arrow) {
                background = (background + COUNT + key.dx) % COUNT
                character = (character + COUNT + key.dy) % COUNT
                nextRepeat = time + SLIDE_MS
                return StudioAction.MOVE
            }
            mode = StudioMode.PREVIEW_EDIT
            return StudioAction.UPDATE
        }
        when (key) {
            StudioKey.BACK -> mode = StudioMode.COMPOSE
            StudioKey.LEFT -> mode = if (mode == StudioMode.PREVIEW_SAVE) StudioMode.PREVIEW_EDIT else StudioMode.PREVIEW_SOUND
            StudioKey.RIGHT -> mode = if (mode == StudioMode.PREVIEW_SOUND) StudioMode.PREVIEW_EDIT else StudioMode.PREVIEW_SAVE
            StudioKey.OK -> {
                if (mode == StudioMode.PREVIEW_SAVE) {
                    mode = StudioMode.SAVING
                    return StudioAction.SAVE
                }
                mode = StudioMode.COMPOSE
            }
            else -> return StudioAction.NONE
        }
        return StudioAction.UPDATE
    }

    fun saved(success: Boolean) {
        if (mode == StudioMode.SAVING) {
            mode = if (success) StudioMode.COMPOSE else StudioMode.PREVIEW_SAVE
        }
    }
}
