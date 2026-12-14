package com.mynasmah.mykamus.ui.view.home

import com.mynasmah.mykamus.testing.FakeDictionary
import com.mynasmah.mykamus.testing.FakeTextStorage
import com.mynasmah.mykamus.testing.MainDispatcherRule
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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

    private fun viewModel(dictionary: FakeDictionary, io: CoroutineDispatcher, storage: FakeTextStorage = FakeTextStorage()) =
            HomeViewModel(dictionary, storage, io)

    @Test
    fun theFirstRunShowsTheIntroOnce() = runTest(dispatcher) {
        val storage = FakeTextStorage()
        val vm = viewModel(FakeDictionary(), dispatcher, storage)

        // The screen being recreated (a rotation) asks again: it must not get a second intro.
        assertTrue(vm.consumeIntro())
        assertFalse(vm.consumeIntro())

        // and the next start does not show it again, although nothing was downloaded
        assertFalse(viewModel(FakeDictionary(), dispatcher, storage).consumeIntro())
    }

    @Test
    fun anUpdateOfTheAppThatHadTheDictionaryShowsNoIntro() = runTest(dispatcher) {
        val vm = viewModel(FakeDictionary().apply { offline = true }, dispatcher)

        assertFalse(vm.consumeIntro())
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
        val vm = viewModel(dictionary, dispatcher)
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
        val vm = viewModel(dictionary, slowDatabase)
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
        val vm = viewModel(dictionary, slowDatabase)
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
        val vm = viewModel(dictionary, dispatcher)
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
        val vm = viewModel(dictionary, dispatcher)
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
        val vm = viewModel(dictionary, dispatcher)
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
        val vm = viewModel(dictionary, dispatcher)
        val seen = collectSuggestions(vm)

        vm.onQueryChanged("", "english")
        runCurrent()

        assertEquals(listOf<SuggestionsUi>(SuggestionsUi.Cleared), seen)
        assertTrue(dictionary.suggested.isEmpty())
    }
}

private typealias TestScope2 = kotlinx.coroutines.test.TestScope
