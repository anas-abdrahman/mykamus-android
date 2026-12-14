package com.mynasmah.mykamus.data.study

import java.text.Normalizer
import kotlin.random.Random

/**
 * Spelling (imla') questions. The right spelling is the dictionary's; the wrong ones are made from it by one change that
 * students often get wrong: where the hamza sits, ta marbuta, alif maqsura, letters told apart by their dots, or a
 * short vowel. The website follows the same rules.
 */
object Imla {

    private val separators = Regex("\\s+-\\s+|[,;/\\u060C\\u061B]")

    /** The words written in [text]: the dictionary may hold several, such as a past and a present verb. */
    fun forms(text: String?): List<String> =
            Quiz.clean(text.orEmpty()).split(separators).map { it.trim() }.filter { part -> part.any { it in '\u0621'..'\u064A' } }

    /** Letters that are easily written for one another, wherever they stand. */
    private val alike = listOf("بتث", "جحخ", "دذ", "رز", "سشص", "صض", "طظ", "ضظ", "عغ", "قك", "ذز")

    private val vowels = "\u064E\u064F\u0650" // fatha, damma, kasra

    private fun isMark(c: Char) = c in '\u064B'..'\u065F' || c == '\u0670' || c == '\u0640'

    /** [word] with one letter or vowel changed, grouped by the kind of mistake. */
    private fun mistakes(word: String): List<List<String>> {
        val letters = word.indices.filter { !isMark(word[it]) && word[it] != ' ' }
        val first = letters.firstOrNull()
        val last = letters.lastOrNull()

        fun at(index: Int, others: String) = others.map { word.substring(0, index) + it + word.substring(index + 1) }

        val hamza = letters.flatMap { i ->
            when (word[i]) {
                'أ' -> at(i, "إاآ")
                'إ' -> at(i, "أا")
                'آ' -> at(i, "أا")
                'ا' -> if (i == first) at(i, "أإ") else emptyList()
                'ؤ' -> at(i, "ئء")
                'ئ' -> at(i, "ؤء")
                'ء' -> at(i, "أئ")
                else -> emptyList()
            }
        }
        val endings = last?.let { i ->
            when (word[i]) {
                'ة' -> at(i, "هت")
                'ه', 'ت' -> at(i, "ة")
                'ى' -> at(i, "يا")
                'ي' -> at(i, "ى")
                else -> emptyList()
            }
        }.orEmpty()
        val dots = letters.flatMap { i -> alike.filter { word[i] in it }.flatMap { group -> at(i, group.filter { it != word[i] }) } }
        // The vowel of the last letter changes with the grammar of a sentence, so it is left alone.
        val harakat = word.indices.filter { word[it] in vowels && last != null && it < last }.flatMap { i -> at(i, vowels.filter { it != word[i] }) }

        return listOf(hamza, endings, dots, harakat).filter { it.isNotEmpty() }
    }

    /**
     * [count] spellings of [word] in random order, one of them right. Spellings in [valid] are never offered as wrong.
     * Null when the word has too few places to go wrong.
     */
    fun choices(word: String, valid: List<String>, count: Int, random: Random = Random): List<String>? {
        val allowed = (valid + word).mapTo(HashSet()) { bare(it) }
        // A change of vowel leaves the letters alone, so it is checked against the full spelling instead.
        val full = (valid + word).toHashSet()
        val groups = mistakes(word)
                .map { group -> group.filter { it !in full && (bare(it) == bare(word) || bare(it) !in allowed) }.shuffled(random).toMutableList() }
                .filter { it.isNotEmpty() }.toMutableList()

        val wrong = LinkedHashSet<String>()
        // One kind of mistake at a time, so the choices are not all of the same sort.
        groups.shuffle(random)
        var turn = 0
        while (wrong.size < count - 1 && groups.isNotEmpty()) {
            val group = groups[turn % groups.size]
            wrong += group.removeAt(group.lastIndex)
            if (group.isEmpty()) groups.remove(group) else turn++
        }

        return if (count < 2 || wrong.size < count - 1) null else (wrong + word).shuffled(random)
    }

    /** The letters only: vowels are not asked of someone typing. */
    private fun bare(text: String): String =
            Normalizer.normalize(text, Normalizer.Form.NFKC).filterNot { isMark(it) }.trim().replace(Regex("\\s+"), " ")

    /** A dictated word must have every letter right, hamza and ta marbuta included. */
    fun judge(typed: String, valid: List<String>): Verdict =
            if (bare(typed).isNotEmpty() && valid.any { bare(it) == bare(typed) }) Verdict.RIGHT else Verdict.WRONG
}
