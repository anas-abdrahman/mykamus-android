package com.mynasmah.mykamus.testing

import com.mynasmah.mykamus.data.Dictionary
import com.mynasmah.mykamus.data.LookupResult
import com.mynasmah.mykamus.data.recovery.FailureKind
import com.mynasmah.mykamus.data.SearchRecorder
import com.mynasmah.mykamus.data.SpellSuggestions
import com.mynasmah.mykamus.data.TextStorage
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.data.model.Suggestion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/** Replaces Dispatchers.Main, which a view model's viewModelScope needs, for the duration of a test. */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(val dispatcher: TestDispatcher = UnconfinedTestDispatcher()) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}

fun kamus(id: Int, english: String = "word $id") = Kamus().apply { this.id = id; this.english = english }

class FakeDictionary(
        private val results: Map<String, List<Kamus>> = emptyMap(),
        private val suggestions: Map<String, List<String>> = emptyMap()
) : Dictionary {

    /** When set, every lookup fails with this cause (the dictionary cannot be read). */
    var lookupFailure: FailureKind? = null

    val searched = mutableListOf<String>()
    val suggested = mutableListOf<String>()

    /** What "Discover a word" gets (null: nothing to show), and the seeds it was asked for. */
    var discovered: Kamus? = null
    val discoverSeeds = mutableListOf<Long>()

    /** An offline dictionary is on the device. */
    var offline = false

    override fun hasOfflineData() = offline

    override fun search(word: String, language: String): List<Kamus> {
        searched += word
        return results[word].orEmpty()
    }

    override fun lookup(word: String, language: String): LookupResult {
        lookupFailure?.let {
            searched += word
            return LookupResult.Failed(it)
        }
        return super.lookup(word, language)
    }

    override fun suggest(text: String, language: String): List<Suggestion> {
        suggested += text
        return suggestions[text].orEmpty().map { Suggestion(it) }
    }

    override fun discover(seed: Long): Kamus? {
        discoverSeeds += seed
        return discovered
    }
}

class FakeSpellSuggestions(private val words: Map<String, List<String>> = emptyMap()) : SpellSuggestions {

    val prepared = mutableListOf<String>()

    override fun prepare(language: String) {
        prepared += language
    }

    override suspend fun suggest(language: String, word: String): List<String> = words[word].orEmpty()
}

class FakeSearchRecorder : SearchRecorder {

    val history = mutableListOf<String>()
    val logged = mutableListOf<Pair<String, Boolean>>()

    override fun recordHistory(query: String, language: String) {
        history += query
    }

    override fun logSearch(query: String, language: String, found: Boolean) {
        logged += query to found
    }
}

/** The saved lists in a map; [writes] counts how often the repositories saved. */
class FakeTextStorage(initial: Map<String, String> = emptyMap()) : TextStorage {

    val values = initial.toMutableMap()
    var writes = 0

    override fun read(key: String): String? = values[key]

    override fun write(key: String, value: String) {
        writes++
        values[key] = value
    }
}
