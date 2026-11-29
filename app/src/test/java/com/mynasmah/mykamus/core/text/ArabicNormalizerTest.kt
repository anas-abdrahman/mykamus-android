package com.mynasmah.mykamus.core.text

import com.mynasmah.mykamus.core.text.ArabicNormalizer.Level.MINIMAL
import com.mynasmah.mykamus.core.text.ArabicNormalizer.Level.SEARCH
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.util.Locale

class ArabicNormalizerTest {

    private fun minimal(text: String) = ArabicNormalizer.normalize(text, MINIMAL)
    private fun search(text: String) = ArabicNormalizer.normalize(text, SEARCH)

    // ------------------------------------------------------- vocalized / unvocalized input

    @Test
    fun fullyVocalizedInputLosesItsHarakatAtBothLevels() {
        assertEquals("ارسل", minimal("اَرْسَلَ"))
        assertEquals("ارسل", search("اَرْسَلَ"))
        assertEquals("محمد", minimal("مُحَمَّد"))      // damma, fatha, shadda
        assertEquals("كتابا", minimal("كِتَابًا"))     // kasra, fatha, tanwin fath
        assertEquals("كتاب", minimal("كِتَابٌ"))       // tanwin damm
        assertEquals("كتاب", minimal("كِتَابٍ"))       // tanwin kasr
    }

    @Test
    fun unvocalizedInputIsUnchangedAtTheMinimalLevel() {
        assertEquals("كتاب", minimal("كتاب"))
        assertEquals("مدرسة", minimal("مدرسة"))
        assertEquals("أرسل", minimal("أرسل"))
    }

    @Test
    fun vocalizedAndUnvocalizedSpellingsGiveTheSameKey() {
        assertEquals(search("كتاب"), search("كِتَابٌ"))
        assertEquals(minimal("كتاب"), minimal("كِتَابٌ"))
    }

    // ------------------------------------------------------------- alef and hamza variants

    @Test
    fun minimalLevelKeepsAlefAndHamzaSpellings() {
        assertEquals("أرسل", minimal("أرسل"))
        assertEquals("إسلام", minimal("إسلام"))
        assertEquals("آمن", minimal("آمن"))
        assertNotEquals(minimal("أرسل"), minimal("ارسل"))
    }

    @Test
    fun searchLevelFoldsAlefVariantsToPlainAlef() {
        assertEquals("ارسل", search("أرسل"))
        assertEquals("اسلام", search("إسلام"))
        assertEquals("امن", search("آمن"))
        assertEquals("الكتاب", search("ٱلْكِتَاب"))  // alef wasla
    }

    @Test
    fun hamzaOnACarrierIsFoldedButAStandaloneHamzaIsNot() {
        assertEquals("سوال", search("سؤال"))
        assertEquals("مسيول", search("مسئول"))
        assertEquals("سؤال", minimal("سؤال"))
        assertEquals("ماء", search("ماء"))   // folding the hamza away would give "ما"
        assertEquals("ماء", minimal("ماء"))
    }

    @Test
    fun decomposedAlefWithMaddaIsRecomposedBeforeMarksAreRemoved() {
        val decomposed = "ا\u0653من"             // alef + madda above + mim + noon
        assertEquals("آمن", minimal(decomposed))
        assertEquals("امن", search(decomposed))
    }

    // ----------------------------------------------------------- ya and alef maqsura, ta marbuta

    @Test
    fun alefMaqsuraAndYaAreDistinctAtTheMinimalLevelAndEqualAtTheSearchLevel() {
        assertNotEquals(minimal("على"), minimal("علي"))
        assertEquals(search("على"), search("علي"))
        assertEquals("مصطفي", search("مصطفى"))
    }

    @Test
    fun taMarbutaAndHaAreDistinctAtTheMinimalLevelAndEqualAtTheSearchLevel() {
        assertNotEquals(minimal("مدرسة"), minimal("مدرسه"))
        assertEquals(search("مدرسة"), search("مدرسه"))
        assertEquals("مدرسه", search("مدرسَة"))
    }

    @Test
    fun persianKafAndYehFoldToTheArabicLetters() {
        assertEquals("كتاب", search("کتاب"))
        assertEquals("علي", search("علی"))
        assertEquals("کتاب", minimal("کتاب"))
    }

    // ------------------------------------------------------------- mixed, empty, tatweel

    @Test
    fun latinTextDigitsAndPunctuationAreLeftAlone() {
        assertEquals("كتاب book", search("كتاب book"))
        assertEquals("Book كتاب 123", search("Book كِتَابٌ 123"))
        assertEquals("كتاب، قلم", search("كتاب، قلم"))
        assertEquals("Water", search("Water"))   // no case folding
    }

    @Test
    fun emptyAndBlankInputGiveAnEmptyKey() {
        assertEquals("", minimal(""))
        assertEquals("", search(""))
        assertEquals("", search("   "))
        assertEquals("", search("ـَّ"))   // only tatweel and marks
    }

    @Test
    fun tatweelAndDiacriticsAreRemovedAnywhereInTheWord() {
        assertEquals("محمد", minimal("مـــحـــمـــد"))
        assertEquals("كتاب", minimal("ـــكتاب"))
        assertEquals("الله", minimal("اللّٰه"))    // shadda + dagger alef
        assertEquals("رحمن", minimal("رَحْمٰن"))   // sukun + dagger alef
        assertEquals("كتب", minimal("كَتَبَ"))
    }

    @Test
    fun presentationFormsBecomeOrdinaryLetters() {
        assertEquals("الله", minimal("ﷲ"))   // ARABIC LIGATURE ALLAH
        assertEquals("لا", minimal("ﻻ"))     // ARABIC LIGATURE LAM WITH ALEF
    }

    @Test
    fun invisibleCharactersAreRemoved() {
        assertEquals("كتاب", minimal("كت\u00ADاب"))           // soft hyphen
        assertEquals("كتاب", minimal("كتاب\u200B"))           // zero-width space
        assertEquals("كتاب", minimal("\u200Fكتاب\u200E"))     // directional marks
        assertEquals("كتاب", minimal("\uFEFFكتاب"))           // byte order mark
    }

    @Test
    fun whitespaceIsCollapsedAndTrimmed() {
        assertEquals("كتاب جميل", minimal("  كتاب \t جميل  "))
        assertEquals("كتاب جميل", minimal("كتاب\u00A0\u00A0جميل"))
        assertEquals("كتاب جميل", minimal("كتاب\nجميل"))
    }

    // ------------------------------------------------------------------------- properties

    @Test
    fun normalizationIsIdempotent() {
        val samples = listOf("اَرْسَلَ", "مُحَمَّد", "أإآٱ", "مدرسة", "على", "سؤال", "كتاب book", "  ", "ـ", "ﷲ", "کتاب")
        for (level in ArabicNormalizer.Level.values()) {
            for (sample in samples) {
                val once = ArabicNormalizer.normalize(sample, level)
                assertEquals("$level $sample", once, ArabicNormalizer.normalize(once, level))
            }
        }
    }

    @Test
    fun theSearchKeyIsAFoldingOfTheMinimalKey() {
        for (sample in listOf("أرسل", "مدرسة", "على", "سؤال", "اَرْسَلَ")) {
            assertEquals(sample, search(sample), ArabicNormalizer.normalize(minimal(sample), SEARCH))
        }
    }

    @Test
    fun theResultDoesNotDependOnTheDefaultLocale() {
        val original = Locale.getDefault()
        try {
            val expected = search("Instanbul I كِتَابٌ")
            for (locale in listOf(Locale("tr", "TR"), Locale("ar", "SA"), Locale.ROOT)) {
                Locale.setDefault(locale)
                assertEquals(locale.toString(), expected, search("Instanbul I كِتَابٌ"))
            }
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test
    fun theNormalizationVersionIsDeclared() {
        assertEquals(1, ArabicNormalizer.VERSION)
    }
}
