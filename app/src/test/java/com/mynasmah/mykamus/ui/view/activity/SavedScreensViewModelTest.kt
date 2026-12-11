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

    private fun bookmarksVm(language: String = Constants.EN) =
            BookmarksViewModel(bookmarks, SavedStateHandle(mapOf(Constants.EXTRA_BAHASA to language)))

    private fun historyVm(language: String = Constants.EN) =
            HistoryViewModel(history, SavedStateHandle(mapOf(Constants.EXTRA_BAHASA to language)))

    // --- bookmarks screen

    @Test
    fun bookmarksAreListedNewestFirst() {
        val vm = bookmarksVm()

        vm.setBookmarked(kamus(1), true)
        vm.setBookmarked(kamus(2), true)

        assertEquals(listOf(2, 1), vm.bookmarks.value.map { it.id })
    }

    @Test
    fun removingABookmarkCanBeUndoneInPlace() {
        val vm = bookmarksVm()
        listOf(1, 2, 3).forEach { vm.setBookmarked(kamus(it), true) }

        val before = vm.remove(kamus(2))

        assertEquals(listOf(3, 1), vm.bookmarks.value.map { it.id })

        vm.undo(checkNotNull(before))

        assertEquals(listOf(3, 2, 1), vm.bookmarks.value.map { it.id })
    }

    @Test
    fun removingAWordThatIsNotBookmarkedDoesNothing() {
        val vm = bookmarksVm()
        vm.setBookmarked(kamus(1), true)

        assertNull(vm.remove(kamus(9)))
        assertEquals(1, vm.bookmarks.value.size)
    }

    // --- searching within the bookmarks

    @Test
    fun theFavoritesSearchMatchesAnyOfTheThreeLanguages() {
        val vm = bookmarksVm()
        vm.setBookmarked(kamus(1).apply { arab_1 = "كِتَابٌ"; melayu = "buku"; english = "book" }, true)
        vm.setBookmarked(kamus(2).apply { arab_1 = "مَاءٌ"; melayu = "air"; english = "water" }, true)

        vm.search("WATER")          // English, other case
        assertEquals(listOf(2), vm.visible.value.map { it.id })

        vm.search("buku")           // Malay
        assertEquals(listOf(1), vm.visible.value.map { it.id })

        vm.search("كتاب")           // Arabic typed without the vowel marks finds the vocalized word
        assertEquals(listOf(1), vm.visible.value.map { it.id })
    }

    @Test
    fun anEmptyOrBlankSearchShowsAllFavoritesAndNothingMatchedIsEmpty() {
        val vm = bookmarksVm()
        vm.setBookmarked(kamus(1).apply { melayu = "buku"; english = "book" }, true)
        vm.setBookmarked(kamus(2).apply { melayu = "air"; english = "water" }, true)

        vm.search("   ")
        assertEquals(listOf(2, 1), vm.visible.value.map { it.id })

        vm.search("zzz")
        assertTrue(vm.visible.value.isEmpty())
        assertEquals("the screen can still tell that favorites exist", 2, vm.bookmarks.value.size)
    }

    @Test
    fun removingAFavoriteWhileSearchingKeepsTheSearch() {
        val vm = bookmarksVm()
        vm.setBookmarked(kamus(1).apply { english = "water well" }, true)
        vm.setBookmarked(kamus(2).apply { english = "water tank" }, true)
        vm.search("water")

        vm.remove(kamus(2))

        assertEquals(listOf(1), vm.visible.value.map { it.id })
    }

    // --- history screen

    @Test
    fun historyIsListedMostRecentFirst() {
        val vm = historyVm()

        history.record("one", Constants.EN)
        history.record("two", Constants.EN)

        assertEquals(listOf("two", "one"), vm.history.value.map { it.text })
    }

    @Test
    fun removingOneEntryCanBeUndone() {
        val vm = historyVm()
        history.record("one", Constants.EN)
        history.record("two", Constants.EN)

        val before = vm.remove(vm.history.value.first())

        assertEquals(listOf("one"), vm.history.value.map { it.text })

        vm.undo(before)

        assertEquals(listOf("two", "one"), vm.history.value.map { it.text })
    }

    @Test
    fun clearingTheHistoryCanBeUndone() {
        val vm = historyVm()
        history.record("one", Constants.EN)
        history.record("two", Constants.EN)

        val before = vm.clear()

        assertTrue(vm.history.value.isEmpty())

        vm.undo(before)

        assertEquals(2, vm.history.value.size)
    }

    // --- one language at a time

    @Test
    fun theFavoritesScreenShowsOnlyTheFavoritesOfItsLanguage() {
        bookmarks.set(kamus(1), Constants.MY, true)
        bookmarks.set(kamus(2), Constants.EN, true)
        bookmarks.set(kamus(3), Constants.AR, true)

        assertEquals(listOf(1), bookmarksVm(Constants.MY).bookmarks.value.map { it.id })
        assertEquals(listOf(2), bookmarksVm(Constants.EN).bookmarks.value.map { it.id })
        assertEquals(listOf(3), bookmarksVm(Constants.AR).bookmarks.value.map { it.id })
    }

    @Test
    fun pickingAnotherLanguageShowsItsFavoritesAndKeepsTheChoiceInTheSavedState() {
        bookmarks.set(kamus(1), Constants.MY, true)
        bookmarks.set(kamus(2), Constants.EN, true)
        val handle = SavedStateHandle(mapOf(Constants.EXTRA_BAHASA to Constants.EN))
        val vm = BookmarksViewModel(bookmarks, handle)

        vm.selectLanguage(Constants.MY)

        assertEquals(Constants.MY, vm.language.value)
        assertEquals(listOf(1), vm.bookmarks.value.map { it.id })
        assertEquals(setOf(1), vm.ids.value)
        // A recreated screen gets the same handle back.
        assertEquals(Constants.MY, BookmarksViewModel(bookmarks, handle).language.value)
    }

    @Test
    fun aStarOnTheFavoritesScreenIsForTheLanguageShownOnly() {
        val vm = bookmarksVm(Constants.MY)

        vm.setBookmarked(kamus(4), true)

        assertTrue(bookmarks.isBookmarked(kamus(4), Constants.MY))
        assertFalse(bookmarks.isBookmarked(kamus(4), Constants.EN))
    }

    @Test
    fun aLanguageThatIsNotOneFallsBackToArabic() {
        val vm = BookmarksViewModel(bookmarks, SavedStateHandle(mapOf(Constants.EXTRA_BAHASA to "favorite")))

        assertEquals(Constants.AR, vm.language.value)
    }

    @Test
    fun theHistoryScreenShowsOnlyTheSearchesOfItsLanguage() {
        history.record("water", Constants.EN)
        history.record("air", Constants.MY)
        history.record("book", Constants.EN)

        assertEquals(listOf("book", "water"), historyVm(Constants.EN).history.value.map { it.text })
        assertEquals(listOf("air"), historyVm(Constants.MY).history.value.map { it.text })
        assertTrue(historyVm(Constants.AR).history.value.isEmpty())
    }

    @Test
    fun clearingTheHistoryClearsTheLanguageShownOnly() {
        history.record("water", Constants.EN)
        history.record("air", Constants.MY)
        val vm = historyVm(Constants.EN)

        val before = vm.clear()

        assertTrue(vm.history.value.isEmpty())
        assertEquals(listOf("air"), historyVm(Constants.MY).history.value.map { it.text })

        vm.undo(before)
        assertEquals(listOf("water"), vm.history.value.map { it.text })
    }

    @Test
    fun theDetailsStarIsForTheLanguageTheWordWasOpenedFrom() {
        bookmarks.set(kamus(7), Constants.MY, true)

        // details() is opened from the English page: starred in Malay is not starred here
        assertFalse(details().isBookmarked.value)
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
        bookmarks.set(kamus(7), Constants.EN, true)
        val vm = details()
        assertTrue(vm.isBookmarked.value)

        // Un-starred from the bookmarks screen while the details screen is open.
        bookmarks.set(kamus(7), Constants.EN, false)
        assertFalse(vm.isBookmarked.value)
    }

    @Test
    fun theStarBookmarksAndUnbookmarksTheWord() {
        val vm = details()

        assertTrue(vm.setBookmarked(true))
        assertTrue(bookmarks.isBookmarked(kamus(7), Constants.EN))

        assertFalse(vm.setBookmarked(false))
        assertFalse(bookmarks.isBookmarked(kamus(7), Constants.EN))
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
