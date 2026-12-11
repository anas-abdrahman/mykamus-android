package com.mynasmah.mykamus.ui.widget

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.res.use
import com.google.android.material.button.MaterialButton
import com.mynasmah.mykamus.R

/**
 * One component for every "nothing to show" screen: an empty list, a search with no result, an error with a Retry, a
 * dictionary that is not installed. An icon in a round well, a title, a message and an optional action button.
 *
 * Set it in XML (`app:stateIcon`, `app:stateTitle`, `app:stateMessage`, `app:stateAction`) or in code with [show].
 * `app:stateTitleId`, `app:stateMessageId` and `app:stateActionId` give the inner views an id of the screen's own
 * (the error state of the search page keeps the ids its tests look for).
 */
class StateView @JvmOverloads constructor(
        context: Context,
        attrs: AttributeSet? = null,
        defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private val icon: ImageView
    private val title: TextView
    private val message: TextView
    private val action: MaterialButton

    init {
        orientation = VERTICAL
        // The views inside have ids of their own that every row repeats: saving and restoring their state by id
        // would give one row the state of another (a switch that turned itself off after the screen was recreated).
        isSaveFromParentEnabled = false
        gravity = android.view.Gravity.CENTER
        val pad = resources.getDimensionPixelSize(R.dimen.space_24)
        setPadding(pad, pad, pad, pad)

        LayoutInflater.from(context).inflate(R.layout.view_state, this, true)

        icon = findViewById(R.id.state_icon)
        title = findViewById(R.id.state_title)
        message = findViewById(R.id.state_message)
        action = findViewById(R.id.state_action)

        context.obtainStyledAttributes(attrs, R.styleable.StateView, defStyleAttr, 0).use { a ->
            a.getResourceId(R.styleable.StateView_stateIcon, 0).takeIf { it != 0 }?.let { icon.setImageResource(it) }
            a.getText(R.styleable.StateView_stateTitle)?.let { title.text = it }
            a.getText(R.styleable.StateView_stateMessage)?.let { message.text = it }
            a.getText(R.styleable.StateView_stateAction)?.let { action.text = it; action.visibility = VISIBLE }
            a.getResourceId(R.styleable.StateView_stateTitleId, 0).takeIf { it != 0 }?.let { title.id = it }
            a.getResourceId(R.styleable.StateView_stateMessageId, 0).takeIf { it != 0 }?.let { message.id = it }
            a.getResourceId(R.styleable.StateView_stateActionId, 0).takeIf { it != 0 }?.let { action.id = it }
        }
    }

    /** Sets what the state says. [actionLabel] and [onAction] together show the button; without them it is hidden. */
    fun show(
            @DrawableRes iconRes: Int,
            @StringRes titleRes: Int,
            @StringRes messageRes: Int? = null,
            @StringRes actionLabel: Int? = null,
            onAction: (() -> Unit)? = null
    ) {
        icon.setImageResource(iconRes)
        title.setText(titleRes)

        if (messageRes != null) {
            message.setText(messageRes)
            message.visibility = VISIBLE
        } else {
            message.visibility = GONE
        }

        if (actionLabel != null && onAction != null) {
            action.setText(actionLabel)
            action.setOnClickListener { onAction() }
            action.visibility = VISIBLE
        } else {
            action.setOnClickListener(null)
            action.visibility = GONE
        }
    }

    /** The message with a text built at run time (for example the word that matched nothing). */
    fun setMessageText(text: CharSequence?) {
        message.text = text
        message.visibility = if (text.isNullOrEmpty()) View.GONE else View.VISIBLE
    }

    fun setTitleText(text: CharSequence?) {
        title.text = text
    }
}
