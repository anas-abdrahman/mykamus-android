package com.mynasmah.mykamus.data

import com.mynasmah.mykamus.core.text.ArabicNormalizer
import com.mynasmah.mykamus.data.model.Kamus

/**
 * What a search shows when the dictionary holds the same entry twice. It does: some entries are in the file twice with the very same
 * text (45 of them), and many more are there twice with the Arabic word spelled two ways (اَرْسَلَ and أَرْسَلَ, one with a plain alef and
 * one with a hamza) and everything else the same. The user sees two identical cards.
 *
 * The dictionary file is never changed (the ids are what the saved favorites point at): only the list of results is. Of entries that
 * say the same, the FIRST in the order of the results is shown, so the best-ranked one stays. Two entries say the same when their Arabic
 * (compared without harakat and with the spelling variants folded), their Malay and their English are all the same. Entries that only
 * share the meaning but are other Arabic words (أَرْوَى and رَوَى, both "to irrigate") are different entries and both stay.
 *
 * Pure Kotlin apart from the model: unit-tested on the JVM.
 */
object ResultList {

    fun withoutRepeats(items: List<Kamus>): List<Kamus> {

        val seen = HashSet<String>()

        return items.filter { seen.add(key(it)) }
    }

    private fun key(entry: Kamus): String =
            listOf(arabic(entry.arab_1), arabic(entry.arab_2), latin(entry.melayu), latin(entry.english)).joinToString("\u0000")

    private fun arabic(text: String?): String = ArabicNormalizer.normalize(text.orEmpty().trim(), ArabicNormalizer.Level.SEARCH)

    /** Case, spaces and the several apostrophes the dictionary spells the same word with ("One`S", "One'S") do not make a different text. */
    private fun latin(text: String?): String =
            text.orEmpty().lowercase().filterNot { it in APOSTROPHES }.trim().replace(Regex("\\s+"), " ")

    private const val APOSTROPHES = "'`’‘"
}
