package com.mynasmah.mykamus.ui.view.activity

import androidx.lifecycle.SavedStateHandle
import com.mynasmah.mykamus.data.BookmarkRepository
import com.mynasmah.mykamus.data.HistoryRepository
import com.mynasmah.mykamus.testing.FakeTextStorage
import com.mynasmah.mykamus.testing.MainDispatcherRule
import com.mynasmah.mykamus.testing.kamus
import com.mynasmah.mykamus.utils.Constants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The view models of the bookmarks, history and details screens. */
class SavedScreensViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val bookmarks = BookmarkRepository(FakeTextStorage())
    private val history = HistoryRepository(FakeTextStorage())

    // --- bookmarks screen

    @Test
    fun bookmarksAreListedNewestFirst() {
        val vm = BookmarksViewModel(bookmarks)

        vm.setBookmarked(kamus(1), true)
        vm.setBookmarked(kamus(2), true)

        assertEquals(listOf(2, 1), vm.bookmarks.value.map { it.id })
    }

    @Test
    fun removingABookmarkCanBeUndoneInPlace() {
        val vm = BookmarksViewModel(bookmarks)
        listOf(1, 2, 3).forEach { vm.setBookmarked(kamus(it), true) }

        val before = vm.remove(kamus(2))

        assertEquals(listOf(3, 1), vm.bookmarks.value.map { it.id })

        vm.undo(checkNotNull(before))

        assertEquals(listOf(3, 2, 1), vm.bookmarks.value.map { it.id })
    }

    @Test
    fun removingAWordThatIsNotBookmarkedDoesNothing() {
        val vm = BookmarksViewModel(bookmarks)
        vm.setBookmarked(kamus(1), true)

        assertNull(vm.remove(kamus(9)))
        assertEquals(1, vm.bookmarks.value.size)
    }

    // --- history screen

    @Test
    fun historyIsListedMostRecentFirst() {
        val vm = HistoryViewModel(history)

        history.record("one", Constants.EN)
        history.record("two", Constants.EN)

        assertEquals(listOf("two", "one"), vm.history.value.map { it.text })
    }

    @Test
    fun removingOneEntryCanBeUndone() {
        val vm = HistoryViewModel(history)
        history.record("one", Constants.EN)
        history.record("two", Constants.EN)

        val before = vm.remove(vm.history.value.first())

        assertEquals(listOf("one"), vm.history.value.map { it.text })

        vm.undo(before)

        assertEquals(listOf("two", "one"), vm.history.value.map { it.text })
    }

    @Test
    fun clearingTheHistoryCanBeUndone() {
        val vm = HistoryViewModel(history)
        history.record("one", Constants.EN)
        history.record("two", Constants.EN)

        val before = vm.clear()

        assertTrue(vm.history.value.isEmpty())

        vm.undo(before)

        assertEquals(2, vm.history.value.size)
    }

    // --- details screen

    private fun details(id: Int = 7) = DetailsViewModel(
            SavedStateHandle(mapOf(
                    Constants.EXTRA_BAHASA to Constants.EN,
                    Constants.EXTRA_ERTI_0 to id,
                    Constants.EXTRA_ERTI_1 to "ماء",
                    Constants.EXTRA_ERTI_2 to " -- ",
                    Constants.EXTRA_ERTI_3 to "Air",
                    Constants.EXTRA_ERTI_4 to "Water"
            )),
            bookmarks
    )

    @Test
    fun theWordComesFromTheIntentExtras() {
        val vm = details()

        assertEquals(Constants.EN, vm.language)
        assertEquals(7, vm.kamus.id)
        assertEquals("ماء", vm.kamus.arab_1)
        assertEquals("Air", vm.kamus.melayu)
        assertEquals("Water", vm.kamus.english)
    }

    @Test
    fun theStarShowsWhetherTheWordIsBookmarkedAndFollowsOtherScreens() {
        bookmarks.set(kamus(7), true)
        val vm = details()
        assertTrue(vm.isBookmarked.value)

        // Un-starred from the bookmarks screen while the details screen is open.
        bookmarks.set(kamus(7), false)
        assertFalse(vm.isBookmarked.value)
    }

    @Test
    fun theStarBookmarksAndUnbookmarksTheWord() {
        val vm = details()

        assertTrue(vm.setBookmarked(true))
        assertTrue(bookmarks.isBookmarked(kamus(7)))

        assertFalse(vm.setBookmarked(false))
        assertFalse(bookmarks.isBookmarked(kamus(7)))
    }

    @Test
    fun theFontSizeStaysBetweenTheLimitsAndIsKeptInTheSavedState() {
        val handle = SavedStateHandle(mapOf(Constants.EXTRA_ERTI_0 to 1))
        val vm = DetailsViewModel(handle, bookmarks)
        assertEquals(DetailsViewModel.DEFAULT_FONT_SIZE, vm.fontSize.value, 0f)

        repeat(20) { vm.biggerFont() }
        assertEquals(DetailsViewModel.MAX_FONT_SIZE, vm.fontSize.value, 0f)

        repeat(20) { vm.smallerFont() }
        assertEquals(DetailsViewModel.MIN_FONT_SIZE, vm.fontSize.value, 0f)

        // A recreated activity gets the same handle back, so the size is not lost on rotation.
        vm.biggerFont()
        assertEquals(DetailsViewModel.MIN_FONT_SIZE + 1f, DetailsViewModel(handle, bookmarks).fontSize.value, 0f)
    }
}
