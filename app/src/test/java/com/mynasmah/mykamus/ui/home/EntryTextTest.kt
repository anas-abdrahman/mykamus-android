package com.mynasmah.mykamus.ui.home

import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.LANGUAGE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EntryTextTest {

    private fun entry(arabic: String? = "كتاب", derived: String? = "كتب", malay: String? = "buku", english: String? = "book") = Kamus().apply {
        id = 1; arab_1 = arabic; arab_2 = derived; melayu = malay; this.english = english
    }

    @Test
    fun anArabicSearchHeadlinesTheArabicWordWithItsFormsAndListsMalayThenEnglish() {
        val text = EntryText.of(entry(), Constants.AR)

        assertEquals("كتاب", text.headline)
        assertEquals(LANGUAGE.ARAB, text.headlineLanguage)
        assertEquals("كتب", text.derived)
        assertEquals(listOf(LANGUAGE.MELAYU to "buku", LANGUAGE.ENGLISH to "book"), text.sections.map { it.language to it.text })
    }

    @Test
    fun aMalaySearchHeadlinesMalayAndJoinsTheArabicFormsOnOneLine() {
        val text = EntryText.of(entry(), Constants.MY)

        assertEquals("buku", text.headline)
        assertNull(text.derived)
        assertEquals(listOf(LANGUAGE.ARAB to "كتاب  :  كتب", LANGUAGE.ENGLISH to "book"), text.sections.map { it.language to it.text })
    }

    @Test
    fun anEnglishSearchHeadlinesEnglishThenArabicThenMalay() {
        val text = EntryText.of(entry(), Constants.EN)

        assertEquals("book", text.headline)
        assertEquals(listOf(LANGUAGE.ARAB, LANGUAGE.MELAYU), text.sections.map { it.language })
    }

    @Test
    fun fieldsTheDictionaryLeavesEmptyAreNotShown() {
        val text = EntryText.of(entry(derived = " -- ", malay = " -- ", english = "  "), Constants.AR)

        assertNull(text.derived)
        assertEquals(emptyList<EntryText.Section>(), text.sections)
    }
}
