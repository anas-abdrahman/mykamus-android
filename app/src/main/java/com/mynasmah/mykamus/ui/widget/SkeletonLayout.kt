package com.mynasmah.mykamus.ui.widget

import android.animation.ObjectAnimator
import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.LinearLayout
import com.mynasmah.mykamus.ui.Motion

/**
 * The placeholder of a list that is genuinely being waited for: grey bars in the shape of the rows, breathing between 55% and
 * 100% opacity. It pulses only while it is on screen, and stops (and releases its animator) when it is hidden or removed.
 * With animations switched off in the system it is shown still.
 *
 * Show it only when a wait is real (a search that takes longer than a moment): data that is already at hand is never
 * dressed up as loading.
 */
class SkeletonLayout @JvmOverloads constructor(
        context: Context,
        attrs: AttributeSet? = null,
        defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private var pulse: ObjectAnimator? = null

    init {
        orientation = VERTICAL
        // Decorative: a screen reader is told about the search by the screen, not by every bar.
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updatePulse()
    }

    override fun onDetachedFromWindow() {
        stopPulse()
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        updatePulse()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        updatePulse()
    }

    private fun updatePulse() {
        if (isAttachedToWindow && isShown && windowVisibility == View.VISIBLE) startPulse() else stopPulse()
    }

    private fun startPulse() {

        if (pulse != null || !Motion.enabled(context)) return

        pulse = ObjectAnimator.ofFloat(this, View.ALPHA, 1f, 0.55f).apply {
            duration = 800
            repeatMode = ObjectAnimator.REVERSE
            repeatCount = ObjectAnimator.INFINITE
            start()
        }
    }

    private fun stopPulse() {
        pulse?.cancel()
        pulse = null
        alpha = 1f
    }
}
