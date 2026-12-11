package com.mynasmah.mykamus.ui.widget

import android.view.Gravity
import android.widget.EditText
import androidx.core.widget.doAfterTextChanged

/**
 * The look of every search field: its HINT sits in the middle of the field. Once something is typed the text goes to the start
 * of the field (left for Latin text), or stays in the middle when [centerTypedText] says so (Arabic). Only the alignment changes:
 * what is typed, the caret and the keyboard behave as in any text field.
 *
 * @return a function that applies the alignment again; call it when what [centerTypedText] answers has changed (another language).
 */
fun EditText.centerHint(centerTypedText: () -> Boolean = { false }): () -> Unit {

    val apply = {
        val middle = text.isNullOrEmpty() || centerTypedText()
        val wanted = if (middle) Gravity.CENTER else Gravity.START or Gravity.CENTER_VERTICAL
        if (gravity != wanted) gravity = wanted
    }

    doAfterTextChanged { apply() }
    apply()

    return apply
}
