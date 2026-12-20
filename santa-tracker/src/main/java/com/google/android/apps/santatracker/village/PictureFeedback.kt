// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.content.Intent
import android.widget.Toast
import androidx.lifecycle.Lifecycle

internal val PictureResult.stored: Boolean
    get() = this == PictureResult.SAVED || this == PictureResult.WARNING

internal fun VillageScreen.openPictureGallery() {
    startActivity(Intent(this, PictureGalleryActivity::class.java))
}

/** Keep the editor on the back stack, including its unsaved draft when a limit blocked the export. */
internal fun VillageScreen.pictureFeedback(result: PictureResult, savedKey: String = "saved") {
    if (isFinishing || isDestroyed) return
    val message = when (result) {
        PictureResult.SAVED -> ui[savedKey]
        PictureResult.WARNING -> ui[savedKey] + "\n" + ui["gallery_warning"]
        PictureResult.DUPLICATE -> ui["gallery_duplicate"]
        PictureResult.LIMIT -> ui["gallery_full"]
        PictureResult.LOW_SPACE -> ui["gallery_space"]
        PictureResult.UNAVAILABLE -> ui["gallery_title"] + "\n" + ui["gallery_unavailable"]
        PictureResult.ERROR -> ui["save_error"]
    }
    val offerGallery = result == PictureResult.WARNING || result == PictureResult.LIMIT ||
        result == PictureResult.LOW_SPACE || result == PictureResult.UNAVAILABLE
    if (offerGallery && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
        menuChoices(message, listOf(ui["back"], ui["gallery_manage"])) {
            if (it == 1) openPictureGallery()
        }
    } else {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}
