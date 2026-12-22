/* Licensed under Apache-2.0.
 * Native TV adaptation of Google Santa Tracker Web, Copyright 2020 Google LLC.
 * Original sources, modifications and credits are listed in assets/legal. */
package com.google.android.apps.santatracker.village

import android.content.Intent

internal fun VillageScreen.showTechnicalTools(closeMenu: () -> Unit, enterLab: () -> Unit) {
    val tools = listOf(ui["greenhouse_name"], ui["graphics"], ui["journey_simulate"])
    menuChoices(ui["technical"], tools) {
        when (it) {
            0 -> { closeMenu(); enterLab() }
            1 -> startActivity(Intent(this, GraphicsActivity::class.java))
            2 -> { closeMenu(); JourneyTime.configure(this) }
        }
    }
}
