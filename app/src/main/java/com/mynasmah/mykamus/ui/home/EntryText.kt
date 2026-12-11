package com.mynasmah.mykamus.ui.home

import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.LANGUAGE

/**
 * What one dictionary entry shows in the language that was searched: the headline in that language, and the other
 * languages as labelled sections. A field the dictionary leaves empty (" -- ") is left out. The same rules as the
 * RecyclerView rows (KamusAdapter), in a form the screen only has to draw.
 */
data class EntryText(
    val headline: String,
    val headlineLanguage: LANGUAGE,
    /** Arabic forms that go on the headline line after a colon (only on an Arabic headline). */
    val derived: String?,
    val sections: List<Section>,
) {
    data class Section(val language: LANGUAGE, val text: String)

    companion object {

        private fun String?.clean(): String? = this?.takeUnless { it.isBlank() || it == Constants.EXTRA_EMPTY }

        fun of(kamus: Kamus, language: String): EntryText {
            val arabic = kamus.arab_1.orEmpty()
            val derived = kamus.arab_2.clean()
            val malay = kamus.melayu.clean()
            val english = kamus.english.clean()
            val arabicLine = listOfNotNull(arabic.ifBlank { null }, derived).joinToString("  :  ")

            fun sections(vararg all: Pair<LANGUAGE, String?>) = all.mapNotNull { (l, t) -> t?.takeIf { it.isNotBlank() }?.let { Section(l, it) } }

            return when (language) {
                Constants.MY -> EntryText(
                    malay.orEmpty(), LANGUAGE.MELAYU, null,
                    sections(LANGUAGE.ARAB to arabicLine, LANGUAGE.ENGLISH to english),
                )
                Constants.EN -> EntryText(
                    english.orEmpty(), LANGUAGE.ENGLISH, null,
                    sections(LANGUAGE.ARAB to arabicLine, LANGUAGE.MELAYU to malay),
                )
                else -> EntryText(
                    arabic, LANGUAGE.ARAB, derived,
                    sections(LANGUAGE.MELAYU to malay, LANGUAGE.ENGLISH to english),
                )
            }
        }
    }
}
