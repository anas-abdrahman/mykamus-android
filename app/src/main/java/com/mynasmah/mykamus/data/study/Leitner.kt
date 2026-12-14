package com.mynasmah.mykamus.data.study

import com.mynasmah.mykamus.data.model.CardProgress

/** How an answer was given, which decides what it proves. */
enum class Proof {
    /** Typed, or spoken and clearly heard: the student produced the answer. */
    RECALL,

    /** The student says they knew it (flashcards), or spoke and was not clearly heard. */
    SELF,

    /** Picked among choices, which can be guessed. */
    RECOGNITION,
}

/**
 * Spaced repetition with boxes, and mastery. A word is mastered only after it was recalled unaided on two different
 * days; choosing among answers never proves that. Plain Kotlin with no Android; the website follows the same rules.
 */
object Leitner {

    /** Days to wait in each box. */
    private val waits = longArrayOf(0, 1, 3, 7, 14, 30)

    /** How many different days of recall make a word mastered. */
    const val MASTERY_DAYS = 2

    /** Choosing the right answer brings a word no further than this box, so it is asked again the next day. */
    private const val RECOGNITION_BOX = 1

    fun isDue(progress: CardProgress?, today: Long): Boolean = progress == null || progress.due <= today

    fun isMastered(progress: CardProgress?): Boolean = progress != null && progress.recalls >= MASTERY_DAYS

    fun answer(progress: CardProgress, correct: Boolean, proof: Proof, today: Long): CardProgress {
        // A wrong answer starts the word again, mastery included.
        if (!correct) return progress.copy(box = 0, due = today, recalls = 0, lastRecall = -1)

        val recalled = if (proof == Proof.RECALL && progress.lastRecall != today) {
            progress.copy(recalls = progress.recalls + 1, lastRecall = today)
        } else {
            progress
        }

        // Practising before the day it is due does not count as remembering it for longer.
        if (!isDue(progress, today)) return recalled

        val next = (progress.box + 1).coerceAtMost(waits.lastIndex)
        val box = if (proof == Proof.RECOGNITION) maxOf(progress.box, next.coerceAtMost(RECOGNITION_BOX)) else next

        return recalled.copy(box = box, due = today + waits[box])
    }
}
