package com.mynasmah.mykamus.data.study

import com.mynasmah.mykamus.core.text.ArabicNormalizer
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.utils.Constants
import kotlin.random.Random

/**
 * How a student answers. The choice levels pick among [choices] answers; ADVANCED is typed or spoken. A quiz question
 * has [seconds] to be answered, less the higher the level; flashcards are not timed.
 */
enum class Level(val choices: Int, val seconds: Int) {
    CARDS(0, 0),
    EASY(2, 30),
    MEDIUM(3, 20),
    ADVANCED(0, 10),
}

enum class Verdict { RIGHT, CLOSE, WRONG }

/** One question: the text of the right choice, and every answer that counts when typed or spoken. */
data class Answers(val label: String, val accepted: List<String>)

/** The rules of the quiz, in plain Kotlin (the website follows the same rules). */
object Quiz {

    private val separators = Regex("[,;/\u060C\u061B]")
    /** Notes such as (عن) or [لغة], and the plural written after "ج:", are not part of the answer. */
    private val notes = Regex("\\([^)]*\\)|\\[[^\\]]*]|\\s\u062C\\s*:.*")
    private val punctuation = Regex("[.!?\u061F\"'\u2019-]")
    private val spaces = Regex("\\s+")

    fun clean(text: String): String = text.replace(notes, "")

    private fun meanings(text: String?): List<String> =
            text.orEmpty().takeUnless { it == Constants.EXTRA_EMPTY }.orEmpty()
                    .let { clean(it) }.split(separators).map { it.trim() }.filter { it.isNotEmpty() }

    /** What [kamus] is answered with when the question is asked in [language]: the meaning of an Arabic word, else the Arabic. */
    fun answers(kamus: Kamus, language: String): Answers {
        val accepted = if (language == Constants.AR) meanings(kamus.melayu) + meanings(kamus.english)
        else meanings(kamus.arab_1) + meanings(kamus.arab_2)

        val label = if (language == Constants.AR) meanings(kamus.melayu).ifEmpty { meanings(kamus.english) }.joinToString(", ")
        else accepted.firstOrNull().orEmpty()

        return Answers(label, accepted)
    }

    /**
     * [count] choices: the right one and others taken from [pool], in random order. A word that shares a meaning with
     * the answer is never offered, or there would be two right answers. Null when the pool has too few different words.
     */
    fun choices(answer: Answers, pool: List<Answers>, count: Int, random: Random = Random): List<String>? {
        if (answer.label.isEmpty() || count < 2) return null

        val taken = answer.accepted.mapTo(HashSet()) { plain(it) }
        val others = ArrayList<String>()

        for (other in pool.shuffled(random)) {
            if (others.size == count - 1) break
            val keys = other.accepted.map { plain(it) }
            if (other.label.isEmpty() || keys.any { it in taken }) continue
            others += other.label
            taken += keys
        }

        if (others.size < count - 1) return null

        return (others + answer.label).shuffled(random)
    }

    /** How sure a phone must be of what it heard before a spoken answer counts as recalled. */
    private const val CLEARLY_HEARD = 0.8f

    /**
     * Whether a spoken answer proves anything: it must be the phone's first guess, and a sure one. A phone that does not
     * say how sure it is proves nothing.
     */
    fun clearlyHeard(guess: Int, confidence: Float?): Boolean = guess == 0 && confidence != null && confidence >= CLEARLY_HEARD

    /**
     * How good a typed or spoken answer is. Case, harakat, hamza spelling and a leading "al" in Arabic are forgiven;
     * in Latin letters a slip of one letter is accepted in words of five letters or more (two from nine).
     */
    fun judge(typed: String, accepted: List<String>): Verdict {
        val given = plain(typed)
        if (given.isEmpty()) return Verdict.WRONG

        val wanted = accepted.map { plain(it) }.filter { it.isNotEmpty() }
        if (given in wanted) return Verdict.RIGHT

        val close = wanted.any { answer ->
            val allowed = when {
                isArabic(answer) -> 0
                answer.length >= 9 -> 2
                answer.length >= 5 -> 1
                else -> 0
            }
            allowed > 0 && distance(given, answer) <= allowed
        }

        return if (close) Verdict.CLOSE else Verdict.WRONG
    }

    private fun isArabic(text: String) = text.any { it in '\u0600'..'\u06FF' }

    private fun plain(text: String): String {
        val trimmed = text.replace(punctuation, " ").replace(spaces, " ").trim().lowercase()
        if (!isArabic(trimmed)) return trimmed
        val folded = ArabicNormalizer.normalize(trimmed)
        // The article: "al-" before a word of at least three letters.
        return if (folded.length > 4 && folded.startsWith("\u0627\u0644")) folded.drop(2) else folded
    }

    /** The number of single-letter changes between two words; swapping two neighbours counts as one. */
    private fun distance(a: String, b: String): Int {
        val rows = Array(a.length + 1) { i -> IntArray(b.length + 1) { j -> if (i == 0) j else if (j == 0) i else 0 } }
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val same = if (a[i - 1] == b[j - 1]) 0 else 1
                rows[i][j] = minOf(rows[i - 1][j] + 1, rows[i][j - 1] + 1, rows[i - 1][j - 1] + same)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    rows[i][j] = minOf(rows[i][j], rows[i - 2][j - 2] + 1)
                }
            }
        }
        return rows[a.length][b.length]
    }
}
