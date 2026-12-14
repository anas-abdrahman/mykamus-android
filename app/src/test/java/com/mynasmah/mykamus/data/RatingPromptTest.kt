package com.mynasmah.mykamus.data

import com.mynasmah.mykamus.testing.FakeTextStorage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RatingPromptTest {

    private var now = 1_000_000L
    private val prompt = RatingPrompt(FakeTextStorage()) { now }

    private fun open(times: Int) = repeat(times) { prompt.wordOpened() }

    @Test
    fun itAsksOnlyAfterEnoughWordsAndSomeDays() {
        assertFalse(prompt.due())
        open(RatingPrompt.WORDS)
        assertFalse("not on the first day", prompt.due())
        now += RatingPrompt.WAIT_MILLIS
        assertTrue(prompt.due())
    }

    @Test
    fun fewWordsAreNotEnoughHoweverLongAgo() {
        open(RatingPrompt.WORDS - 1)
        now += RatingPrompt.WAIT_MILLIS * 10
        assertFalse(prompt.due())
    }

    @Test
    fun itAsksOnce() {
        open(RatingPrompt.WORDS)
        now += RatingPrompt.WAIT_MILLIS
        prompt.asked()
        open(50)
        assertFalse(prompt.due())
    }
}
