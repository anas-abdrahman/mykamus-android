package com.mynasmah.mykamus.ui

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.graphics.createBitmap

/**
 * Changing the theme recreates the screen, which would flash. The screen that changes it takes a picture of itself first
 * ([capture]); the new screen lays that picture over itself and fades it away ([play]): a crossfade from the old theme to the
 * new one. The picture is held only between the two calls and dropped at once. It is taken at half size: it is on screen for
 * a fraction of a second while it fades, and a quarter of the memory keeps the switch light on a small device.
 */
object ThemeCrossfade {

    private const val SCALE_DOWN = 2

    private var snapshot: Bitmap? = null

    /** Call just before the theme is applied. */
    fun capture(activity: Activity) {

        if (!Motion.enabled(activity)) return

        val decor = activity.window.decorView

        if (decor.width <= 0 || decor.height <= 0) return

        snapshot = try {
            createBitmap(decor.width / SCALE_DOWN, decor.height / SCALE_DOWN, Bitmap.Config.ARGB_8888).also {
                val canvas = Canvas(it)
                canvas.scale(1f / SCALE_DOWN, 1f / SCALE_DOWN)
                decor.draw(canvas)
            }
        } catch (e: OutOfMemoryError) {
            null
        }
    }

    /** Call in the new screen once its content is set: fades the old picture out over [Motion.MEDIUM] ms. */
    fun play(activity: Activity) {

        val picture = snapshot ?: return
        snapshot = null

        val decor = activity.window.decorView as? ViewGroup ?: return

        val overlay = ImageView(activity).apply {
            setImageBitmap(picture)
            scaleType = ImageView.ScaleType.FIT_XY
            // Never in the way: touches go to the screen underneath at once.
            isClickable = false
            isFocusable = false
        }

        decor.addView(overlay, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        overlay.animate()
                .alpha(0f)
                .setDuration(Motion.MEDIUM)
                .withEndAction {
                    (overlay.parent as? ViewGroup)?.removeView(overlay)
                    overlay.setImageDrawable(null)
                    picture.recycle()
                }
                .start()
    }
}
