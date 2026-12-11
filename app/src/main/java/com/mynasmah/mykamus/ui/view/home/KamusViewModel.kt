package com.mynasmah.mykamus.ui.view.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mynasmah.mykamus.data.BookmarkRepository
import com.mynasmah.mykamus.data.Dictionary
import com.mynasmah.mykamus.data.LookupResult
import com.mynasmah.mykamus.data.ResultList
import com.mynasmah.mykamus.data.SearchRecorder
import com.mynasmah.mykamus.data.SpellSuggestions
import com.mynasmah.mykamus.data.SuggestionText
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.di.IoDispatcher
import com.mynasmah.mykamus.utils.Constants
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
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

    /**
     * The ids of the words bookmarked in THIS language, so the star on each result row is right even after the details screen
     * changed it (a word starred on the Malay page is not starred on the English page).
     */
    val bookmarkedIds: StateFlow<Set<Int>> = bookmarks.ids
            .map { it[language].orEmpty() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, bookmarks.ids.value[language].orEmpty())

    fun setBookmarked(kamus: Kamus, bookmarked: Boolean) = bookmarks.set(kamus, language, bookmarked)

    private var searchJob: Job? = null

    init {
        spellSuggestions.prepare(language)
    }

    /** Searches [typed]. A search still running for an earlier query is abandoned. */
    fun search(typed: String) {

        // Nothing to look for: not a search (it would match every word, and land in the history as an empty entry).
        // The spaces around the word are not part of it ("water " and "water" are one search, one history entry).
        val query = typed.trim()
        if (query.isEmpty()) return

        searchJob?.cancel()

        _state.value = SearchUi.Searching(query)

        searchJob = viewModelScope.launch {

            when (val result = withContext(io) { dictionary.lookup(query, language) }) {

                // The dictionary could not be read: not "no result", so no suggestions, no history, no event.
                is LookupResult.Failed -> _state.value = SearchUi.Error(query, result.kind)

                LookupResult.NotFound -> {

                    recorder.logSearch(query, language, found = false)

                    _state.value = SearchUi.NoResult(query, SuggestionText.words(spellSuggestions.suggest(language, query)))
                }

                is LookupResult.Found -> {

                    withContext(io) { recorder.recordHistory(query, language) }
                    recorder.logSearch(query, language, found = true)

                    // The dictionary holds some entries twice: the same entry is shown once (see ResultList).
                    _state.value = SearchUi.Results(query, ResultList.withoutRepeats(result.items))
                }
            }
        }
    }

    /** Back to the start page. */
    fun clear() {
        searchJob?.cancel()
        _state.value = SearchUi.Idle
    }
}
