package com.mynasmah.mykamus.data

import com.mynasmah.mykamus.data.study.Imla
import com.mynasmah.mykamus.data.study.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ImlaTest {

    @Test
    fun severalWordsInOneFieldAreSeparated() {
        assertEquals(listOf("أَحْمَرَ", "يُحْمِرُ"), Imla.forms("أَحْمَرَ - يُحْمِرُ"))
        assertEquals(emptyList<String>(), Imla.forms(" -- "))
        // The plural, a preposition and a subject label are notes, not the word.
        assertEquals(listOf("مَاء"), Imla.forms("مَاء ج: مِيَاه"))
        assertEquals(listOf("اِبْتَحَثَ"), Imla.forms("اِبْتَحَثَ (عن)"))
        assertEquals(listOf("قارِّيّ"), Imla.forms("(ج: أُمُور) قارِّيّ"))
        assertEquals(listOf("اِسْمُ مَفْعُول"), Imla.forms("اِسْمُ مَفْعُول [لغة]"))
    }

    @Test
    fun theRightSpellingIsAlwaysOneOfTheChoicesAndTheOthersDiffer() {
        repeat(50) { seed ->
            val choices = Imla.choices("مَدْرَسَة", emptyList(), 3, Random(seed))!!
            assertEquals(3, choices.toSet().size)
            assertTrue("مَدْرَسَة" in choices)
        }
    }

    @Test
    fun hamzaAndTaMarbutaMistakesAreOffered() {
        val seen = (0..100).flatMap { Imla.choices("أَمَة", emptyList(), 3, Random(it))!! }.toSet()

        assertTrue("إَمَة" in seen)
        assertTrue("أَمَه" in seen)
    }

    @Test
    fun aSpellingTheDictionaryAlsoHasIsNeverCalledWrong() {
        repeat(100) { seed ->
            assertTrue("إِنْ" !in Imla.choices("أَنْ", listOf("إِنْ"), 2, Random(seed))!!)
        }
    }

    @Test
    fun aWordWithNothingToGetWrongGivesNoQuestion() {
        assertNull(Imla.choices("لم", emptyList(), 2))
    }

    @Test
    fun dictationNeedsEveryLetterButNotTheVowels() {
        assertEquals(Verdict.RIGHT, Imla.judge("أحمر", listOf("أَحْمَر")))
        assertEquals(Verdict.WRONG, Imla.judge("احمر", listOf("أَحْمَر")))
        assertEquals(Verdict.WRONG, Imla.judge("مدرسه", listOf("مَدْرَسَة")))
        assertEquals(Verdict.WRONG, Imla.judge("", listOf("مَدْرَسَة")))
    }
}
