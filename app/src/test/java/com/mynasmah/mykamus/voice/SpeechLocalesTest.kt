package com.mynasmah.mykamus.voice

import com.mynasmah.mykamus.utils.Constants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpeechLocalesTest {

    @Test
    fun eachLanguageListensAndSpeaksInItsOwnLocale() {
        assertEquals("ar", SpeechLocales.recognitionTag(Constants.AR))
        assertEquals("ms-MY", SpeechLocales.recognitionTag(Constants.MY))
        assertEquals("en", SpeechLocales.recognitionTag(Constants.EN))
        assertEquals("ms", SpeechLocales.speechLocale(Constants.MY).language)
        assertEquals("MY", SpeechLocales.speechLocale(Constants.MY).country)
    }

    @Test
    fun anUnknownLanguageFallsBackToEnglish() {
        assertEquals("en", SpeechLocales.recognitionTag("klingon"))
    }

    @Test
    fun theBestMatchIsTheFirstNonBlankCandidateTrimmed() {
        assertEquals("buku", SpeechLocales.bestMatch(listOf("  ", " buku ", "buka")))
        assertNull(SpeechLocales.bestMatch(listOf(" ", "")))
        assertNull(SpeechLocales.bestMatch(null))
    }
}
