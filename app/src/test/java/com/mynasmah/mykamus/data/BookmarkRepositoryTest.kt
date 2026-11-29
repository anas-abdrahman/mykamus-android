package com.mynasmah.mykamus.data

import com.mynasmah.mykamus.testing.FakeTextStorage
import com.mynasmah.mykamus.testing.kamus
import com.mynasmah.mykamus.utils.Constants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkRepositoryTest {

    // Exactly what earlier versions of the app wrote (see KamusPersistenceTest).
    private val legacy = """[{"arab_0":"ماء","arab_1":"ماء","arab_2":" -- ","english":"Water","id":42,"melayu":"Air"}]"""

    @Test
    fun startsEmptyWhenNothingWasSaved() {
        val repo = BookmarkRepository(FakeTextStorage())

        assertTrue(repo.bookmarks.value.isEmpty())
        assertTrue(repo.ids.value.isEmpty())
    }

    @Test
    fun bookmarksSavedByEarlierVersionsAreLoaded() {
        val repo = BookmarkRepository(FakeTextStorage(mapOf(Constants.PREF_FAVORITES to legacy)))

        val word = repo.bookmarks.value.single()
        assertEquals(42, word.id)
        assertEquals("Water", word.english)
        assertEquals(setOf(42), repo.ids.value)
        assertTrue(repo.isBookmarked(kamus(42)))
    }

    @Test
    fun anAddedBookmarkIsSavedUnderTheSameKeyAndReadBackByANewRepository() {
        val storage = FakeTextStorage(mapOf(Constants.PREF_FAVORITES to legacy))

        BookmarkRepository(storage).set(kamus(7, "Book"), true)

        assertTrue(storage.values.getValue(Constants.PREF_FAVORITES).contains("\"english\":\"Book\""))
        assertEquals(listOf(42, 7), BookmarkRepository(storage).bookmarks.value.map { it.id })
    }

    @Test
    fun theNewestBookmarkIsLast() {
        val repo = BookmarkRepository(FakeTextStorage())

        repo.set(kamus(1), true)
        repo.set(kamus(2), true)

        assertEquals(listOf(1, 2), repo.bookmarks.value.map { it.id })
    }

    @Test
    fun doingWhatIsAlreadyTheCaseChangesNothingAndDoesNotWrite() {
        val storage = FakeTextStorage()
        val repo = BookmarkRepository(storage)

        repo.set(kamus(1), true)
        repo.set(kamus(1), true)
        repo.set(kamus(2), false)

        assertEquals(1, repo.bookmarks.value.size)
        assertEquals(1, storage.writes)
    }

    @Test
    fun removingABookmarkTakesItOutOfBothViews() {
        val repo = BookmarkRepository(FakeTextStorage())
        repo.set(kamus(1), true)
        repo.set(kamus(2), true)

        repo.set(kamus(1), false)

        assertEquals(listOf(2), repo.bookmarks.value.map { it.id })
        assertEquals(setOf(2), repo.ids.value)
        assertFalse(repo.isBookmarked(kamus(1)))
    }

    @Test
    fun wordsAreToldApartById() {
        val repo = BookmarkRepository(FakeTextStorage())
        repo.set(kamus(5, "Book"), true)

        // The details screen builds its own Kamus with the same id.
        assertTrue(repo.isBookmarked(kamus(5, "something else")))
        repo.set(kamus(5, "something else"), false)
        assertTrue(repo.bookmarks.value.isEmpty())
    }

    @Test
    fun restoreBringsBackAnEarlierListInItsOldOrder() {
        val repo = BookmarkRepository(FakeTextStorage())
        repo.set(kamus(1), true)
        repo.set(kamus(2), true)
        repo.set(kamus(3), true)
        val before = repo.bookmarks.value

        repo.set(kamus(2), false)
        repo.restore(before)

        assertEquals(listOf(1, 2, 3), repo.bookmarks.value.map { it.id })
        assertEquals(setOf(1, 2, 3), repo.ids.value)
    }

    @Test
    fun unreadableSavedTextIsTreatedAsEmptyAndReplacedByTheNextSave() {
        val storage = FakeTextStorage(mapOf(Constants.PREF_FAVORITES to "{not json"))
        val repo = BookmarkRepository(storage)

        assertTrue(repo.bookmarks.value.isEmpty())

        repo.set(kamus(1), true)

        assertEquals(listOf(1), BookmarkRepository(storage).bookmarks.value.map { it.id })
    }
}
