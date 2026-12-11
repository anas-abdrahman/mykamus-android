package com.mynasmah.mykamus.data

import com.mynasmah.mykamus.testing.FakeTextStorage
import com.mynasmah.mykamus.testing.kamus
import com.mynasmah.mykamus.utils.Constants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkRepositoryTest {

    // Exactly what earlier versions of the app wrote (see KamusPersistenceTest): no language.
    private val legacy = """[{"arab_0":"ماء","arab_1":"ماء","arab_2":" -- ","english":"Water","id":42,"melayu":"Air"}]"""

    private fun BookmarkRepository.idsOf(language: String) = ids.value[language].orEmpty()
    private fun BookmarkRepository.of(language: String) = bookmarks.value.filter { it.bahasa == language }.map { it.id }

    @Test
    fun startsEmptyWhenNothingWasSaved() {
        val repo = BookmarkRepository(FakeTextStorage())

        assertTrue(repo.bookmarks.value.isEmpty())
        assertTrue(repo.ids.value.values.all { it.isEmpty() })
    }

    @Test
    fun aFavoriteBelongsToOneLanguage() {
        val repo = BookmarkRepository(FakeTextStorage())

        repo.set(kamus(5, "Book"), Constants.MY, true)

        assertTrue(repo.isBookmarked(kamus(5), Constants.MY))
        assertFalse("starred in Malay, not in English", repo.isBookmarked(kamus(5), Constants.EN))
        assertFalse(repo.isBookmarked(kamus(5), Constants.AR))
        assertEquals(setOf(5), repo.idsOf(Constants.MY))
        assertTrue(repo.idsOf(Constants.EN).isEmpty())
    }

    @Test
    fun theSameWordCanBeAFavoriteInTwoLanguagesAndRemovedFromOneOnly() {
        val repo = BookmarkRepository(FakeTextStorage())
        repo.set(kamus(5), Constants.MY, true)
        repo.set(kamus(5), Constants.EN, true)

        repo.set(kamus(5), Constants.MY, false)

        assertFalse(repo.isBookmarked(kamus(5), Constants.MY))
        assertTrue(repo.isBookmarked(kamus(5), Constants.EN))
        assertEquals(listOf(Constants.EN), repo.bookmarks.value.map { it.bahasa })
    }

    @Test
    fun favoritesSavedByEarlierVersionsAreLoadedInEveryLanguageSoNoneIsLost() {
        val repo = BookmarkRepository(FakeTextStorage(mapOf(Constants.PREF_FAVORITES to legacy)))

        for (language in listOf(Constants.AR, Constants.MY, Constants.EN)) {
            assertEquals(listOf(42), repo.of(language))
            assertTrue(repo.isBookmarked(kamus(42), language))
        }
        assertEquals("Water", repo.bookmarks.value.first().english)
        assertEquals(3, repo.bookmarks.value.size)
    }

    @Test
    fun anOldFavoriteCanBeRemovedFromOneLanguageWithoutLosingTheOthers() {
        val repo = BookmarkRepository(FakeTextStorage(mapOf(Constants.PREF_FAVORITES to legacy)))

        repo.set(kamus(42), Constants.MY, false)

        assertFalse(repo.isBookmarked(kamus(42), Constants.MY))
        assertTrue(repo.isBookmarked(kamus(42), Constants.AR))
        assertTrue(repo.isBookmarked(kamus(42), Constants.EN))
    }

    @Test
    fun anAddedBookmarkIsSavedUnderTheSameKeyWithItsLanguageAndReadBackByANewRepository() {
        val storage = FakeTextStorage(mapOf(Constants.PREF_FAVORITES to legacy))

        BookmarkRepository(storage).set(kamus(7, "Book"), Constants.EN, true)

        val saved = storage.values.getValue(Constants.PREF_FAVORITES)
        assertTrue(saved.contains("\"english\":\"Book\""))
        assertTrue(saved.contains("\"bahasa\":\"english\""))
        assertEquals(listOf(42, 7), BookmarkRepository(storage).of(Constants.EN))
        // the old favorite stays a favorite of the three languages once the list has been saved
        assertEquals(listOf(42), BookmarkRepository(storage).of(Constants.MY))
    }

    @Test
    fun theNewestBookmarkIsLast() {
        val repo = BookmarkRepository(FakeTextStorage())

        repo.set(kamus(1), Constants.EN, true)
        repo.set(kamus(2), Constants.EN, true)

        assertEquals(listOf(1, 2), repo.of(Constants.EN))
    }

    @Test
    fun doingWhatIsAlreadyTheCaseChangesNothingAndDoesNotWrite() {
        val storage = FakeTextStorage()
        val repo = BookmarkRepository(storage)

        repo.set(kamus(1), Constants.EN, true)
        repo.set(kamus(1), Constants.EN, true)
        repo.set(kamus(2), Constants.EN, false)
        repo.set(kamus(1), Constants.MY, false)

        assertEquals(1, repo.bookmarks.value.size)
        assertEquals(1, storage.writes)
    }

    @Test
    fun removingABookmarkTakesItOutOfBothViews() {
        val repo = BookmarkRepository(FakeTextStorage())
        repo.set(kamus(1), Constants.EN, true)
        repo.set(kamus(2), Constants.EN, true)

        repo.set(kamus(1), Constants.EN, false)

        assertEquals(listOf(2), repo.of(Constants.EN))
        assertEquals(setOf(2), repo.idsOf(Constants.EN))
        assertFalse(repo.isBookmarked(kamus(1), Constants.EN))
    }

    @Test
    fun wordsAreToldApartByIdAndLanguage() {
        val repo = BookmarkRepository(FakeTextStorage())
        repo.set(kamus(5, "Book"), Constants.EN, true)

        // The details screen builds its own Kamus with the same id.
        assertTrue(repo.isBookmarked(kamus(5, "something else"), Constants.EN))
        repo.set(kamus(5, "something else"), Constants.EN, false)
        assertTrue(repo.bookmarks.value.isEmpty())
    }

    @Test
    fun restoreBringsBackAnEarlierListInItsOldOrder() {
        val repo = BookmarkRepository(FakeTextStorage())
        repo.set(kamus(1), Constants.EN, true)
        repo.set(kamus(2), Constants.EN, true)
        repo.set(kamus(3), Constants.EN, true)
        val before = repo.bookmarks.value

        repo.set(kamus(2), Constants.EN, false)
        repo.restore(before)

        assertEquals(listOf(1, 2, 3), repo.of(Constants.EN))
        assertEquals(setOf(1, 2, 3), repo.idsOf(Constants.EN))
    }

    @Test
    fun unreadableSavedTextIsTreatedAsEmptyAndReplacedByTheNextSave() {
        val storage = FakeTextStorage(mapOf(Constants.PREF_FAVORITES to "{not json"))
        val repo = BookmarkRepository(storage)

        assertTrue(repo.bookmarks.value.isEmpty())

        repo.set(kamus(1), Constants.EN, true)

        assertEquals(listOf(1), BookmarkRepository(storage).of(Constants.EN))
    }
}
