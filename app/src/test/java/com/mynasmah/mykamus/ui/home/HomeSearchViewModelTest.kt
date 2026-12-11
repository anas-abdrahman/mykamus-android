package com.mynasmah.mykamus.ui.home

import androidx.lifecycle.SavedStateHandle
import com.mynasmah.mykamus.data.BookmarkRepository
import com.mynasmah.mykamus.testing.FakeDictionary
import com.mynasmah.mykamus.testing.FakeSearchRecorder
import com.mynasmah.mykamus.testing.FakeSpellSuggestions
import com.mynasmah.mykamus.testing.FakeTextStorage
import com.mynasmah.mykamus.testing.MainDispatcherRule
import com.mynasmah.mykamus.testing.kamus
import com.mynasmah.mykamus.ui.view.home.SearchUi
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
class HomeSearchViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @get:Rule
    val mainRule = MainDispatcherRule(dispatcher)

    private val water = listOf(kamus(1, "Water"), kamus(2, "Watery"))
    private val dictionary = FakeDictionary(results = mapOf("water" to water, "buku" to listOf(kamus(3, "Book"))))
    private val spell = FakeSpellSuggestions(mapOf("wtaer" to listOf("Water")))
    private val recorder = FakeSearchRecorder()
    private val bookmarks = BookmarkRepository(FakeTextStorage())

    private fun viewModel(language: String = Constants.EN) = HomeSearchViewModel(
        SavedStateHandle(mapOf(Constants.EXTRA_BAHASA to language)), dictionary, spell, recorder, bookmarks, dispatcher,
    )

    @Test
    fun startsIdleAndPreparesTheSuggestionIndexOfAllThreeLanguages() {
        val vm = viewModel()

        assertEquals(SearchUi.Idle, vm.state.value)
        assertEquals(setOf(Constants.AR, Constants.MY, Constants.EN), spell.prepared.toSet())
    }

    @Test
    fun aFoundWordShowsResultsAndIsRecorded() = runTest(dispatcher) {
        val vm = viewModel()

        vm.search(" water ")
        advanceUntilIdle()

        assertEquals(SearchUi.Results("water", water), vm.state.value)
        assertEquals("water", vm.query.value)
        assertEquals(listOf("water"), recorder.history)
    }

    @Test
    fun aBlankSearchDoesNothing() = runTest(dispatcher) {
        val vm = viewModel()

        vm.search("   ")
        advanceUntilIdle()

        assertEquals(SearchUi.Idle, vm.state.value)
        assertTrue(recorder.history.isEmpty())
    }

    @Test
    fun eachLanguageKeepsItsOwnLastSearch() = runTest(dispatcher) {
        val vm = viewModel(Constants.EN)
        vm.search("water")
        advanceUntilIdle()

        vm.selectLanguage(Constants.MY)
        assertEquals(SearchUi.Idle, vm.state.value)
        assertEquals("", vm.query.value)

        vm.selectLanguage(Constants.EN)
        assertEquals(SearchUi.Results("water", water), vm.state.value)
        assertEquals("water", vm.query.value)
    }

    @Test
    fun searchingAnotherLanguageSwitchesToIt() = runTest(dispatcher) {
        val vm = viewModel(Constants.EN)

        vm.search("buku", Constants.MY)
        advanceUntilIdle()

        assertEquals(Constants.MY, vm.language.value)
        assertEquals(SearchUi.Results("buku", listOf(kamus(3, "Book"))), vm.state.value)
    }

    @Test
    fun clearGoesBackToTheStartPageWithAnEmptyField() = runTest(dispatcher) {
        val vm = viewModel()
        vm.search("water")
        advanceUntilIdle()

        vm.clear()

        assertEquals(SearchUi.Idle, vm.state.value)
        assertEquals("", vm.query.value)
    }

    @Test
    fun anUnknownWordShowsSuggestionsAndIsNotAddedToHistory() = runTest(dispatcher) {
        val vm = viewModel()

        vm.search("wtaer")
        advanceUntilIdle()

        assertEquals(SearchUi.NoResult("wtaer", listOf("Water")), vm.state.value)
        assertTrue(recorder.history.isEmpty())
    }
}
