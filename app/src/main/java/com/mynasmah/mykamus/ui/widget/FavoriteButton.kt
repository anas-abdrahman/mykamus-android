package com.mynasmah.mykamus.ui.widget

import android.content.Context
import android.util.AttributeSet
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Checkable
import androidx.appcompat.widget.AppCompatImageView
import androidx.core.content.ContextCompat
import androidx.core.content.res.use
import androidx.core.widget.ImageViewCompat
import android.content.res.ColorStateList
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.ui.Motion

/**
 * The favorite heart: an outline when the word is not a favorite, a filled heart when it is. A tap flips it BEFORE the
 * click listener runs (as the star it replaces did), and the heart scales up and settles back (about 250 ms). Setting
 * [isChecked] from code (a row being drawn) changes the heart without the animation.
 */
class FavoriteButton @JvmOverloads constructor(
        context: Context,
        attrs: AttributeSet? = null,
        defStyleAttr: Int = 0
) : AppCompatImageView(context, attrs, defStyleAttr), Checkable {

    private var checked = false

    init {
        isClickable = true
        isFocusable = true
        scaleType = ScaleType.CENTER_INSIDE

        val padding = resources.getDimensionPixelSize(R.dimen.space_12)
        setPadding(padding, padding, padding, padding)

        context.obtainStyledAttributes(intArrayOf(android.R.attr.selectableItemBackgroundBorderless)).use { a ->
            background = a.getDrawable(0)
        }

        render()
    }

    override fun isChecked(): Boolean = checked

    override fun setChecked(checked: Boolean) = setChecked(checked, animate = false)

    fun setChecked(checked: Boolean, animate: Boolean) {

        if (this.checked == checked) return

        this.checked = checked
        render()

        if (animate) pop()
    }

    override fun toggle() = setChecked(!checked, animate = true)

    override fun performClick(): Boolean {
        toggle()
        return super.performClick()
    }

    private fun render() {
        setImageResource(if (checked) R.drawable.ic_ui_favorite_filled else R.drawable.ic_ui_favorite)
        ImageViewCompat.setImageTintList(this, ColorStateList.valueOf(ContextCompat.getColor(context, if (checked) R.color.favorite_on else R.color.icon_default)))
    }

    /** 1 to 1.25 to 1, 250 ms in all. Cancelled with the view. */
    private fun pop() {

        animate().cancel()

        if (!Motion.enabled(context)) {
            scaleX = 1f
            scaleY = 1f
            return
        }

        animate().scaleX(1.25f).scaleY(1.25f).setDuration(110).withEndAction {
            animate().scaleX(1f).scaleY(1f).setDuration(140).start()
        }.start()
    }

    override fun onDetachedFromWindow() {
        animate().cancel()
        scaleX = 1f
        scaleY = 1f
        super.onDetachedFromWindow()
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = android.widget.CompoundButton::class.java.name
        info.isCheckable = true
        info.isChecked = checked
    }
}
