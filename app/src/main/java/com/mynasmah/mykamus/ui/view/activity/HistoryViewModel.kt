package com.mynasmah.mykamus.ui.view.activity

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mynasmah.mykamus.data.HistoryRepository
import com.mynasmah.mykamus.data.model.History
import com.mynasmah.mykamus.utils.Constants
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * The search history screen. It shows the searches of ONE language at a time (the page it was opened from, or the one the user
 * picks); the languages are not mixed. The language is kept in the [SavedStateHandle], so a rotation keeps it.
 */
@HiltViewModel
class HistoryViewModel @Inject constructor(
        private val repository: HistoryRepository,
        private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    /** The language shown: arab, melayu or english. */
    val language: StateFlow<String> = savedStateHandle.languageState()

    fun selectLanguage(language: String) {
        savedStateHandle[Constants.EXTRA_BAHASA] = language
    }

    /** The searches of [language], most recent first. */
    val history: StateFlow<List<History>> = combine(repository.history, language) { all, shown ->
        all.asReversed().filter { it.bahasa == shown }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, repository.history.value.asReversed().filter { it.bahasa == language.value })

    /** Removes [entry] and returns what is needed to bring it back with [undo]. */
    fun remove(entry: History): List<History> {
        val before = repository.history.value
        repository.remove(entry)
        return before
    }

    /** Empties the history OF THE LANGUAGE SHOWN and returns what is needed to bring it back with [undo]. */
    fun clear(): List<History> {
        val before = repository.history.value
        repository.clear(language.value)
        return before
    }

    fun undo(before: List<History>) = repository.restore(before)
}
