package com.mynasmah.mykamus.search

import com.mynasmah.mykamus.core.text.ArabicNormalizer
import com.mynasmah.mykamus.core.text.ArabicNormalizer.Level.SEARCH

/**
 * A MEASUREMENT PROTOTYPE, not a shipped component: it lives in the test sources on purpose.
 *
 * It answers one question for Sprint 2: if the Arabic search used a normalized key per dictionary row
 * instead of the raw `arab_cari` column plus query-side rewriting, how much better (or worse) would the
 * results be? The key is `ArabicNormalizer` at the SEARCH level applied to `arab_cari`; a query is
 * normalized the same way, and a row matches when its key contains the query key.
 *
 * Ranking (first match wins; ties by dictionary id, i.e. the order the dictionary already has):
 * 1 the key equals the query; 2 the query is a whole word of the key; 3 the key starts with the query;
 * 4 a word of the key starts with the query; 5 the query occurs anywhere in the key.
 */
class NormalizedSearchPrototype(private val rows: List<Row>) {

    class Row(val id: Int, val key: String)

    fun search(query: String, limit: Int = PAGE): List<Int> {

        val q = ArabicNormalizer.normalize(query, SEARCH)
        if (q.isEmpty()) return emptyList()

        val scored = ArrayList<Long>()

        for (row in rows) {

            val key = row.key

            val tier = when {
                key == q -> 1
                key.startsWith("$q ") || key.endsWith(" $q") || key.contains(" $q ") -> 2
                key.startsWith(q) -> 3
                key.contains(" $q") -> 4
                key.contains(q) -> 5
                else -> 0
            }

            // Pack tier and id into one sortable number.
            if (tier > 0) scored.add(tier.toLong() * 1_000_000L + row.id)
        }

        scored.sort()

        return scored.take(limit).map { (it % 1_000_000L).toInt() }
    }

    companion object {

        const val PAGE = 30

        fun of(entries: List<DictionaryEntry>) =
                NormalizedSearchPrototype(entries.map { Row(it.id, ArabicNormalizer.normalize(it.cari, SEARCH)) })
    }
}

/** The columns of a dictionary row that the Arabic search lab needs. */
class DictionaryEntry(val id: Int, val cari: String, val ori: String)
