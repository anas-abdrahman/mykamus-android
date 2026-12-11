package com.mynasmah.mykamus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SuggestionTextTest {

    @Test
    fun symbolsAtTheStartAndTheEndOfAWordAreRemoved() {
        assertEquals("Water", SuggestionText.clean("(Water"))
        assertEquals("Water", SuggestionText.clean("Water)"))
        assertEquals("Water", SuggestionText.clean("(Water,"))
        assertEquals("Water", SuggestionText.clean("\"Water\""))
        assertEquals("Water", SuggestionText.clean("[Water];"))
        assertEquals("Water", SuggestionText.clean("  -Water-  "))
        assertEquals("Water", SuggestionText.clean("Water?!"))
    }

    @Test
    fun whatIsInsideAWordStays() {
        assertEquals("Anti-Aircraft", SuggestionText.clean("Anti-Aircraft"))
        assertEquals("Ka'bah", SuggestionText.clean("(Ka'bah)"))
        assertEquals("R&D", SuggestionText.clean("R&D"))
        assertEquals("Mother-In-Law", SuggestionText.clean("(Mother-In-Law)"))
    }

    @Test
    fun anApostropheAtTheEndStaysBecauseItSpellsSomeMalayWords() {
        assertEquals("Wara'", SuggestionText.clean("Wara'"))
        assertEquals("Wara'", SuggestionText.clean("(Wara')"))
        assertEquals("Ma\u2019", SuggestionText.clean("Ma\u2019"))
    }

    @Test
    fun anApostropheAtTheStartIsASymbol() {
        assertEquals("Water", SuggestionText.clean("'Water"))
    }

    @Test
    fun arabicKeepsItsVowelMarksAndLosesItsPunctuation() {
        val word = "\u0643\u0650\u062A\u064E\u0627\u0628\u064C"   // kitabun, with its harakat (the last is a tanwin)
        assertEquals(word, SuggestionText.clean(word))
        assertEquals(word, SuggestionText.clean("($word)"))
        assertEquals("\u0623\u064A", SuggestionText.clean("\u0623\u064A\u061F"))      // a question mark
        assertEquals("\u0643\u0645", SuggestionText.clean("\u0643\u0645!"))
        assertEquals("\u0645\u0627\u0621", SuggestionText.clean("\u060C\u0645\u0627\u0621"))   // an Arabic comma
    }

    @Test
    fun nothingButSymbolsLeavesNothing() {
        assertNull(SuggestionText.clean(""))
        assertNull(SuggestionText.clean("   "))
        assertNull(SuggestionText.clean("()"))
        assertNull(SuggestionText.clean("-,;"))
        assertNull(SuggestionText.clean("\u061F"))
    }

    @Test
    fun theTypedWordComesFirstThenTheShorterAndNoWordTwice() {
        val shown = SuggestionText.tidy(
                typed = "water",
                starting = listOf("Waterfall", "(Water", "Waters", "water", "Watered"),
                containing = listOf("Seawater", "Water)", "Rainwater", "seawater")
        )

        assertEquals(listOf("Water", "Waters", "Watered", "Waterfall", "Seawater", "Rainwater"), shown)
    }

    @Test
    fun wordsThatBecomeEmptyAreDroppedFromTheList() {
        assertEquals(listOf("Water"), SuggestionText.tidy("wa", listOf("()", "Water", "  "), listOf(",", "")))
    }

    @Test
    fun theDidYouMeanListIsCleanedAndHasNoRepeats() {
        assertEquals(listOf("Water", "Waiter"), SuggestionText.words(listOf("Water", "(Water,", "WATER", "Waiter)", "")))
    }
}
