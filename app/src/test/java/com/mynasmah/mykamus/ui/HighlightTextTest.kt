package com.mynasmah.mykamus.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class HighlightTextTest {

    private fun latin(text: String, query: String) = HighlightText.ranges(text, query, arabic = false)
    private fun arabic(text: String, query: String) = HighlightText.ranges(text, query, arabic = true)

    // ------------------------------------------------------------------- Latin

    @Test
    fun aLatinSearchIsFoundIgnoringCase() {
        assertEquals(listOf(0 to 3), latin("Water", "wat"))
        assertEquals(listOf(4 to 7), latin("Rainwater", "WAT"))
    }

    @Test
    fun everyOccurrenceIsMarked() {
        assertEquals(listOf(1 to 3, 3 to 5), latin("banana", "an"))
    }

    @Test
    fun aWordThatDoesNotContainTheSearchIsNotMarked() {
        // the dictionary also finds inflected forms and other spellings: nothing is invented for them
        assertTrue(latin("went", "go").isEmpty())
    }

    @Test
    fun anEmptySearchMarksNothingAndLeavesTheTextAsItIs() {
        assertTrue(latin("water", "").isEmpty())
        val text = "water"
        assertSame(text, HighlightText.mark(text, "   ", 0, arabic = false))
        assertSame(text, HighlightText.mark(text, "", 0, arabic = false))
    }

    // ------------------------------------------------------------------ Arabic

    @Test
    fun aSearchWithoutVowelMarksFindsTheWordWrittenWithThem() {
        val word = "كَتَبَ"   // kataba, every letter with a fatha
        assertEquals(listOf(0 to word.length), arabic(word, "كتب"))
    }

    @Test
    fun aSearchWithVowelMarksFindsTheWordWrittenWithoutThem() {
        assertEquals(listOf(0 to 3), arabic("كتب", "كَتَبَ"))
    }

    @Test
    fun theMarkCoversTheVowelMarksOfTheLettersItCovers() {
        val word = "مَكْتَب"   // maktab: the sukun on kaf and the fatha on ta are inside the match
        val found = arabic(word, "كت")
        assertEquals(1, found.size)
        assertEquals("كْتَ", word.substring(found[0].first, found[0].second))
    }

    @Test
    fun aMatchInTheMiddleOfAWordIsMarkedOnlyThere() {
        assertEquals(listOf(1 to 4), arabic("مكتبة", "كتب"))
    }

    @Test
    fun theAlefFormsAreTheSameLetter() {
        val ahmad = "أَحْمَد"
        assertEquals(listOf(0 to ahmad.length), arabic(ahmad, "احمد"))
        assertEquals(listOf(0 to 4), arabic("احمد", "أحمد"))
        assertEquals(listOf(0 to 3), arabic("إسلام", "اسل"))
    }

    @Test
    fun alefMaksuraAndYehAreTheSameLetter() {
        val guidance = "هُدًى"
        assertEquals(listOf(0 to guidance.length), arabic(guidance, "هدي"))
    }

    @Test
    fun theTatweelStretchIsIgnored() {
        val stretched = "كـتـاب"
        assertEquals(listOf(0 to stretched.length), arabic(stretched, "كتاب"))
    }

    @Test
    fun anArabicWordThatDoesNotContainTheSearchIsNotMarked() {
        assertTrue(arabic("كتاب", "قلم").isEmpty())
    }

    @Test
    fun aSearchOfOnlyVowelMarksMarksNothing() {
        assertTrue(arabic("كتاب", "\u064E\u0652\u0651\u064B").isEmpty())
    }
}
