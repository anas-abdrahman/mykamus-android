package com.mynasmah.mykamus.ui.view.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mynasmah.mykamus.data.Dictionary
import com.mynasmah.mykamus.data.model.Suggestion
import com.mynasmah.mykamus.di.IoDispatcher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** What the search bar's suggestion list should show. */
sealed interface SuggestionsUi {
    data object Cleared : SuggestionsUi
    data object Loading : SuggestionsUi
    data class Loaded(val items: List<Suggestion>) : SuggestionsUi
}

/**
 * State that belongs to the whole home screen rather than to one language page: the first-run
 * dictionary copy and the search bar's autocomplete. It outlives rotations, so neither is restarted.
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
        private val dictionary: Dictionary,
        @IoDispatcher private val io: CoroutineDispatcher
) : ViewModel() {

    private var introPending = !dictionary.databaseExists()

    init {
        if (introPending) {
            // Once only: the screen being recreated mid-copy no longer starts a second copy.
            viewModelScope.launch(io) { runCatching { dictionary.ensureDatabase() } }
        }
    }

    /** True once, on the first run, when the intro should be shown while the dictionary is copied. */
    fun consumeIntro(): Boolean {
        val show = introPending
        introPending = false
        return show
    }

    private class Query(val text: String, val language: String)

    private val queries = MutableSharedFlow<Query>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /**
     * Autocomplete: nothing is queried until the user has paused for [SUGGEST_DEBOUNCE_MS], and typing
     * again abandons the pending or running lookup. An empty query clears the list at once.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val suggestions: Flow<SuggestionsUi> = queries.transformLatest { query ->

        if (query.text.isEmpty()) {
            emit(SuggestionsUi.Cleared)
        } else {
            emit(SuggestionsUi.Loading)
            delay(SUGGEST_DEBOUNCE_MS)
            emit(SuggestionsUi.Loaded(withContext(io) { dictionary.suggest(query.text, query.language) }))
        }
    }

    fun onQueryChanged(text: String, language: String) {
        queries.tryEmit(Query(text, language))
    }

    /**
     * The user submitted a search, so the autocomplete list is no longer wanted. This drops a lookup that is
     * still waiting for the pause in typing, and clears the list: without it, a list arriving up to
     * [SUGGEST_DEBOUNCE_MS] after the search (search pressed right after the last keystroke, a pasted text)
     * popped up over the results the search had just produced.
     */
    fun onSearchSubmitted(language: String) {
        queries.tryEmit(Query("", language))
    }

    companion object {
        const val SUGGEST_DEBOUNCE_MS = 400L
    }
}
