package com.mynasmah.mykamus.ui.view.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mynasmah.mykamus.data.HistoryRepository
import com.mynasmah.mykamus.data.model.History
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** The search history screen. */
@HiltViewModel
class HistoryViewModel @Inject constructor(
        private val repository: HistoryRepository
) : ViewModel() {

    /** Most recent first. */
    val history: StateFlow<List<History>> = repository.history
            .map { it.asReversed() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, repository.history.value.asReversed())

    /** Removes [entry] and returns what is needed to bring it back with [undo]. */
    fun remove(entry: History): List<History> {
        val before = repository.history.value
        repository.remove(entry)
        return before
    }

    /** Empties the history and returns what is needed to bring it back with [undo]. */
    fun clear(): List<History> {
        val before = repository.history.value
        repository.clear()
        return before
    }

    fun undo(before: List<History>) = repository.restore(before)
}
