package com.mynasmah.mykamus.ui.view.home

import com.mynasmah.mykamus.testing.FakeDictionary
import com.mynasmah.mykamus.testing.MainDispatcherRule
import com.mynasmah.mykamus.testing.kamus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DiscoverViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @get:Rule
    val mainRule = MainDispatcherRule(dispatcher)

    private val day = 86_400_000L
    private val noon = 1_780_000_000_000L - 1_780_000_000_000L % day + day / 2

    // ---------------------------------------------------------- the entry of the day

    @Test
    fun theSeedIsTheSameAllDayAndAnotherTomorrow() {
        val morning = DiscoverViewModel.dailySeed(noon - 5 * 3_600_000L, zoneOffsetMillis = 0)
        val evening = DiscoverViewModel.dailySeed(noon + 5 * 3_600_000L, zoneOffsetMillis = 0)
        val tomorrow = DiscoverViewModel.dailySeed(noon + day, zoneOffsetMillis = 0)

        assertEquals(morning, evening)
        assertNotEquals(morning, tomorrow)
    }

    @Test
    fun theDayChangesAtLocalMidnightNotAtUtcMidnight() {
        val justBeforeLocalMidnight = DiscoverViewModel.dailySeed(noon + 3 * 3_600_000L + 59 * 60_000L, zoneOffsetMillis = 8 * 3_600_000)
        val justAfterLocalMidnight = DiscoverViewModel.dailySeed(noon + 4 * 3_600_000L + 1 * 60_000L, zoneOffsetMillis = 8 * 3_600_000)
        val sameInstantInUtc = DiscoverViewModel.dailySeed(noon + 4 * 3_600_000L + 1 * 60_000L, zoneOffsetMillis = 0)

        assertNotEquals("after local midnight it is the next day", justBeforeLocalMidnight, justAfterLocalMidnight)
        assertNotEquals(justAfterLocalMidnight, sameInstantInUtc)
    }

    @Test
    fun theSeedIsAlwaysAUsableNonNegativeNumber() {
        for (offset in listOf(0L, 1L, 20_000L, 1_000_000L, -5L)) {
            val seed = DiscoverViewModel.dailySeed(offset * day, zoneOffsetMillis = 0)
            assertTrue("seed $seed", seed in 0 until Int.MAX_VALUE.toLong())
        }
    }

    @Test
    fun theEntryOfTheDayIsReadFromTheDictionaryOnce() = runTest(dispatcher) {
        val dictionary = FakeDictionary().apply { discovered = kamus(5, "Water") }
        val vm = DiscoverViewModel(dictionary, dispatcher)

        advanceUntilIdle()

        assertEquals(5, vm.entry.value?.id)
        assertEquals(1, dictionary.discoverSeeds.size)
    }

    // ------------------------------------------------------------------- first run

    @Test
    fun onTheFirstRunItWaitsForTheDictionaryToBeCopiedAndThenShowsAnEntry() = runTest(dispatcher) {
        val dictionary = FakeDictionary(exists = false).apply { discovered = kamus(9, "Book") }
        val vm = DiscoverViewModel(dictionary, dispatcher)

        advanceTimeBy(DiscoverViewModel.WAIT_MS * 4)
        runCurrent()
        assertNull(vm.entry.value)
        assertTrue("it does not read a dictionary that is not there", dictionary.discoverSeeds.isEmpty())

        dictionary.exists = true
        advanceUntilIdle()

        assertEquals(9, vm.entry.value?.id)
    }

    @Test
    fun aDictionaryThatNeverArrivesGivesNoEntryAndNoQuery() = runTest(dispatcher) {
        val dictionary = FakeDictionary(exists = false).apply { discovered = kamus(9, "Book") }
        val vm = DiscoverViewModel(dictionary, dispatcher)

        advanceUntilIdle()

        assertNull(vm.entry.value)
        assertTrue(dictionary.discoverSeeds.isEmpty())
    }

    @Test
    fun aDictionaryWithNothingToGiveShowsNothingInsteadOfInventingAnEntry() = runTest(dispatcher) {
        val dictionary = FakeDictionary().apply { discovered = null }
        val vm = DiscoverViewModel(dictionary, dispatcher)

        advanceUntilIdle()

        assertNull(vm.entry.value)
    }

    // ----------------------------------------------------------------------- another

    @Test
    fun anotherReplacesTheEntryWithADifferentSeed() = runTest(dispatcher) {
        val dictionary = FakeDictionary().apply { discovered = kamus(1, "One") }
        val vm = DiscoverViewModel(dictionary, dispatcher)
        advanceUntilIdle()

        dictionary.discovered = kamus(2, "Two")
        vm.another()
        advanceUntilIdle()

        assertEquals(2, vm.entry.value?.id)
        assertEquals(2, dictionary.discoverSeeds.size)
        assertNotEquals(dictionary.discoverSeeds[0], dictionary.discoverSeeds[1])
    }

    @Test
    fun anotherKeepsTheEntryOnShowWhenTheDictionaryHasNothingToGive() = runTest(dispatcher) {
        val dictionary = FakeDictionary().apply { discovered = kamus(1, "One") }
        val vm = DiscoverViewModel(dictionary, dispatcher)
        advanceUntilIdle()

        dictionary.discovered = null
        vm.another()
        advanceUntilIdle()

        assertEquals(1, vm.entry.value?.id)
    }

    @Test
    fun anotherDoesNotGiveTheWordThatIsAlreadyThere() = runTest(dispatcher) {
        val dictionary = FakeDictionary().apply { discovered = kamus(1, "One") }
        val vm = DiscoverViewModel(dictionary, dispatcher)
        advanceUntilIdle()

        // the draw lands on the same entry again: it asks the next one
        vm.another()
        advanceUntilIdle()

        assertEquals("a second draw was made when the first gave the same word", 3, dictionary.discoverSeeds.size)
        assertEquals(dictionary.discoverSeeds[1] + 1, dictionary.discoverSeeds[2])
    }
}
