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
 * A favorite belongs to ONE language (the page it was starred on): the Arabic favorites, the Malay favorites and the
 * English favorites are separate lists, and the same word can be a favorite in one and not in another. Words are told
 * apart by [Kamus.id] and the language. Favorites saved by earlier versions know no language: each of them is loaded
 * as a favorite of all three, so none is lost, and the user removes the ones they do not want where they do not want them.
 */
@Singleton
class BookmarkRepository @Inject constructor(storage: TextStorage) {

    private val saved = JsonList(storage, Constants.PREF_FAVORITES, Array<Kamus>::class.java)

    private val _bookmarks = MutableStateFlow(saved.load().withLanguages())

    private val _ids = MutableStateFlow(idsOf(_bookmarks.value))

    /** In the order they were bookmarked (the newest is last), every language together; each has its [Kamus.bahasa]. */
    val bookmarks: StateFlow<List<Kamus>> = _bookmarks.asStateFlow()

    /** The ids of [bookmarks] by language, for the star on each row. */
    val ids: StateFlow<Map<String, Set<Int>>> = _ids.asStateFlow()

    fun isBookmarked(kamus: Kamus, language: String): Boolean = kamus.id in _ids.value[language].orEmpty()

    /** Bookmarks or un-bookmarks [kamus] for [language]. Doing what is already the case does nothing. */
    @Synchronized
    fun set(kamus: Kamus, language: String, bookmarked: Boolean) {

        val current = _bookmarks.value

        when {
            bookmarked && !isBookmarked(kamus, language) -> replaceAll(current + kamus.withLanguage(language))
            !bookmarked && isBookmarked(kamus, language) -> replaceAll(current.filterNot { it.id == kamus.id && it.bahasa == language })
        }
    }

    /** Puts back a list taken from [bookmarks] earlier: the undo after a removal. */
    @Synchronized
    fun restore(snapshot: List<Kamus>) = replaceAll(snapshot)

    private fun replaceAll(list: List<Kamus>) {
        saved.save(list)
        _bookmarks.value = list
        _ids.value = idsOf(list)
    }

    private fun idsOf(list: List<Kamus>): Map<String, Set<Int>> =
            LANGUAGES.associateWith { language -> list.filter { it.bahasa == language }.mapTo(HashSet()) { it.id } }

    /** A favorite without a language (saved by an earlier version) becomes a favorite of each of the three languages. */
    private fun List<Kamus>.withLanguages(): List<Kamus> = flatMap { entry ->
        if (entry.bahasa in LANGUAGES) listOf(entry) else LANGUAGES.map { entry.withLanguage(it) }
    }

    private companion object {
        val LANGUAGES = listOf(Constants.AR, Constants.MY, Constants.EN)
    }
}
