package com.mynasmah.mykamus.data

import com.mynasmah.mykamus.data.model.History
import com.mynasmah.mykamus.testing.FakeTextStorage
import com.mynasmah.mykamus.utils.Constants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryRepositoryTest {

    // Exactly what earlier versions of the app wrote (see KamusPersistenceTest).
    private val legacy = """[{"bahasa":"english","id":5,"text":"water","type":"Offline"}]"""

    private fun HistoryRepository.words() = history.value.map { it.text }

    @Test
    fun historySavedByEarlierVersionsIsLoaded() {
        val repo = HistoryRepository(FakeTextStorage(mapOf(Constants.PREF_HISTORY to legacy)))

        val entry = repo.history.value.single()
        assertEquals("water", entry.text)
        assertEquals("english", entry.bahasa)
        assertEquals("Offline", entry.type)
        assertEquals(5, entry.id)
    }

    @Test
    fun aRecordedSearchIsSavedUnderTheSameKeyAndReadBackByANewRepository() {
        val storage = FakeTextStorage(mapOf(Constants.PREF_HISTORY to legacy))

        HistoryRepository(storage).record("book", Constants.EN)

        assertTrue(storage.values.getValue(Constants.PREF_HISTORY).contains("\"text\":\"book\""))
        assertEquals(listOf("water", "book"), HistoryRepository(storage).words())
    }

    @Test
    fun theMostRecentSearchIsLast() {
        val repo = HistoryRepository(FakeTextStorage())

        repo.record("one", Constants.EN)
        repo.record("two", Constants.EN)

        assertEquals(listOf("one", "two"), repo.words())
    }

    @Test
    fun searchingTheSameWordAgainMovesItToTheEndInsteadOfRepeatingIt() {
        val repo = HistoryRepository(FakeTextStorage())
        repo.record("one", Constants.EN)
        repo.record("two", Constants.EN)

        repo.record("one", Constants.EN)

        assertEquals(listOf("two", "one"), repo.words())
    }

    @Test
    fun theSameWordInAnotherLanguageIsAnotherEntry() {
        val repo = HistoryRepository(FakeTextStorage())

        repo.record("ada", Constants.MY)
        repo.record("ada", Constants.EN)

        assertEquals(listOf(Constants.MY, Constants.EN), repo.history.value.map { it.bahasa })
    }

    @Test
    fun anEntryIsRecordedAsOfflineWithItsLengthAsId() {
        val repo = HistoryRepository(FakeTextStorage())

        repo.record("water", Constants.EN)

        val entry = repo.history.value.single()
        assertEquals(History(5, "water", Constants.OFFLINE, Constants.EN), entry)
    }

    @Test
    fun entriesMissingFieldsAreCompletedSoTheyCanBeDeletedAndEntriesWithoutTextAreDropped() {
        val saved = """[{"text":"old"},{"id":3,"bahasa":"melayu"},{"id":0,"text":"  "}]"""
        val repo = HistoryRepository(FakeTextStorage(mapOf(Constants.PREF_HISTORY to saved)))

        val entry = repo.history.value.single()
        assertEquals("old", entry.text)
        assertEquals(3, entry.id)
        assertEquals(Constants.OFFLINE, entry.type)
        assertEquals(Constants.AR, entry.bahasa)

        repo.remove(entry)
        assertTrue(repo.history.value.isEmpty())
    }

    @Test
    fun removeTakesOutOnlyThatEntry() {
        val repo = HistoryRepository(FakeTextStorage())
        repo.record("one", Constants.EN)
        repo.record("two", Constants.EN)

        repo.remove(repo.history.value.first())

        assertEquals(listOf("two"), repo.words())
    }

    @Test
    fun clearEmptiesTheHistoryAndRestoreBringsItBack() {
        val storage = FakeTextStorage()
        val repo = HistoryRepository(storage)
        repo.record("one", Constants.EN)
        repo.record("two", Constants.EN)
        val before = repo.history.value

        repo.clear()
        assertTrue(repo.history.value.isEmpty())
        assertTrue(HistoryRepository(storage).history.value.isEmpty())

        repo.restore(before)
        assertEquals(listOf("one", "two"), HistoryRepository(storage).words())
    }

    @Test
    fun aSearchOfNothingIsNotRecorded() {
        val storage = FakeTextStorage()
        val repo = HistoryRepository(storage)

        repo.record("", Constants.MY)
        repo.record("   ", Constants.EN)
        repo.record("\t", Constants.AR)

        assertTrue(repo.history.value.isEmpty())
        assertEquals("nothing was written", 0, storage.writes)
    }

    @Test
    fun clearingOneLanguageLeavesTheOthers() {
        val repo = HistoryRepository(FakeTextStorage())
        repo.record("water", Constants.EN)
        repo.record("air", Constants.MY)
        repo.record("book", Constants.EN)

        repo.clear(Constants.EN)

        assertEquals(listOf("air"), repo.words())
    }
}
