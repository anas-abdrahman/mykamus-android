package com.mynasmah.mykamus.data

import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.data.study.Answers
import com.mynasmah.mykamus.data.study.Quiz
import com.mynasmah.mykamus.data.study.Verdict
import com.mynasmah.mykamus.utils.Constants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QuizTest {

    private fun word(arabic: String, malay: String, english: String) = Kamus().apply {
        arab_1 = arabic; arab_2 = Constants.EXTRA_EMPTY; melayu = malay; this.english = english
    }

    private val red = Quiz.answers(word("أَحْمَر", "Merah", "Red"), Constants.AR)
    private val alsoRed = Quiz.answers(word("حَمْراء", "Merah", "Red, Scarlet"), Constants.AR)
    private val book = Quiz.answers(word("كِتَاب", "Buku, Kitab", "Book"), Constants.AR)
    private val water = Quiz.answers(word("مَاء", "Air", "Water"), Constants.AR)

    @Test
    fun anArabicWordIsAnsweredByItsMeaningAndTheOtherLanguagesByTheArabic() {
        assertEquals("Buku, Kitab", book.label)
        assertEquals(listOf("Buku", "Kitab", "Book"), book.accepted)
        assertEquals(Answers("كِتَاب", listOf("كِتَاب")), Quiz.answers(word("كِتَاب", "Buku", "Book"), Constants.MY))
    }

    @Test
    fun aWordWithTheSameMeaningIsNeverOfferedAsAWrongChoice() {
        repeat(20) { seed ->
            val choices = Quiz.choices(red, listOf(alsoRed, book, water), 3, Random(seed))!!
            assertEquals(setOf("Merah", "Buku, Kitab", "Air"), choices.toSet())
        }
        assertNull(Quiz.choices(red, listOf(alsoRed, red), 2))
        assertNull(Quiz.choices(red, listOf(book), 3))
        assertTrue(Quiz.choices(red, listOf(book), 2)!!.contains("Merah"))
    }

    @Test
    fun anAnswerThatIsNearlyRightIsAccepted() {
        assertEquals(Verdict.RIGHT, Quiz.judge("  KITAB ", book.accepted))
        assertEquals(Verdict.RIGHT, Quiz.judge("book.", book.accepted))
        assertEquals(Verdict.CLOSE, Quiz.judge("Pengetahun", listOf("Pengetahuan")))
        assertEquals(Verdict.CLOSE, Quiz.judge("kitba", book.accepted))
        assertEquals(Verdict.WRONG, Quiz.judge("meja", book.accepted))
        assertEquals(Verdict.WRONG, Quiz.judge("", book.accepted))
    }

    @Test
    fun aShortWordMustBeExactBecauseOneLetterMakesAnotherWord() {
        assertEquals(Verdict.WRONG, Quiz.judge("batu", listOf("Baru")))
        assertEquals(Verdict.WRONG, Quiz.judge("api", listOf("Air")))
    }

    @Test
    fun aSpokenAnswerCountsOnlyWhenClearlyHeard() {
        assertTrue(Quiz.clearlyHeard(0, 0.9f))
        assertFalse(Quiz.clearlyHeard(1, 0.9f))
        assertFalse(Quiz.clearlyHeard(0, 0.5f))
        assertFalse(Quiz.clearlyHeard(0, null))
    }

    @Test
    fun arabicForgivesHarakatHamzaAndTheArticleButNotAnotherLetter() {
        assertEquals(Verdict.RIGHT, Quiz.judge("احمر", listOf("أَحْمَر")))
        assertEquals(Verdict.RIGHT, Quiz.judge("الكتاب", listOf("كِتَاب")))
        assertEquals(Verdict.WRONG, Quiz.judge("كتب", listOf("كِتَاب")))
    }
}
