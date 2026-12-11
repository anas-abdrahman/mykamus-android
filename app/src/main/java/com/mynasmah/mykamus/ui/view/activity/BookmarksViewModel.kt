package com.mynasmah.mykamus.ui.view.activity

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mynasmah.mykamus.core.text.ArabicNormalizer
import com.mynasmah.mykamus.data.BookmarkRepository
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.utils.Constants
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * The favorites screen. It shows the favorites of ONE language at a time (the page it was opened from, or the one the user
 * picks); the languages are not mixed. The language is kept in the [SavedStateHandle], so a rotation keeps it.
 */
@HiltViewModel
class BookmarksViewModel @Inject constructor(
        private val repository: BookmarkRepository,
        private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    /** The language shown: arab, melayu or english. */
    val language: StateFlow<String> = savedStateHandle.languageState()

    fun selectLanguage(language: String) {
        savedStateHandle[Constants.EXTRA_BAHASA] = language
    }

    /** The favorites of the language shown, newest first. */
    val bookmarks: StateFlow<List<Kamus>> = combine(repository.bookmarks, language) { all, shown ->
        all.asReversed().filter { it.bahasa == shown }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, repository.bookmarks.value.asReversed().filter { it.bahasa == language.value })

    private val query = MutableStateFlow("")

    /** The text typed in the favorites' search field (trimmed). */
    val searchText: StateFlow<String> = query

    fun search(text: String) {
        query.value = text.trim()
    }

    /** The bookmarks that match the search text in any of the three languages; all of them when it is empty. */
    val visible: StateFlow<List<Kamus>> = combine(bookmarks, query) { list, text ->
        if (text.isEmpty()) list else list.filter { matches(it, text) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, bookmarks.value)

    /** The ids to draw as starred: those of the language shown. */
    val ids: StateFlow<Set<Int>> = combine(repository.ids, language) { byLanguage, shown -> byLanguage[shown].orEmpty() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, repository.ids.value[language.value].orEmpty())

    fun setBookmarked(kamus: Kamus, bookmarked: Boolean) = repository.set(kamus, language.value, bookmarked)

    /**
     * Removes [kamus] and returns what is needed to bring it back with [undo], or null when it was
     * not bookmarked.
     */
    fun remove(kamus: Kamus): List<Kamus>? {

        val before = repository.bookmarks.value

        if (!repository.isBookmarked(kamus, language.value)) return null

        repository.set(kamus, language.value, false)

        return before
    }

    fun undo(before: List<Kamus>) = repository.restore(before)

    private fun matches(kamus: Kamus, text: String): Boolean {

        val latin = text.lowercase()
        val arabic = ArabicNormalizer.normalize(text)

        fun latinHas(field: String?) = field != null && field.lowercase().contains(latin)
        fun arabicHas(field: String?) = field != null && arabic.isNotEmpty() && ArabicNormalizer.normalize(field).contains(arabic)

        return latinHas(kamus.melayu) || latinHas(kamus.english) ||
                arabicHas(kamus.arab_1) || arabicHas(kamus.arab_2) || latinHas(kamus.arab_1) || latinHas(kamus.arab_2)
    }
}
