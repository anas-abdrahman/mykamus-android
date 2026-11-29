package com.mynasmah.mykamus.data

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import com.mynasmah.mykamus.data.model.History
import com.mynasmah.mykamus.data.model.save.SaveHistory
import com.mynasmah.mykamus.utils.Constants
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** What a finished search leaves behind: the history entry and the analytics event. */
interface SearchRecorder {

    /** Puts [query] at the top of the search history, replacing an earlier entry for the same text. */
    fun recordHistory(query: String, language: String)

    fun logSearch(query: String, language: String, found: Boolean)
}

@Singleton
class AndroidSearchRecorder @Inject constructor(
        @ApplicationContext private val context: Context
) : SearchRecorder {

    private val saveHistory = SaveHistory()

    override fun recordHistory(query: String, language: String) {

        saveHistory.getHistory(context)
                ?.firstOrNull { it.text == query }
                ?.let { saveHistory.removeHistory(context, it) }

        saveHistory.addHistory(context, History(query.length, query, Constants.OFFLINE, language))
    }

    override fun logSearch(query: String, language: String, found: Boolean) {

        val params = Bundle().apply {
            putString(FirebaseAnalytics.Param.SEARCH_TERM, query)
            putString("language", language)
            putString("result", if (found) "found" else "not-found")
        }

        FirebaseAnalytics.getInstance(context).logEvent(FirebaseAnalytics.Event.SEARCH, params)
    }
}
