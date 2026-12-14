package com.mynasmah.mykamus.data

import com.mynasmah.mykamus.data.model.CardProgress.Companion.MEANING
import com.mynasmah.mykamus.data.model.CardProgress.Companion.SPELLING
import com.mynasmah.mykamus.data.study.Proof
import com.mynasmah.mykamus.data.study.StudyRepository
import com.mynasmah.mykamus.testing.FakeTextStorage
import com.mynasmah.mykamus.testing.kamus
import com.mynasmah.mykamus.utils.Constants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StudyRepositoryTest {

    private val today = 20_000L
    private val words = listOf(kamus(1), kamus(2), kamus(3))
    private val one = words[0]
    private val ar = Constants.AR

    private fun repo(storage: FakeTextStorage = FakeTextStorage()) = StudyRepository(storage)

    private fun StudyRepository.due(day: Long, list: List<com.mynasmah.mykamus.data.model.Kamus> = words) =
            dueCards(list, ar, day).map { it.id }

    private fun StudyRepository.say(day: Long, proof: Proof, correct: Boolean = true, skill: String = MEANING) =
            answer(one, ar, skill, correct, proof, day)

    private fun StudyRepository.isMastered(skill: String = MEANING) = mastered(listOf(one), ar, skill) == 1

    @Test
    fun everyNewFavoriteIsDue() {
        assertEquals(listOf(1, 2, 3), repo().due(today))
    }

    @Test
    fun aRecalledWordComesBackLaterEachTime() {
        val repo = repo()
        var day = today

        for (wait in listOf(1L, 3L, 7L, 14L, 30L, 30L)) {
            repo.say(day, Proof.RECALL)
            assertEquals(emptyList<Int>(), repo.due(day + wait - 1, listOf(one)))
            day += wait
            assertEquals(listOf(1), repo.due(day, listOf(one)))
        }
    }

    @Test
    fun masteryNeedsRecallOnTwoDifferentDays() {
        val repo = repo()
        repo.say(today, Proof.RECALL)
        repo.say(today, Proof.RECALL)
        assertEquals(false, repo.isMastered())

        repo.say(today + 1, Proof.RECALL)
        assertEquals(true, repo.isMastered())
    }

    @Test
    fun choosingOrSayingSoNeverProvesMastery() {
        for (proof in listOf(Proof.RECOGNITION, Proof.SELF)) {
            val repo = repo()
            for (day in today until today + 60) repo.say(day, proof)
            assertEquals("$proof", false, repo.isMastered())
        }
    }

    @Test
    fun choosingRightOnlyBringsTheWordToTheNextDay() {
        val repo = repo()
        for (day in listOf(today, today + 1, today + 2)) {
            repo.say(day, Proof.RECOGNITION)
            assertEquals(listOf(1), repo.due(day + 1, listOf(one)))
        }
    }

    @Test
    fun choosingRightDoesNotPushBackAWordRecalledBefore() {
        val repo = repo()
        repo.say(today, Proof.RECALL)
        repo.say(today + 1, Proof.RECALL) // box 2, due in three days
        repo.say(today + 4, Proof.RECOGNITION)

        assertEquals(2, repo.progressOf(one, ar, MEANING)?.box)
        assertEquals(true, repo.isMastered())
    }

    @Test
    fun aWrongAnswerStartsAgainAndTakesMasteryAway() {
        val repo = repo()
        repo.say(today, Proof.RECALL)
        repo.say(today + 1, Proof.RECALL)
        repo.say(today + 2, Proof.RECOGNITION, correct = false)

        assertEquals(false, repo.isMastered())
        assertEquals(0, repo.progressOf(one, ar, MEANING)?.box)
        assertEquals(listOf(1), repo.due(today + 2, listOf(one)))
    }

    @Test
    fun meaningAndSpellingAreRecordedApart() {
        val repo = repo()
        repo.say(today, Proof.RECALL)
        repo.say(today + 1, Proof.RECALL)

        assertEquals(true, repo.isMastered(MEANING))
        assertEquals(false, repo.isMastered(SPELLING))
        assertNull(repo.progressOf(one, ar, SPELLING))
    }

    @Test
    fun aWordIsDueForItsSpellingOnlyWhenSpellingCanBeAsked() {
        val repo = repo()
        repo.say(today, Proof.RECALL)
        repo.say(today, Proof.RECALL, correct = false, skill = SPELLING)

        assertEquals(listOf(1), repo.dueCards(listOf(one), ar, today).map { it.id })
        assertEquals(emptyList<Int>(), repo.dueCards(listOf(one), ar, today, spelling = false).map { it.id })
    }

    @Test
    fun aRoundWithNewWordsAsksOlderOnesAgain() {
        val repo = repo()
        val many = (1..30).map { kamus(it) }
        for (word in many.take(8)) repo.answer(word, ar, MEANING, true, Proof.RECALL, today)

        // Nothing old is due today, but the new lesson brings five of the old words with it, first.
        val round = repo.dueCards(many, ar, today).map { it.id }
        assertEquals(StudyRepository.OLD_WORDS, round.count { it <= 8 })
        assertEquals(StudyRepository.SESSION_SIZE, round.size)
        // With nothing new, nothing is asked before its day.
        assertEquals(emptyList<Int>(), repo.dueCards(many.take(8), ar, today).map { it.id })
    }

    @Test
    fun progressSavedByTheFirstFormatIsKept() {
        val old = """[{"id":1,"bahasa":"$ar","box":3,"due":${today + 7}}]"""
        val storage = FakeTextStorage(mapOf(Constants.PREF_STUDY to old))

        val repo = repo(storage)
        val record = repo.progressOf(one, ar, MEANING)!!
        assertEquals(3, record.box)
        assertEquals(0, record.recalls)

        repo.say(today + 7, Proof.RECALL)
        assertEquals(4, repo(storage).progressOf(one, ar, MEANING)?.box)
    }

    @Test
    fun progressIsSavedAndBelongsToOneLanguage() {
        val storage = FakeTextStorage()
        repo(storage).say(today, Proof.RECALL)

        val reopened = repo(storage)
        assertEquals(1, reopened.progressOf(one, ar, MEANING)?.box)
        assertNull(reopened.progressOf(one, Constants.MY, MEANING))
    }
}
