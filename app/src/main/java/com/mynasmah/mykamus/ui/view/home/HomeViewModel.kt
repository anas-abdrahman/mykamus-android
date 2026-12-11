package com.mynasmah.mykamus.ui.view.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mynasmah.mykamus.data.Dictionary
import com.mynasmah.mykamus.data.model.Suggestion
import com.mynasmah.mykamus.data.recovery.FailureKind
import com.mynasmah.mykamus.di.IoDispatcher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    /** The current dictionary file is not on the device yet: a first run, or an app update that brings a corrected dictionary. */
    private val needsInstall = !dictionary.databaseExists()

    /** Only a FIRST run shows the intro: an update (an earlier dictionary is there) copies the new file quietly. */
    private var introPending = needsInstall && !dictionary.hasEarlierVersion()

    private val _installFailure = MutableStateFlow<FailureKind?>(null)

    /** Why the first-run copy of the dictionary failed, or null. The screen shows it with a Retry (see [retryInstall]). */
    val installFailure: StateFlow<FailureKind?> = _installFailure.asStateFlow()

    init {
        if (needsInstall) {
            // Once only: the screen being recreated mid-copy no longer starts a second copy.
            install()
        }
    }

    private fun install() {
        viewModelScope.launch(io) {
            try {
                dictionary.ensureDatabase()
                _installFailure.value = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _installFailure.value = FailureKind.of(e)
            }
        }
    }

    /** The user's Retry after a failed first-run copy. */
    fun retryInstall() {
        _installFailure.value = null
        install()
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
     *
     * The search bar is told it is waiting ([SuggestionsUi.Loading]) only when a lookup really takes longer than
     * [LOADING_AFTER_MS]; one that answers sooner goes straight to [SuggestionsUi.Loaded]. So typing never makes the spinner
     * flicker, and nothing is dressed up as loading when the answer is at hand.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val suggestions: Flow<SuggestionsUi> = queries.transformLatest { query ->

        if (query.text.isEmpty()) {
            emit(SuggestionsUi.Cleared)
        } else {
            delay(SUGGEST_DEBOUNCE_MS)

            coroutineScope {
                val lookup = async(io) { dictionary.suggest(query.text, query.language) }

                val quick = withTimeoutOrNull(LOADING_AFTER_MS) { lookup.await() }

                if (quick != null) {
                    emit(SuggestionsUi.Loaded(quick))
                } else {
                    emit(SuggestionsUi.Loading)
                    emit(SuggestionsUi.Loaded(lookup.await()))
                }
            }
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

        /** A lookup that has not answered after this long shows the spinner; a quicker one never does. */
        const val LOADING_AFTER_MS = 150L
    }
}
