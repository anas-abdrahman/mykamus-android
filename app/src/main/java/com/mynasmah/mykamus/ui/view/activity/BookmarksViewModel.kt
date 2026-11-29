package com.mynasmah.mykamus.ui.view.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mynasmah.mykamus.data.BookmarkRepository
import com.mynasmah.mykamus.data.model.Kamus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** The bookmarks screen. */
@HiltViewModel
class BookmarksViewModel @Inject constructor(
        private val repository: BookmarkRepository
) : ViewModel() {

    /** Newest first. */
    val bookmarks: StateFlow<List<Kamus>> = repository.bookmarks
            .map { it.asReversed() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, repository.bookmarks.value.asReversed())

    /** The ids to draw as starred. */
    val ids: StateFlow<Set<Int>> = repository.ids

    fun setBookmarked(kamus: Kamus, bookmarked: Boolean) = repository.set(kamus, bookmarked)

    /**
     * Removes [kamus] and returns what is needed to bring it back with [undo], or null when it was
     * not bookmarked.
     */
    fun remove(kamus: Kamus): List<Kamus>? {

        val before = repository.bookmarks.value

        if (!repository.isBookmarked(kamus)) return null

        repository.set(kamus, false)

        return before
    }

    fun undo(before: List<Kamus>) = repository.restore(before)
}
