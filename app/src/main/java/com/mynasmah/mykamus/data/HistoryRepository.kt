package com.mynasmah.mykamus.data

import com.mynasmah.mykamus.data.model.History
import com.mynasmah.mykamus.utils.Constants
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The search history. Like [BookmarkRepository], the only reader and writer of the saved list, so
 * recording a search while the history screen is open cannot overwrite it with a stale copy.
 */
@Singleton
class HistoryRepository @Inject constructor(storage: TextStorage) {

    private val saved = JsonList(storage, Constants.PREF_HISTORY, Array<History>::class.java)

    private val _history = MutableStateFlow(saved.load().mapNotNull { it.completed() })

    /** In the order searched: the most recent search is last. */
    val history: StateFlow<List<History>> = _history.asStateFlow()

    /**
     * Puts [query] at the end of the history; an earlier entry for the same word and language is replaced. A search of nothing
     * (an empty or blank text) is not a search and is not recorded.
     */
    @Synchronized
    fun record(query: String, language: String) {

        if (query.isBlank()) return

        val entry = History(query.length, query, Constants.OFFLINE, language)

        replaceAll(_history.value.filterNot { it.text == query && it.bahasa == language } + entry)
    }

    @Synchronized
    fun remove(entry: History) = replaceAll(_history.value.filterNot { it === entry || it == entry })

    @Synchronized
    fun clear() = replaceAll(emptyList())

    /** Removes the entries of [language] only. */
    @Synchronized
    fun clear(language: String) = replaceAll(_history.value.filterNot { it.bahasa == language })

    /** Puts back a list taken from [history] earlier: the undo after a removal. */
    @Synchronized
    fun restore(snapshot: List<History>) = replaceAll(snapshot)

    private fun replaceAll(list: List<History>) {
        saved.save(list)
        _history.value = list
    }

    /**
     * Entries saved by old versions can lack fields (the history screen used to fill them in as it
     * drew each row, but never saved them, which also left such entries impossible to delete).
     * An entry without text is useless and is dropped.
     */
    private fun History.completed(): History? {

        val word = text?.takeIf { it.isNotBlank() } ?: return null

        return History(
                id = if (id < 1) word.length else id,
                text = word,
                type = type ?: Constants.OFFLINE,
                bahasa = bahasa ?: Constants.AR
        )
    }
}
