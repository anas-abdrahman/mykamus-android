package com.mynasmah.mykamus.ui.home

import com.mynasmah.mykamus.utils.Constants

/** Text that arrives from another app, made into a search. */
object LookUpText {

    /** Long enough for any entry of the dictionary; a whole page that was shared is cut to its beginning. */
    private const val MAX_LENGTH = 60

    /** One line, single spaces, and without the punctuation that a selection often takes along. */
    fun clean(text: CharSequence?): String =
            text?.toString().orEmpty()
                    .replace(Regex("\\s+"), " ")
                    .take(MAX_LENGTH)
                    .trim { !it.isLetterOrDigit() && Character.getType(it) != Character.NON_SPACING_MARK.toInt() }

    /** Arabic script is searched in Arabic. Latin letters stay on the Malay or English page shown, else go to Malay. */
    fun language(text: String, shown: String): String = when {
        text.any { it in '\u0600'..'\u06FF' || it in '\u0750'..'\u077F' } -> Constants.AR
        shown == Constants.EN -> Constants.EN
        else -> Constants.MY
    }
}
