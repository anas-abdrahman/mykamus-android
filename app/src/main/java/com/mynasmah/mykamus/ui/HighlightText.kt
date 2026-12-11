package com.mynasmah.mykamus.ui

import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan

/**
 * Emphasises the part of a word that the user searched for: its text colour changed (no background: behind Arabic letters a background is a heavy slab). Latin text is compared ignoring case.
 * Arabic is compared without its vowel marks (harakat) and with the alef forms folded, and the emphasis covers the vowel
 * marks of the letters it covers. Where the word does not contain the search (the dictionary also finds inflected forms and
 * other spellings) nothing is emphasised: no match is invented.
 */
object HighlightText {

    fun mark(text: String, query: String, color: Int, arabic: Boolean): CharSequence {

        val needle = query.trim()
        if (needle.isEmpty() || text.isEmpty()) return text

        val ranges = ranges(text, needle, arabic)
        if (ranges.isEmpty()) return text

        val marked = SpannableString(text)
        for ((start, end) in ranges) {
            marked.setSpan(ForegroundColorSpan(color), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return marked
    }

    /** The `[start, end)` ranges of [text] that match [needle] (already trimmed); empty when there is no match. */
    internal fun ranges(text: String, needle: String, arabic: Boolean): List<Pair<Int, Int>> =
            if (needle.isEmpty() || text.isEmpty()) emptyList() else if (arabic) arabicRanges(text, needle) else latinRanges(text, needle)

    private fun latinRanges(text: String, needle: String): List<Pair<Int, Int>> {

        val found = ArrayList<Pair<Int, Int>>()
        var from = 0

        while (true) {
            val at = text.indexOf(needle, from, ignoreCase = true)
            if (at < 0) break
            found.add(at to at + needle.length)
            from = at + needle.length
        }
        return found
    }

    private fun arabicRanges(text: String, needle: String): List<Pair<Int, Int>> {

        // the letters of the text without marks, and where each one is in the text
        val letters = StringBuilder()
        val where = ArrayList<Int>()
        for ((i, c) in text.withIndex()) {
            if (isMark(c)) continue
            letters.append(fold(c))
            where.add(i)
        }

        val wanted = needle.filterNot { isMark(it) }.map { fold(it) }.joinToString("")
        if (wanted.isEmpty()) return emptyList()

        val found = ArrayList<Pair<Int, Int>>()
        var from = 0

        while (true) {
            val at = letters.indexOf(wanted, from)
            if (at < 0) break

            val start = where[at]
            var end = where[at + wanted.length - 1] + 1
            while (end < text.length && isMark(text[end])) end++   // the vowel marks of the last letter belong to it

            found.add(start to end)
            from = at + wanted.length
        }
        return found
    }

    /** Vowel marks (fatha to sukun, the dagger alef) and the tatweel stretch. */
    private fun isMark(c: Char): Boolean = c in 'ً'..'ٟ' || c == 'ٰ' || c == 'ـ'

    private fun fold(c: Char): Char = when (c) {
        'أ', 'إ', 'آ', 'ٱ' -> 'ا'   // alef with hamza above, below, madda, wasla -> alef
        'ى' -> 'ي'                                  // alef maksura -> yeh
        else -> c
    }
}
