package com.mynasmah.mykamus.ui.home

import com.mynasmah.mykamus.utils.Constants
import org.junit.Assert.assertEquals
import org.junit.Test

class LookUpTextTest {

    @Test
    fun aSelectionLosesItsSurroundingPunctuationAndLineBreaks() {
        assertEquals("red book", LookUpText.clean("  \"red\nbook\", "))
        assertEquals("", LookUpText.clean(" ... "))
        assertEquals("", LookUpText.clean(null))
    }

    @Test
    fun theLastHarakahOfAnArabicWordStays() {
        val vocalized = "\u0643\u0650\u062a\u064e\u0627\u0628\u064c"
        assertEquals(vocalized, LookUpText.clean(vocalized + "\u060c"))
    }

    @Test
    fun theScriptDecidesTheLanguage() {
        assertEquals(Constants.AR, LookUpText.language("\u0643\u062a\u0627\u0628", Constants.EN))
        assertEquals(Constants.EN, LookUpText.language("book", Constants.EN))
        assertEquals(Constants.MY, LookUpText.language("buku", Constants.AR))
    }
}
