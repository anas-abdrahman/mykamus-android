package com.mynasmah.mykamus.utils

import android.graphics.Color
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * Apps targeting Android 15+ are drawn edge-to-edge: content runs behind the status and
 * navigation bars. Call before setContentView().
 *
 * Most screens have a dark blue header, so by default the status bar gets light icons.
 * Pass [darkHeader] = false for a screen whose top is light. The bottom of every screen is
 * light, so the navigation bar always gets dark icons.
 */
fun ComponentActivity.setupEdgeToEdge(darkHeader: Boolean = true) {
    enableEdgeToEdge(
        statusBarStyle = if (darkHeader) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        },
        navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
    )
}

/**
 * Adds the system bar (and display cutout) insets to this view's own padding, so its
 * background keeps drawing behind the bar while the content stays clear of it.
 * Insets are not consumed, so several sibling views can each use this.
 */
fun View.addSystemBarPadding(top: Boolean = false, bottom: Boolean = false) {
    val left = paddingLeft
    val topPad = paddingTop
    val right = paddingRight
    val bottomPad = paddingBottom

    ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
        val bars = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        )
        view.setPadding(
            left + bars.left,
            topPad + if (top) bars.top else 0,
            right + bars.right,
            bottomPad + if (bottom) bars.bottom else 0
        )
        insets
    }
    ViewCompat.requestApplyInsets(this)
}
