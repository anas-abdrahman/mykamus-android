package com.mynasmah.mykamus.ui.view.home

import com.mynasmah.mykamus.data.recovery.FailureCause
import com.mynasmah.mykamus.data.recovery.FailureKind
import com.mynasmah.mykamus.data.recovery.ReplaceFailure
import com.mynasmah.mykamus.testing.FakeDictionary
import com.mynasmah.mykamus.testing.MainDispatcherRule
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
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
import kotlin.coroutines.CoroutineContext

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
    fun anAppUpdateCopiesTheNewDictionaryQuietlyWithoutTheIntro() = runTest(dispatcher) {
        // the corrected dictionary has another file name: the old one is on the device, the new one is not
        val dictionary = FakeDictionary(exists = false).apply { earlierVersion = true }
        val vm = HomeViewModel(dictionary, dispatcher)

        assertFalse("not a first run: no intro", vm.consumeIntro())

        advanceUntilIdle()
        assertEquals("but the new file is copied", 1, dictionary.copies)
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

    @Test
    fun aFailedFirstRunCopyIsReportedWithItsCauseAndNothingPretendsItWorked() = runTest(dispatcher) {
        val dictionary = FakeDictionary(exists = false)
        dictionary.copyFailure = ReplaceFailure(FailureCause.STORAGE_FULL, 28, "ENOSPC")
        val vm = HomeViewModel(dictionary, dispatcher)

        advanceUntilIdle()

        assertEquals(FailureKind.STORAGE_FULL, vm.installFailure.value)
        assertFalse("the dictionary is still not there", dictionary.exists)
    }

    @Test
    fun anUnknownCopyFailureIsReportedAsUnknown() = runTest(dispatcher) {
        val dictionary = FakeDictionary(exists = false, copyFails = true)
        val vm = HomeViewModel(dictionary, dispatcher)

        advanceUntilIdle()

        assertEquals(FailureKind.UNKNOWN, vm.installFailure.value)
    }

    @Test
    fun retryRunsTheCopyAgainAndClearsTheFailureWhenItWorks() = runTest(dispatcher) {
        val dictionary = FakeDictionary(exists = false)
        dictionary.copyFailure = ReplaceFailure(FailureCause.PERMISSION, 13, "EACCES")
        val vm = HomeViewModel(dictionary, dispatcher)
        advanceUntilIdle()
        assertEquals(FailureKind.PERMISSION, vm.installFailure.value)

        dictionary.copyFailure = null
        vm.retryInstall()
        advanceUntilIdle()

        assertEquals(2, dictionary.copies)
        assertEquals(null, vm.installFailure.value)
        assertTrue(dictionary.exists)
    }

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
        // Typing shows nothing yet: no spinner for every keystroke.
        assertTrue(seen.isEmpty())

        advanceTimeBy(HomeViewModel.SUGGEST_DEBOUNCE_MS - 1)
        runCurrent()
        assertTrue(dictionary.suggested.isEmpty())

        advanceTimeBy(1)
        runCurrent()

        assertEquals(listOf("wat"), dictionary.suggested)
        assertEquals(listOf("water", "watch"), (seen.last() as SuggestionsUi.Loaded).items.map { it.suggestion })
        // A lookup that answers at once never shows the spinner.
        assertTrue(seen.none { it is SuggestionsUi.Loading })
    }

    @Test
    fun aLookupThatIsSlowShowsTheSpinnerAfterTheThresholdAndThenTheAnswer() = runTest(dispatcher) {
        val dictionary = FakeDictionary(suggestions = mapOf("wat" to listOf("water")))
        // a database that needs twice the threshold before it answers (in the test's own, virtual time)
        val slowDatabase = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                backgroundScope.launch(dispatcher) {
                    delay(HomeViewModel.LOADING_AFTER_MS * 2)
                    block.run()
                }
            }
        }
        val vm = HomeViewModel(dictionary, slowDatabase)
        val seen = collectSuggestions(vm)

        vm.onQueryChanged("wat", "english")
        runCurrent()
        advanceTimeBy(HomeViewModel.SUGGEST_DEBOUNCE_MS)
        runCurrent()
        assertTrue("nothing is shown while the lookup is still within the threshold", seen.isEmpty())

        advanceTimeBy(HomeViewModel.LOADING_AFTER_MS)
        runCurrent()
        assertEquals(listOf<SuggestionsUi>(SuggestionsUi.Loading), seen)

        advanceTimeBy(HomeViewModel.LOADING_AFTER_MS + 1)
        runCurrent()
        assertEquals(2, seen.size)
        assertEquals(listOf("water"), (seen.last() as SuggestionsUi.Loaded).items.map { it.suggestion })
    }

    @Test
    fun typingWhileASlowLookupIsRunningNeverShowsTheStaleAnswer() = runTest(dispatcher) {
        val dictionary = FakeDictionary(suggestions = mapOf("wat" to listOf("water"), "watc" to listOf("watch")))
        val slowDatabase = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                backgroundScope.launch(dispatcher) {
                    delay(HomeViewModel.LOADING_AFTER_MS * 2)
                    block.run()
                }
            }
        }
        val vm = HomeViewModel(dictionary, slowDatabase)
        val seen = collectSuggestions(vm)

        vm.onQueryChanged("wat", "english")
        runCurrent()
        advanceTimeBy(HomeViewModel.SUGGEST_DEBOUNCE_MS + HomeViewModel.LOADING_AFTER_MS)
        runCurrent()
        vm.onQueryChanged("watc", "english")          // typed while "wat" is still being looked up
        runCurrent()
        advanceTimeBy(HomeViewModel.SUGGEST_DEBOUNCE_MS + HomeViewModel.LOADING_AFTER_MS * 3)
        runCurrent()

        val answers = seen.filterIsInstance<SuggestionsUi.Loaded>()
        assertEquals(1, answers.size)
        assertEquals(listOf("watch"), answers.single().items.map { it.suggestion })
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
