package com.mynasmah.mykamus.ui.view.home

import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.data.recovery.FailureKind

/** What one language page shows. Held by [KamusViewModel], so it survives a rotation. */
sealed interface SearchUi {

    /** Nothing searched yet: the logo with the History and Bookmarks shortcuts. */
    data object Idle : SearchUi

    data class Searching(val query: String) : SearchUi

    data class Results(val query: String, val items: List<Kamus>) : SearchUi

    /** [suggestions] are the "Did you mean :" words; empty when there are none (or the index is not ready yet). */
    data class NoResult(val query: String, val suggestions: List<String>) : SearchUi

    /** The dictionary could not be read ([kind] says why). This is not "no result": the user can retry. */
    data class Error(val query: String, val kind: FailureKind) : SearchUi
}

/** The word this state is for, or null on the start page: what the search bar should show for this page. */
val SearchUi.queryOrNull: String?
    get() = when (this) {
        SearchUi.Idle -> null
        is SearchUi.Searching -> query
        is SearchUi.Results -> query
        is SearchUi.NoResult -> query
        is SearchUi.Error -> query
    }
