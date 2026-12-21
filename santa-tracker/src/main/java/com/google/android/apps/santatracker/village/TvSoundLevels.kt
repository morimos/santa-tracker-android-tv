// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

/** Linear playback gains for the louder bundled clips. Leave the TV volume and mute controls alone. */
internal object TvSoundLevels {
    // The same gum_level recording plays in several games.
    const val LEVEL = .30f

    // The dance masters are 8–11 dB louder than the corresponding editing loops.
    fun boogieMusic(performing: Boolean) = if (performing) .22f else .55f

    fun boogieCue(cue: BoogieCue) = when (cue) {
        BoogieCue.WIN -> .32f
        BoogieCue.COUNT, BoogieCue.WRONG, BoogieCue.FAIL -> .50f
        BoogieCue.RIGHT -> .45f
        else -> .85f // Quiet block editing sounds
    }

    // Preserve the rhythm game's three-layer mix and envelope timing.
    const val BATTLE_MAIN = .23f
    const val BATTLE_LAYER = .18f
    const val BATTLE_FADE_STEP = BATTLE_LAYER / 12f

    fun battleCue(cue: BattleCue) = when (cue) {
        BattleCue.MEGA_IN, BattleCue.MEGA_OUT -> .16f
        BattleCue.HIT -> .21f
        else -> .38f
    }
}
