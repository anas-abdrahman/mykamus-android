package com.mynasmah.mykamus.utils

import android.content.Context
import android.widget.TextView
import androidx.preference.PreferenceManager

/**
 * The text size the user chose in Appearance (Small, Medium, Large, Very large). It is a base size in sp for the words
 * in the results, the favorites and the details; headings and Arabic text are drawn a few sp larger than it.
 */
object FontPrefs {

    const val SMALL = 12f
    const val MEDIUM = 14f
    const val LARGE = 16f
    const val HUGE = 18f

    /** The base size in sp; [MEDIUM] unless the user chose another. */
    fun baseSp(context: Context): Float {
        val saved = PreferenceManager.getDefaultSharedPreferences(context).getString(Constants.PREF_FONT_SIZE, null)
        return saved?.toFloatOrNull()?.coerceIn(SMALL, HUGE) ?: MEDIUM
    }

    fun save(context: Context, sp: Float) {
        PreferenceManager.getDefaultSharedPreferences(context).edit().putString(Constants.PREF_FONT_SIZE, sp.toInt().toString()).apply()
    }

    /** Arabic is drawn larger than the Latin text next to it: the letters are smaller for the same size and carry vowel marks. */
    fun arabicSp(base: Float) = base + 10f

    fun headlineSp(base: Float) = base + 8f
}

/** Draws [this] as Arabic: right to left, aligned to the end of the line, at the Arabic size for [base]. */
fun TextView.asArabic(base: Float, extra: Float = 0f) {
    textDirection = android.view.View.TEXT_DIRECTION_RTL
    textAlignment = android.view.View.TEXT_ALIGNMENT_VIEW_END
    textSize = FontPrefs.arabicSp(base) + extra
    setLineSpacing(resources.displayMetrics.density * 8f, 1f)
}

/** Draws [this] as ordinary (left to right) text at [size] sp. */
fun TextView.asLatin(size: Float) {
    textDirection = android.view.View.TEXT_DIRECTION_FIRST_STRONG
    textAlignment = android.view.View.TEXT_ALIGNMENT_VIEW_START
    textSize = size
    setLineSpacing(resources.displayMetrics.density * 2f, 1f)
}
