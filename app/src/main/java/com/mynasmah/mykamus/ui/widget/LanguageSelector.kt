package com.mynasmah.mykamus.ui.widget

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.widget.TextViewCompat
import androidx.viewpager2.widget.ViewPager2
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.ui.Motion
import kotlin.math.abs

/**
 * The Arab | Melayu | English selector: a pill with a brand-blue pill under the selected language.
 *
 * The pill and the colours of the labels are driven by the position of the language pages themselves ([ViewPager2]'s scroll),
 * so the indicator slides as the page slides (a tap and a swipe look the same) and the label colours change smoothly with it.
 * Beside the pages it starts no animation of its own: it cannot get in the way of switching language or of a search, and when
 * the system animations are off the pages jump and so does the pill. Without pages ([bind]) it slides the pill itself, briefly. Its labels are 48dp touch targets.
 */
class LanguageSelector @JvmOverloads constructor(
        context: Context,
        attrs: AttributeSet? = null,
        defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val indicator = View(context).apply {
        background = ContextCompat.getDrawable(context, R.drawable.bg_language_indicator)
        // Decorative: the labels carry the meaning.
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    private val rim = (4 * resources.displayMetrics.density).toInt()
    private val touch = (48 * resources.displayMetrics.density).toInt()

    private val row = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        // The cells of the labels are exactly the cells the pill slides over.
        setPaddingRelative(rim, 0, rim, 0)
    }

    private val labels = ArrayList<TextView>()
    private val colors = ArgbEvaluator()

    private val idleColor = ContextCompat.getColor(context, R.color.text_primary)
    private val selectedColor = ContextCompat.getColor(context, R.color.on_hero)

    private var pager: ViewPager2? = null
    private var position = 0f

    private val onPage = object : ViewPager2.OnPageChangeCallback() {

        override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) = show(position + positionOffset)

        override fun onPageSelected(position: Int) = markSelected(position)
    }

    init {
        setBackgroundResource(R.drawable.bg_language_selector)
        // The pill and the ripple stay inside the rounded shape.
        outlineProvider = ViewOutlineProvider.BACKGROUND
        clipToOutline = true

        // The labels fill the whole 48dp height (the touch targets); the pill is the same height less a 4dp rim.
        addView(indicator, LayoutParams(0, LayoutParams.MATCH_PARENT).apply {
            setMargins(rim, rim, rim, rim)
            marginStart = rim
            marginEnd = rim
        })
        addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    /** Shows [texts] as the languages and follows [pager]: the page at index i is the language at index i. */
    fun attach(pager: ViewPager2, @StringRes texts: List<Int>) {

        this.pager?.unregisterOnPageChangeCallback(onPage)
        this.pager = pager
        slide?.cancel()

        buildLabels(texts) { index -> this@LanguageSelector.pager?.setCurrentItem(index, true) }

        pager.registerOnPageChangeCallback(onPage)

        markSelected(pager.currentItem)
        show(pager.currentItem.toFloat())
    }

    /**
     * Shows [texts] as the languages with the one at [selected] chosen, for a screen without pages (the favorites and the history).
     * A tap slides the pill to the language tapped (over [Motion.MEDIUM] ms, at once when the system animations are off) and
     * calls [onSelected] with its index.
     */
    fun bind(@StringRes texts: List<Int>, selected: Int, onSelected: (Int) -> Unit) {

        pager?.unregisterOnPageChangeCallback(onPage)
        pager = null
        slide?.cancel()

        buildLabels(texts) { index ->
            if (index != chosen) {
                choose(index, animate = true)
                onSelected(index)
            }
        }

        choose(selected, animate = false)
    }

    /** Moves the choice to [index] without telling anybody (the screen changed it itself). */
    fun select(index: Int) = choose(index, animate = false)

    private var chosen = 0
    private var slide: ValueAnimator? = null

    private fun choose(index: Int, animate: Boolean) {

        chosen = index
        markSelected(index)
        slide?.cancel()

        if (!animate || !Motion.enabled(context) || position == index.toFloat()) {
            show(index.toFloat())
            return
        }

        slide = ValueAnimator.ofFloat(position, index.toFloat()).apply {
            duration = Motion.MEDIUM
            addUpdateListener { show(it.animatedValue as Float) }
            start()
        }
    }

    private fun buildLabels(@StringRes texts: List<Int>, onTap: (Int) -> Unit) {

        row.removeAllViews()
        labels.clear()

        texts.forEachIndexed { index, text ->

            val label = TextView(context).apply {
                TextViewCompat.setTextAppearance(this, R.style.TextAppearance_MyKamus_TabLabel)
                setText(text)
                gravity = Gravity.CENTER
                maxLines = 1
                minHeight = touch
                isClickable = true
                isFocusable = true
                setBackgroundResource(selectableBackground())
                setOnClickListener { onTap(index) }
            }

            labels.add(label)
            row.addView(label, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
        }
    }

    private fun selectableBackground(): Int {
        val value = android.util.TypedValue()
        context.theme.resolveAttribute(android.R.attr.selectableItemBackground, value, true)
        return value.resourceId
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // One language's share of the width: the pill is exactly that wide.
        val share = (MeasureSpec.getSize(widthMeasureSpec) - 2 * rim) / labels.size.coerceAtLeast(1)
        (indicator.layoutParams as LayoutParams).width = share.coerceAtLeast(0)
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        show(position)
    }

    override fun onDetachedFromWindow() {
        pager?.unregisterOnPageChangeCallback(onPage)
        pager = null
        // Nothing animated here outlives the screen.
        slide?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // Back on screen (a view that was detached and attached again): follow the pages once more.
        pager?.let { it.unregisterOnPageChangeCallback(onPage); it.registerOnPageChangeCallback(onPage) }
    }

    /** Puts the pill at [fractional] (the page index plus how far the next page has come) and blends the label colours. */
    private fun show(fractional: Float) {

        position = fractional

        val count = labels.size
        if (count == 0) return

        val rtl = layoutDirection == LAYOUT_DIRECTION_RTL
        val visual = if (rtl) (count - 1) - fractional else fractional

        indicator.translationX = visual * indicator.layoutParams.width.toFloat()

        labels.forEachIndexed { index, label ->
            val closeness = (1f - abs(fractional - index)).coerceIn(0f, 1f)
            label.setTextColor(colors.evaluate(closeness, idleColor, selectedColor) as Int)
        }
    }

    private fun markSelected(selected: Int) {
        labels.forEachIndexed { index, label -> label.isSelected = index == selected }
    }
}
