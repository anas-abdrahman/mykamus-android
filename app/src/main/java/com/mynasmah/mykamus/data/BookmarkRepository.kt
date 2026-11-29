package com.mynasmah.mykamus.data

import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.utils.Constants
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The bookmarked words. The one place that reads and writes them: the list is kept in memory and
 * every screen observes it, so a star toggled on the details screen is already right when the user
 * is back on the results (before, each row parsed the whole saved list from disk while binding).
 *
 * Words are told apart by [Kamus.id].
 */
@Singleton
class BookmarkRepository @Inject constructor(storage: TextStorage) {

    private val saved = JsonList(storage, Constants.PREF_FAVORITES, Array<Kamus>::class.java)

    private val _bookmarks = MutableStateFlow(saved.load())

    private val _ids = MutableStateFlow(_bookmarks.value.mapTo(HashSet()) { it.id })

    /** In the order they were bookmarked: the newest is last. */
    val bookmarks: StateFlow<List<Kamus>> = _bookmarks.asStateFlow()

    /** The ids of [bookmarks], for the star on each row. */
    val ids: StateFlow<Set<Int>> = _ids.asStateFlow()

    fun isBookmarked(kamus: Kamus): Boolean = kamus.id in _ids.value

    /** Bookmarks or un-bookmarks [kamus]. Doing what is already the case does nothing. */
    @Synchronized
    fun set(kamus: Kamus, bookmarked: Boolean) {

        val current = _bookmarks.value

        when {
            bookmarked && !isBookmarked(kamus) -> replaceAll(current + kamus)
            !bookmarked && isBookmarked(kamus) -> replaceAll(current.filterNot { it == kamus })
        }
    }

    /** Puts back a list taken from [bookmarks] earlier: the undo after a removal. */
    @Synchronized
    fun restore(snapshot: List<Kamus>) = replaceAll(snapshot)

    private fun replaceAll(list: List<Kamus>) {
        saved.save(list)
        _bookmarks.value = list
        _ids.value = list.mapTo(HashSet()) { it.id }
    }
}
