package com.mynasmah.mykamus.utils

import android.app.Activity
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import com.mynasmah.mykamus.R

/**
 * On tablets, foldables and desktop windows (Android 16 ignores the portrait lock there) a phone
 * layout stretched across the whole width is hard to read. Call right after setContentView() to
 * keep the content in a centred column; the window background shows on both sides.
 *
 * The limit comes from R.dimen.content_max_width: 0 (no limit) on phones, 640dp once the window
 * is at least that wide, so it follows rotation and window resizing.
 */
fun Activity.limitContentWidth() {

    val maxWidth = resources.getDimensionPixelSize(R.dimen.content_max_width)
    if (maxWidth <= 0) return

    val content = findViewById<ViewGroup>(android.R.id.content)
    val child = content.getChildAt(0) ?: return

    child.layoutParams = FrameLayout.LayoutParams(
            maxWidth,
            ViewGroup.LayoutParams.MATCH_PARENT,
            Gravity.CENTER_HORIZONTAL
    )
}
