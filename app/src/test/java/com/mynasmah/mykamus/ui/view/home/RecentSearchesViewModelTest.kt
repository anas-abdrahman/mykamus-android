package com.mynasmah.mykamus.ui.view.home

import com.mynasmah.mykamus.data.HistoryRepository
import com.mynasmah.mykamus.testing.FakeTextStorage
import com.mynasmah.mykamus.testing.MainDispatcherRule
import com.mynasmah.mykamus.utils.Constants
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecentSearchesViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private suspend fun RecentSearchesViewModel.words(language: String) = recent(language).first().map { it.text }

    @Test
    fun withNoSearchesThereIsNothingToShow() = runTest {
        val vm = RecentSearchesViewModel(HistoryRepository(FakeTextStorage()))

        assertTrue(vm.words(Constants.EN).isEmpty())
    }

    @Test
    fun theNewestSearchIsFirstAndOnlyTheLastFiveAreKept() = runTest {
        val history = HistoryRepository(FakeTextStorage())
        val vm = RecentSearchesViewModel(history)

        for (word in listOf("a", "b", "c", "d", "e", "f", "g")) history.record(word, Constants.EN)

        assertEquals(listOf("g", "f", "e", "d", "c"), vm.words(Constants.EN))
        assertEquals(RecentSearchesViewModel.MAX, vm.recent(Constants.EN).first().size)
    }

    @Test
    fun eachLanguageListsOnlyItsOwnSearches() = runTest {
        val history = HistoryRepository(FakeTextStorage())
        val vm = RecentSearchesViewModel(history)

        history.record("water", Constants.EN)
        history.record("air", Constants.MY)
        history.record("ماء", Constants.AR)
        history.record("book", Constants.EN)

        assertEquals(listOf("book", "water"), vm.words(Constants.EN))
        assertEquals(listOf("air"), vm.words(Constants.MY))
        assertEquals(listOf("ماء"), vm.words(Constants.AR))
    }

    @Test
    fun theLimitOfFiveCountsPerLanguageNotInAll() = runTest {
        val history = HistoryRepository(FakeTextStorage())
        val vm = RecentSearchesViewModel(history)

        for (word in listOf("a", "b", "c", "d", "e")) history.record(word, Constants.EN)
        history.record("x", Constants.MY)
        history.record("y", Constants.MY)

        assertEquals(5, vm.words(Constants.EN).size)
        assertEquals(listOf("y", "x"), vm.words(Constants.MY))
    }

    @Test
    fun searchingAWordAgainMovesItToTheTopWithoutRepeatingIt() = runTest {
        val history = HistoryRepository(FakeTextStorage())
        val vm = RecentSearchesViewModel(history)

        history.record("water", Constants.EN)
        history.record("book", Constants.EN)
        history.record("water", Constants.EN)

        assertEquals(listOf("water", "book"), vm.words(Constants.EN))
    }

    @Test
    fun anEmptySearchNeverShowsUp() = runTest {
        val history = HistoryRepository(FakeTextStorage())
        val vm = RecentSearchesViewModel(history)

        history.record("", Constants.MY)
        history.record("air", Constants.MY)

        assertEquals(listOf("air"), vm.words(Constants.MY))
    }

    @Test
    fun clearingTheHistoryEmptiesTheList() = runTest {
        val history = HistoryRepository(FakeTextStorage())
        val vm = RecentSearchesViewModel(history)
        history.record("water", Constants.EN)

        history.clear()

        assertTrue(vm.words(Constants.EN).isEmpty())
    }

    @Test
    fun theGreetingIsForAUserWhoHasNotSearchedYetInAnyLanguage() = runTest {
        val history = HistoryRepository(FakeTextStorage())
        val vm = RecentSearchesViewModel(history)
        assertTrue(!vm.hasSearched().first())

        history.record("air", Constants.MY)

        assertTrue("a search in one language ends the greeting in all of them", vm.hasSearched().first())
        assertTrue(vm.words(Constants.EN).isEmpty())

        history.clear()
        assertTrue("the history was cleared: it is a new start", !vm.hasSearched().first())
    }
}
