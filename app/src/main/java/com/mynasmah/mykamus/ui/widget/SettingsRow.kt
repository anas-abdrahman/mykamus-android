package com.mynasmah.mykamus.ui.widget

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.res.use
import com.google.android.material.materialswitch.MaterialSwitch
import com.mynasmah.mykamus.R

/**
 * One row of a settings list or of a list of choices: an icon in a well, a title, an optional summary and what sits at
 * the end of the row: nothing, a chevron (opens another screen), a check mark (the chosen one of a list) or a switch.
 * The whole row is the touch target (at least 64dp high), so a toggle row can be switched from anywhere on it.
 */
class SettingsRow @JvmOverloads constructor(
        context: Context,
        attrs: AttributeSet? = null,
        defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private val icon: ImageView
    private val title: TextView
    private val summary: TextView
    private val chevron: ImageView
    private val check: ImageView
    private val toggle: MaterialSwitch

    private val trailing: Int

    init {
        orientation = HORIZONTAL
        gravity = android.view.Gravity.CENTER_VERTICAL
        minimumHeight = resources.getDimensionPixelSize(R.dimen.space_32) * 2
        val h = resources.getDimensionPixelSize(R.dimen.space_16)
        val v = resources.getDimensionPixelSize(R.dimen.space_12)
        setPadding(h, v, h, v)
        isClickable = true
        isFocusable = true
        // The views inside have ids of their own that every row repeats: saving and restoring their state by id
        // would give one row the state of another (a switch that turned itself off after the screen was recreated).
        isSaveFromParentEnabled = false

        val outValue = android.util.TypedValue()
        context.theme.resolveAttribute(android.R.attr.selectableItemBackground, outValue, true)
        setBackgroundResource(outValue.resourceId)

        LayoutInflater.from(context).inflate(R.layout.view_settings_row, this, true)

        icon = findViewById(R.id.row_icon)
        title = findViewById(R.id.row_title)
        summary = findViewById(R.id.row_summary)
        chevron = findViewById(R.id.row_chevron)
        check = findViewById(R.id.row_check)
        toggle = findViewById(R.id.row_switch)

        var kind = TRAILING_CHEVRON

        context.obtainStyledAttributes(attrs, R.styleable.SettingsRow, defStyleAttr, 0).use { a ->
            a.getResourceId(R.styleable.SettingsRow_rowIcon, 0).takeIf { it != 0 }?.let { icon.setImageResource(it) }
                    ?: run { icon.visibility = GONE }
            a.getText(R.styleable.SettingsRow_rowTitle)?.let { title.text = it }
            a.getText(R.styleable.SettingsRow_rowSummary)?.let { setSummary(it) }
            kind = a.getInt(R.styleable.SettingsRow_rowTrailing, TRAILING_CHEVRON)
        }

        trailing = kind
        chevron.visibility = if (kind == TRAILING_CHEVRON) VISIBLE else GONE
        toggle.visibility = if (kind == TRAILING_TOGGLE) VISIBLE else GONE
        // The check shows only on the chosen row (see setChosen).
        check.visibility = GONE
    }

    fun setTitle(text: CharSequence?) {
        title.text = text
    }

    fun setSummary(text: CharSequence?) {
        summary.text = text
        summary.visibility = if (text.isNullOrEmpty()) GONE else VISIBLE
    }

    /** For a row of a list of choices: shows the check mark on the chosen one. */
    fun setChosen(chosen: Boolean) {
        if (trailing != TRAILING_CHECK) return
        check.visibility = if (chosen) VISIBLE else View.INVISIBLE
        isSelected = chosen
    }

    /** For a switch row: the state of the switch. Does not call the listener. */
    var isToggled: Boolean
        get() = toggle.isChecked
        set(value) {
            toggle.isChecked = value
        }

    /** For a switch row: a tap anywhere on the row flips the switch and reports the new state. */
    fun onToggled(listener: (Boolean) -> Unit) {
        setOnClickListener {
            toggle.isChecked = !toggle.isChecked
            listener(toggle.isChecked)
        }
    }

    private companion object {
        const val TRAILING_CHEVRON = 1
        const val TRAILING_TOGGLE = 3
        const val TRAILING_CHECK = 2
    }
}
