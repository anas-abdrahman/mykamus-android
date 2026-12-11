package com.mynasmah.mykamus.data

/**
 * What the autocomplete list and the "Did you mean" list show: clean words. The dictionary's texts are full of punctuation that
 * belongs to the text and not to the word ("Bitter, Salty  (Water)", "Brackish  (Water", "أي؟"), and the word is cut out of them,
 * so a suggestion could come out as "(Water" or "Water)". Such a symbol is never a part of what the user wants to search.
 *
 * Pure Kotlin (no Android types): unit-tested on the JVM.
 */
object SuggestionText {

    /**
     * [raw] without the symbols at its start and at its end (brackets, quotes, commas, question and exclamation marks, dashes ...),
     * or null when nothing but symbols is left. What is inside the word stays ("Anti-Aircraft", "Ka'bah", "R&D"), and so does a
     * letter's vowel marks (Arabic harakat are combining marks, not letters). An apostrophe at the END stays: it spells some Malay
     * words (Wara', Ma').
     */
    fun clean(raw: String): String? {

        val text = raw.trim()

        val start = text.indexOfFirst { isWordCharacter(it) }
        if (start < 0) return null

        val end = text.indexOfLast { isWordCharacter(it) || it in APOSTROPHES }

        return text.substring(start, end + 1).takeIf { it.isNotEmpty() }
    }

    /**
     * The autocomplete list for [typed]: the words that start with it ([starting]) first, the one that IS the typed word at the
     * top and then the shorter before the longer; then the words that only contain it ([containing]). Every word is cleaned,
     * and a word that came twice (in any case) is shown once.
     */
    fun tidy(typed: String, starting: List<String>, containing: List<String>): List<String> {

        val shown = LinkedHashMap<String, String>()

        fun add(word: String) {
            shown.putIfAbsent(word.lowercase(), word)
        }

        starting.mapNotNull { clean(it) }
                .sortedWith(compareBy<String> { !it.equals(typed.trim(), ignoreCase = true) }.thenBy { it.length })
                .forEach(::add)

        containing.mapNotNull { clean(it) }.forEach(::add)

        return shown.values.toList()
    }

    /** [words] cleaned, without the empty ones and without repeats (in any case), in their order: for the "Did you mean" list. */
    fun words(words: List<String>): List<String> {

        val shown = LinkedHashMap<String, String>()

        for (word in words) {
            val clean = clean(word) ?: continue
            shown.putIfAbsent(clean.lowercase(), clean)
        }

        return shown.values.toList()
    }

    private fun isWordCharacter(c: Char): Boolean =
            c.isLetterOrDigit() || Character.getType(c).let {
                it == Character.NON_SPACING_MARK.toInt() || it == Character.COMBINING_SPACING_MARK.toInt() || it == Character.ENCLOSING_MARK.toInt()
            }

    /** ' ` and the typographic apostrophes the dictionary uses. */
    private const val APOSTROPHES = "'`’‘"
}
