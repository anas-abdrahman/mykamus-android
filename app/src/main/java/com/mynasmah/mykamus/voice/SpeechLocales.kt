package com.mynasmah.mykamus.voice

import com.mynasmah.mykamus.utils.Constants
import java.util.Locale

/** Which locale voice input and text-to-speech use for each dictionary language. Pure, so it is unit-tested. */
object SpeechLocales {

    /** The BCP-47 tag the speech recogniser is asked to listen for. Malay is the Malaysian one. */
    fun recognitionTag(language: String): String = when (language) {
        Constants.AR -> "ar"
        Constants.MY -> "ms-MY"
        else -> "en"
    }

    /** The locale the text-to-speech engine speaks in. */
    fun speechLocale(language: String): Locale = Locale.forLanguageTag(recognitionTag(language))

    /** The first usable candidate of a recogniser's answer (it lists the likeliest first): trimmed, or null when it heard nothing. */
    fun bestMatch(candidates: List<String>?): String? = candidates.orEmpty().map { it.trim() }.firstOrNull { it.isNotEmpty() }
}
