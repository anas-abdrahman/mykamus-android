package com.mynasmah.mykamus.ui.view.home

import com.mynasmah.mykamus.testing.FakeDictionary
import com.mynasmah.mykamus.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @get:Rule
    val mainRule = MainDispatcherRule(dispatcher)

    // ---------------------------------------------------------------- first run

    @Test
    fun theFirstRunShowsTheIntroOnceAndCopiesTheDictionaryOnce() = runTest(dispatcher) {
        val dictionary = FakeDictionary(exists = false)
        val vm = HomeViewModel(dictionary, dispatcher)

        // The screen being recreated (a rotation) asks again: it must not get a second intro.
        assertTrue(vm.consumeIntro())
        assertFalse(vm.consumeIntro())

        advanceUntilIdle()
        assertEquals(1, dictionary.copies)
    }

    @Test
    fun laterRunsNeitherShowTheIntroNorCopyAnything() = runTest(dispatcher) {
        val dictionary = FakeDictionary(exists = true)
        val vm = HomeViewModel(dictionary, dispatcher)

        assertFalse(vm.consumeIntro())

        advanceUntilIdle()
        assertEquals(0, dictionary.copies)
    }

    @Test
    fun aFailedCopyDoesNotCrashTheScreen() = runTest(dispatcher) {
        val dictionary = FakeDictionary(exists = false, copyFails = true)
        HomeViewModel(dictionary, dispatcher)

        advanceUntilIdle()

        assertEquals(1, dictionary.copies)
    }

    // ------------------------------------------------------------- autocomplete

    private fun TestScope2.collectSuggestions(vm: HomeViewModel): MutableList<SuggestionsUi> {
        val seen = mutableListOf<SuggestionsUi>()
        backgroundScope.launch { vm.suggestions.toList(seen) }
        runCurrent()
        return seen
    }

    @Test
    fun suggestionsWaitForAPauseInTypingBeforeQueryingTheDatabase() = runTest(dispatcher) {
        val dictionary = FakeDictionary(suggestions = mapOf("wat" to listOf("water", "watch")))
        val vm = HomeViewModel(dictionary, dispatcher)
        val seen = collectSuggestions(vm)

        vm.onQueryChanged("wat", "english")
        runCurrent()
        assertEquals(listOf<SuggestionsUi>(SuggestionsUi.Loading), seen)

        advanceTimeBy(HomeViewModel.SUGGEST_DEBOUNCE_MS - 1)
        runCurrent()
        assertTrue(dictionary.suggested.isEmpty())

        advanceTimeBy(1)
        runCurrent()

        assertEquals(listOf("wat"), dictionary.suggested)
        assertEquals(listOf("water", "watch"), (seen.last() as SuggestionsUi.Loaded).items.map { it.suggestion })
    }

    @Test
    fun typingAgainAbandonsThePendingLookup() = runTest(dispatcher) {
        val dictionary = FakeDictionary()
        val vm = HomeViewModel(dictionary, dispatcher)
        collectSuggestions(vm)

        vm.onQueryChanged("w", "english")
        runCurrent()
        advanceTimeBy(100)
        vm.onQueryChanged("wa", "english")
        runCurrent()
        advanceTimeBy(HomeViewModel.SUGGEST_DEBOUNCE_MS)
        runCurrent()

        // Only the text the user paused on was ever looked up.
        assertEquals(listOf("wa"), dictionary.suggested)
    }

    @Test
    fun submittingASearchDropsTheLookupStillWaitingForThePause() = runTest(dispatcher) {
        val dictionary = FakeDictionary(suggestions = mapOf("wat" to listOf("water")))
        val vm = HomeViewModel(dictionary, dispatcher)
        val seen = collectSuggestions(vm)

        vm.onQueryChanged("wat", "english")
        runCurrent()
        advanceTimeBy(100)             // search is pressed before the pause in typing is over
        vm.onSearchSubmitted("english")
        runCurrent()
        advanceTimeBy(HomeViewModel.SUGGEST_DEBOUNCE_MS * 2)
        runCurrent()

        assertTrue("the abandoned text was still looked up", dictionary.suggested.isEmpty())
        assertEquals(SuggestionsUi.Cleared, seen.last())
        assertTrue(seen.none { it is SuggestionsUi.Loaded })
    }

    @Test
    fun typingAfterASubmittedSearchStartsSuggestionsAgain() = runTest(dispatcher) {
        val dictionary = FakeDictionary(suggestions = mapOf("boo" to listOf("book")))
        val vm = HomeViewModel(dictionary, dispatcher)
        val seen = collectSuggestions(vm)

        vm.onSearchSubmitted("english")
        runCurrent()
        vm.onQueryChanged("boo", "english")
        runCurrent()
        advanceTimeBy(HomeViewModel.SUGGEST_DEBOUNCE_MS)
        runCurrent()

        assertEquals(listOf("boo"), dictionary.suggested)
        assertEquals(listOf("book"), (seen.last() as SuggestionsUi.Loaded).items.map { it.suggestion })
    }

    @Test
    fun anEmptyQueryClearsTheListAtOnceWithoutTouchingTheDatabase() = runTest(dispatcher) {
        val dictionary = FakeDictionary()
        val vm = HomeViewModel(dictionary, dispatcher)
        val seen = collectSuggestions(vm)

        vm.onQueryChanged("", "english")
        runCurrent()

        assertEquals(listOf<SuggestionsUi>(SuggestionsUi.Cleared), seen)
        assertTrue(dictionary.suggested.isEmpty())
    }
}

private typealias TestScope2 = kotlinx.coroutines.test.TestScope
