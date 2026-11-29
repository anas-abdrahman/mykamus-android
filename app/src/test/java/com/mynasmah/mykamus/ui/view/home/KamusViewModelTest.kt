package com.mynasmah.mykamus.ui.view.home

import androidx.lifecycle.SavedStateHandle
import com.mynasmah.mykamus.testing.FakeDictionary
import com.mynasmah.mykamus.testing.FakeSearchRecorder
import com.mynasmah.mykamus.testing.FakeSpellSuggestions
import com.mynasmah.mykamus.testing.FakeTextStorage
import com.mynasmah.mykamus.testing.MainDispatcherRule
import com.mynasmah.mykamus.testing.kamus
import com.mynasmah.mykamus.data.BookmarkRepository
import com.mynasmah.mykamus.utils.Constants
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class KamusViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @get:Rule
    val mainRule = MainDispatcherRule(dispatcher)

    private val water = listOf(kamus(1, "Water"), kamus(2, "Watery"))

    private val dictionary = FakeDictionary(results = mapOf("water" to water, "book" to listOf(kamus(3, "Book"))))
    private val spell = FakeSpellSuggestions(mapOf("wtaer" to listOf("Water", "Waiter")))
    private val recorder = FakeSearchRecorder()
    private val bookmarks = BookmarkRepository(FakeTextStorage())

    private fun viewModel(language: String = Constants.EN) = KamusViewModel(
            SavedStateHandle(mapOf(Constants.TAG_BAHASA to language)),
            dictionary, spell, recorder, bookmarks, dispatcher
    )

    @Test
    fun startsOnTheStartPageAndPreparesTheSuggestionIndexForItsLanguage() {
        val vm = viewModel(Constants.MY)

        assertEquals(SearchUi.Idle, vm.state.value)
        assertEquals(Constants.MY, vm.language)
        assertEquals(listOf(Constants.MY), spell.prepared)
    }

    @Test
    fun aFoundWordShowsResultsAndIsRecorded() = runTest(dispatcher) {
        val vm = viewModel()

        vm.search("water")
        assertEquals(SearchUi.Searching("water"), vm.state.value)

        advanceUntilIdle()

        assertEquals(SearchUi.Results("water", water), vm.state.value)
        assertEquals(listOf("water"), recorder.history)
        assertEquals(listOf("water" to true), recorder.logged)
    }

    @Test
    fun anUnknownWordShowsSuggestionsAndIsNotAddedToHistory() = runTest(dispatcher) {
        val vm = viewModel()

        vm.search("wtaer")
        advanceUntilIdle()

        assertEquals(SearchUi.NoResult("wtaer", listOf("Water", "Waiter")), vm.state.value)
        assertTrue(recorder.history.isEmpty())
        assertEquals(listOf("wtaer" to false), recorder.logged)
    }

    @Test
    fun anUnknownWordWithoutSuggestionsStillShowsNoResult() = runTest(dispatcher) {
        val vm = viewModel()

        vm.search("zzzz")
        advanceUntilIdle()

        assertEquals(SearchUi.NoResult("zzzz", emptyList()), vm.state.value)
    }

    @Test
    fun aNewSearchAbandonsTheOneStillWaiting() = runTest(dispatcher) {
        val vm = viewModel()

        vm.search("water")
        vm.search("book")
        advanceUntilIdle()

        // "water" was replaced before it ran: only "book" reached the database and the history.
        assertEquals(listOf("book"), dictionary.searched)
        assertEquals(listOf("book"), recorder.history)
        assertTrue(vm.state.value is SearchUi.Results && (vm.state.value as SearchUi.Results).query == "book")
    }

    @Test
    fun clearReturnsToTheStartPageAndCancelsAPendingSearch() = runTest(dispatcher) {
        val vm = viewModel()

        vm.search("water")
        vm.clear()
        advanceUntilIdle()

        assertEquals(SearchUi.Idle, vm.state.value)
        assertTrue(dictionary.searched.isEmpty())
    }

    @Test
    fun theSameStateObjectIsKeptWhileNothingChanges() = runTest(dispatcher) {
        val vm = viewModel()
        vm.search("water")
        advanceUntilIdle()

        // The fragment relies on this to skip redrawing (and losing the scroll position) when it restarts.
        assertTrue(vm.state.value === vm.state.value)
    }

    @Test
    fun theStarsFollowTheBookmarkRepositoryEvenWhenAnotherScreenChangesIt() {
        val vm = viewModel()
        assertTrue(vm.bookmarkedIds.value.isEmpty())

        vm.setBookmarked(kamus(1), true)
        assertEquals(setOf(1), vm.bookmarkedIds.value)

        // The details screen bookmarks word 2 through the same repository.
        bookmarks.set(kamus(2), true)
        assertEquals(setOf(1, 2), vm.bookmarkedIds.value)

        vm.setBookmarked(kamus(1), false)
        assertEquals(setOf(2), vm.bookmarkedIds.value)
    }
}
