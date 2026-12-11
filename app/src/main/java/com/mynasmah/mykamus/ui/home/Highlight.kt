package com.mynasmah.mykamus.ui.home

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import com.mynasmah.mykamus.ui.HighlightText

/** [text] with the part that matches [query] in [color] (the same matching rules as the View rows: see HighlightText). */
fun highlighted(text: String, query: String, arabic: Boolean, color: Color): AnnotatedString = buildAnnotatedString {
    append(text)
    HighlightText.ranges(text, query.trim(), arabic).forEach { (start, end) -> addStyle(SpanStyle(color = color), start, end) }
}
