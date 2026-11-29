package com.mynasmah.mykamus.ui.view.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mynasmah.mykamus.data.BookmarkRepository
import com.mynasmah.mykamus.data.Dictionary
import com.mynasmah.mykamus.data.SearchRecorder
import com.mynasmah.mykamus.data.SpellSuggestions
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.di.IoDispatcher
import com.mynasmah.mykamus.utils.Constants
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * The search state of one language page (Arabic, Malay or English). The fragment arguments reach it
 * through [SavedStateHandle], so each page gets its own instance.
 */
@HiltViewModel
class KamusViewModel @Inject constructor(
        savedStateHandle: SavedStateHandle,
        private val dictionary: Dictionary,
        private val spellSuggestions: SpellSuggestions,
        private val recorder: SearchRecorder,
        private val bookmarks: BookmarkRepository,
        @IoDispatcher private val io: CoroutineDispatcher
) : ViewModel() {

    val language: String = checkNotNull(savedStateHandle[Constants.TAG_BAHASA]) { "A language page needs its language argument" }

    private val _state = MutableStateFlow<SearchUi>(SearchUi.Idle)
    val state: StateFlow<SearchUi> = _state.asStateFlow()

    /** The ids of the bookmarked words, so the star on each result row is right even after the details screen changed it. */
    val bookmarkedIds: StateFlow<Set<Int>> = bookmarks.ids

    fun setBookmarked(kamus: Kamus, bookmarked: Boolean) = bookmarks.set(kamus, bookmarked)

    private var searchJob: Job? = null

    init {
        spellSuggestions.prepare(language)
    }

    /** Searches [query]. A search still running for an earlier query is abandoned. */
    fun search(query: String) {

        searchJob?.cancel()

        _state.value = SearchUi.Searching(query)

        searchJob = viewModelScope.launch {

            val items = withContext(io) { dictionary.search(query, language) }

            if (items.isEmpty()) {

                recorder.logSearch(query, language, found = false)

                _state.value = SearchUi.NoResult(query, spellSuggestions.suggest(language, query))

            } else {

                withContext(io) { recorder.recordHistory(query, language) }
                recorder.logSearch(query, language, found = true)

                _state.value = SearchUi.Results(query, items)
            }
        }
    }

    /** Back to the start page. */
    fun clear() {
        searchJob?.cancel()
        _state.value = SearchUi.Idle
    }
}
