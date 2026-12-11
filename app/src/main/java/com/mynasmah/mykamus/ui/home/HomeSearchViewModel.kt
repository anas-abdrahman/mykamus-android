package com.mynasmah.mykamus.ui.home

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
import com.mynasmah.mykamus.ui.view.activity.languageState
import com.mynasmah.mykamus.ui.view.home.SearchUi
import com.mynasmah.mykamus.ui.view.home.queryOrNull
import com.mynasmah.mykamus.utils.Constants
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * The search of the Compose home screen. One instance holds the three languages (the View screen has one
 * KamusViewModel per page): the language chip picks which one is shown, and each language keeps its own last search, so
 * going back to a language shows what was there. The lookup, history and event rules are the same as KamusViewModel's;
 * that class goes when the View home screen does.
 */
@HiltViewModel
class HomeSearchViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val dictionary: Dictionary,
    private val spellSuggestions: SpellSuggestions,
    private val recorder: SearchRecorder,
    private val bookmarks: BookmarkRepository,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ViewModel() {

    /** The language shown (arab, melayu or english). Kept across rotation and process death. */
    val language: StateFlow<String> = savedState.languageState()

    private var states: Map<String, SearchUi> = emptyMap()
    private val jobs = HashMap<String, Job>()

    /** What the language shown has: the start page, a running search, results, no result or an error. */
    val state: StateFlow<SearchUi> get() = _state.asStateFlow()
    private val _state = MutableStateFlow<SearchUi>(SearchUi.Idle)

    private val _query = MutableStateFlow("")

    /** The text in the search field. */
    val query: StateFlow<String> = _query.asStateFlow()

    /** The ids starred in the language shown, so the star of each row is right (see KamusViewModel.bookmarkedIds). */
    val bookmarkedIds: StateFlow<Set<Int>> = combine(language, bookmarks.ids) { l, all -> all[l].orEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    init {
        // The three languages' suggestion indexes, as the three pages of the View screen prepare theirs.
        listOf(Constants.AR, Constants.MY, Constants.EN).forEach(spellSuggestions::prepare)
        _query.value = states[language.value]?.queryOrNull.orEmpty()
    }

    fun onQueryChange(text: String) {
        _query.value = text
    }

    /** The user picked a language chip: the field shows what that language last searched, or nothing. */
    fun selectLanguage(language: String) {
        if (language == this.language.value) return
        savedState[Constants.EXTRA_BAHASA] = language
        _query.value = states[language]?.queryOrNull.orEmpty()
        publish()
    }

    /** Searches [typed] in [language] (the language shown by default), and shows that language. */
    fun search(typed: String, language: String = this.language.value) {

        // Nothing to look for is not a search (it would match every word); the spaces around a word are not part of it.
        val query = typed.trim()
        if (query.isEmpty()) return

        if (language != this.language.value) savedState[Constants.EXTRA_BAHASA] = language
        _query.value = query

        jobs[language]?.cancel()
        set(language, SearchUi.Searching(query))

        jobs[language] = viewModelScope.launch {
            when (val result = withContext(io) { dictionary.lookup(query, language) }) {

                // The dictionary could not be read: not "no result", so no suggestions, no history, no event.
                is LookupResult.Failed -> set(language, SearchUi.Error(query, result.kind))

                LookupResult.NotFound -> {
                    recorder.logSearch(query, language, found = false)
                    set(language, SearchUi.NoResult(query, SuggestionText.words(spellSuggestions.suggest(language, query))))
                }

                is LookupResult.Found -> {
                    withContext(io) { recorder.recordHistory(query, language) }
                    recorder.logSearch(query, language, found = true)
                    set(language, SearchUi.Results(query, ResultList.withoutRepeats(result.items)))
                }
            }
        }
    }

    /** Back to the start page of the language shown, with an empty field. */
    fun clear() {
        val language = this.language.value
        jobs[language]?.cancel()
        set(language, SearchUi.Idle)
        _query.value = ""
    }

    fun setBookmarked(kamus: Kamus, bookmarked: Boolean) = bookmarks.set(kamus, language.value, bookmarked)

    private fun set(language: String, state: SearchUi) {
        states = states + (language to state)
        publish()
    }

    /** What the language shown has: the start page until that language has searched. */
    private fun publish() {
        _state.value = states[language.value] ?: SearchUi.Idle
    }
}
