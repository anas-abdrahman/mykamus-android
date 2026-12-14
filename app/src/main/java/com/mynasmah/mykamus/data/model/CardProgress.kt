package com.mynasmah.mykamus.data.model

import androidx.annotation.Keep

/**
 * How well the user knows one thing about one favorite word, saved as JSON by Gson (the field names are the saved
 * format). Like a favorite, it belongs to one language. Every field has a default, so progress saved before a field
 * existed is still read.
 */
@Keep
data class CardProgress(
    val id: Int = 0,
    val bahasa: String = "",
    /** 0 = not known yet; the higher the box the longer until the next question (see Leitner). */
    val box: Int = 0,
    /** The day it should be asked again, counted in days since 1970. */
    val due: Long = 0,
    /** What is measured: the meaning, or the spelling. Progress saved without it is about the meaning. */
    val skill: String = MEANING,
    /** On how many different days it was recalled unaided since it was last got wrong. */
    val recalls: Int = 0,
    /** The last of those days; -1 when there is none. */
    val lastRecall: Long = -1,
) {
    companion object {
        const val MEANING = "meaning"
        const val SPELLING = "spelling"
    }
}
