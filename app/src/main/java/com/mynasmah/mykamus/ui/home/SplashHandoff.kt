package com.mynasmah.mykamus.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect

/**
 * The hand-over between the branded intro (a View overlay) and the home top bar (Compose): the top bar reports where its small logo
 * is, so the big intro logo can fly exactly there; the small logo stays hidden while it is in flight and pops when the big one lands.
 */
object SplashHandoff {

    /** The small logo of the home top bar, in window coordinates (null until the home screen has been laid out). */
    var logoBounds: Rect? = null

    /** True while the intro logo is on its way: the real logo waits invisible so there are never two. */
    var hideLogo by mutableStateOf(false)

    /** Counts the landings; the top bar plays its pop whenever this changes. */
    var landings by mutableIntStateOf(0)
}
