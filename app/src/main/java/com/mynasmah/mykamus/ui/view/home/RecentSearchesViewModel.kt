package com.mynasmah.mykamus.ui.view.home

import androidx.lifecycle.ViewModel
import com.mynasmah.mykamus.data.HistoryRepository
import com.mynasmah.mykamus.data.model.History
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * The last few searches of one language page, newest first, for the start page. They are the real history: nothing is made up,
 * and the languages are not mixed (the Arabic page lists only Arabic searches, and so on).
 */
@HiltViewModel
class RecentSearchesViewModel @Inject constructor(private val history: HistoryRepository) : ViewModel() {

    fun recent(language: String): Flow<List<History>> =
            history.history.map { list -> list.asReversed().filter { it.bahasa == language }.take(MAX) }

    /** Whether anything was ever searched (in any language): until then the start page greets the user, and after that it does not. */
    fun hasSearched(): Flow<Boolean> = history.history.map { it.isNotEmpty() }

    companion object {
        const val MAX = 5
    }
}
