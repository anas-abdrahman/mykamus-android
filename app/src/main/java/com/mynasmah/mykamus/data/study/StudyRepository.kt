package com.mynasmah.mykamus.data.study

import com.mynasmah.mykamus.data.JsonList
import com.mynasmah.mykamus.data.TextStorage
import com.mynasmah.mykamus.data.model.CardProgress
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.utils.Constants
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The study progress of the favorites, kept on the phone, one record for each word, language and skill. Removing a
 * favorite keeps its progress, in case it comes back.
 */
@Singleton
class StudyRepository @Inject constructor(storage: TextStorage) {

    private data class Key(val id: Int, val language: String, val skill: String)

    private val saved = JsonList(storage, Constants.PREF_STUDY, Array<CardProgress>::class.java)

    private val progress = saved.load().associateByTo(LinkedHashMap()) { Key(it.id, it.bahasa, it.skill) }

    @Synchronized
    fun progressOf(kamus: Kamus, language: String, skill: String): CardProgress? = progress[Key(kamus.id, language, skill)]

    /** A word is due when its meaning is (a new word always is), or its spelling when [spelling] questions are asked. */
    private fun isDue(kamus: Kamus, language: String, today: Long, spelling: Boolean): Boolean =
            Leitner.isDue(progressOf(kamus, language, CardProgress.MEANING), today) ||
                    (spelling && progressOf(kamus, language, CardProgress.SPELLING)?.let { Leitner.isDue(it, today) } == true)

    /**
     * The words of [favorites] to ask today: the ones due for review (longest waiting first), then new ones. A round with
     * new words also asks some older ones again, so that learning more does not mean forgetting what came before.
     */
    @Synchronized
    fun dueCards(
        favorites: List<Kamus>,
        language: String,
        today: Long = today(),
        limit: Int = SESSION_SIZE,
        spelling: Boolean = true,
    ): List<Kamus> {
        val (seen, new) = favorites.partition { progressOf(it, language, CardProgress.MEANING) != null }
        val dueOn = { kamus: Kamus -> progressOf(kamus, language, CardProgress.MEANING)?.due ?: today }
        val (due, resting) = seen.partition { isDue(it, language, today, spelling) }

        val older = if (new.isEmpty()) emptyList() else resting
                .sortedWith(compareBy({ Leitner.isMastered(progressOf(it, language, CardProgress.MEANING)) }, dueOn))
                .take((OLD_WORDS - due.size).coerceAtLeast(0))

        return (due.sortedBy(dueOn) + older + new).take(limit)
    }

    @Synchronized
    fun answer(kamus: Kamus, language: String, skill: String, correct: Boolean, proof: Proof, today: Long = today()) {
        val key = Key(kamus.id, language, skill)
        val before = progress[key] ?: CardProgress(kamus.id, language, due = today, skill = skill)
        progress[key] = Leitner.answer(before, correct, proof, today)
        saved.save(progress.values.toList())
    }

    /** How many of [favorites] are mastered in one skill. */
    @Synchronized
    fun mastered(favorites: List<Kamus>, language: String, skill: String): Int =
            favorites.count { Leitner.isMastered(progressOf(it, language, skill)) }

    companion object {
        const val SESSION_SIZE = 20

        /** How many older words a round with new words asks again. */
        const val OLD_WORDS = 5

        /** The calendar day on this phone, counted in days since 1970. */
        fun today(): Long {
            val now = System.currentTimeMillis()
            return Math.floorDiv(now + TimeZone.getDefault().getOffset(now), 86_400_000L)
        }
    }
}
