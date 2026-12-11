package com.mynasmah.mykamus.ui

import android.content.Context
import android.provider.Settings
import android.view.View
import android.view.animation.AnimationUtils
import android.view.animation.DecelerateInterpolator
import androidx.recyclerview.widget.RecyclerView
import com.mynasmah.mykamus.R

/**
 * The motion of the app in one place: how long things take and whether they move at all. Everything is a plain
 * `ViewPropertyAnimator` or `ObjectAnimator`, so nothing runs once a view is gone (callers cancel in `onDestroyView`), and
 * the user's animation settings win: with the system's "Animator duration scale" at 0 (reduced motion) nothing animates.
 */
object Motion {

    /** Most interactions. */
    const val SHORT = 180L

    /** A state change that fades and slides a little. */
    const val MEDIUM = 240L

    /** A larger change (the splash). */
    const val LONG = 320L

    /** False when the user switched animations off (Developer options, or the accessibility "remove animations"). */
    fun enabled(context: Context): Boolean =
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f

    /**
     * Shows [view] with a short fade and a small rise (8 dp). It is the content of a new state (the results after a search,
     * the start page after the results were cleared). Interaction is not held back: the view is touchable from the first frame.
     */
    fun appear(view: View, duration: Long = MEDIUM) {

        view.animate().cancel()

        if (!enabled(view.context)) {
            view.alpha = 1f
            view.translationY = 0f
            return
        }

        view.alpha = 0f
        view.translationY = 8f * view.resources.displayMetrics.density
        view.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(duration)
                .setInterpolator(DecelerateInterpolator())
                .start()
    }

    /** The rows of a freshly set list appear one after the other. Not used for a list that is only redrawn. */
    fun staggerRows(list: RecyclerView) {

        if (!enabled(list.context)) return

        list.layoutAnimation = AnimationUtils.loadLayoutAnimation(list.context, R.anim.layout_result_list)
        list.scheduleLayoutAnimation()
    }
}
