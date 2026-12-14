package com.mynasmah.mykamus.ui.view.activity

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.mynasmah.mykamus.data.BookmarkRepository
import com.mynasmah.mykamus.data.model.CardProgress
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.data.study.Imla
import com.mynasmah.mykamus.data.study.Leitner
import com.mynasmah.mykamus.data.study.Level
import com.mynasmah.mykamus.data.study.Proof
import com.mynasmah.mykamus.data.study.Quiz
import com.mynasmah.mykamus.data.study.StudyRepository
import com.mynasmah.mykamus.data.study.Verdict
import com.mynasmah.mykamus.ui.screens.StudyUiState
import com.mynasmah.mykamus.utils.Constants
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** One round of flashcards over the favorites of one language. A word answered "not yet" comes back at the end of the round. */
@HiltViewModel
class StudyViewModel @Inject constructor(
    private val bookmarks: BookmarkRepository,
    private val study: StudyRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    val language: String = savedStateHandle.languageState().value

    private var queue: List<Kamus> = emptyList()

    /** Whether the card on screen counts as known, once it has been answered at a quiz level. */
    private var passed = false

    private val _state = MutableStateFlow(StudyUiState())

    val state: StateFlow<StudyUiState> = _state

    init {
        val level = if (choicesAllowed(Level.EASY)) Level.EASY else Level.CARDS
        _state.value = StudyUiState(level = level, levels = Level.entries.filter(::choicesAllowed).toSet())
        start(study.dueCards(favorites(), language, spelling = level != Level.CARDS))
    }

    /** A round over words that are not due yet; knowing them again does not push them further away. */
    fun practiseAnyway() = start(favorites().shuffled().take(StudyRepository.SESSION_SIZE))

    fun setLevel(level: Level) {
        if (level !in _state.value.levels || level == _state.value.level) return
        _state.value = _state.value.copy(level = level)
        show()
    }

    fun flip() {
        _state.value = _state.value.copy(flipped = true)
    }

    /** A flashcard the student says they knew, or not. */
    fun answer(known: Boolean) {
        val card = queue.firstOrNull() ?: return
        study.answer(card, language, CardProgress.MEANING, known, Proof.SELF)
        advance(known)
    }

    /** One of the choices was tapped. */
    fun choose(choice: String) {
        val card = queue.firstOrNull() ?: return
        if (_state.value.verdict != null) return
        judged(card, if (choice == _state.value.answer) Verdict.RIGHT else Verdict.WRONG, choice, Proof.RECOGNITION)
    }

    /** A typed answer. */
    fun check(typed: String) {
        val card = queue.firstOrNull() ?: return
        if (_state.value.verdict != null || typed.isBlank()) return
        judged(card, verdictOf(card, typed), typed, Proof.RECALL)
    }

    /**
     * Everything the phone thinks it heard, its best guess first, with how sure it is of each when it says. The best of
     * them counts, but it only proves recall when it was clearly heard.
     */
    fun heard(guesses: List<String>, confidence: List<Float>?) {
        val card = queue.firstOrNull() ?: return
        if (_state.value.verdict != null || guesses.isEmpty()) return
        val best = guesses.indices.minBy { verdictOf(card, guesses[it]).ordinal }
        val clear = Quiz.clearlyHeard(best, confidence?.getOrNull(best))
        val verdict = verdictOf(card, guesses[best])

        // A phone that misheard must not take a word's progress away.
        val record = verdict != Verdict.WRONG || Quiz.clearlyHeard(0, confidence?.firstOrNull())
        judged(card, verdict, guesses[best], if (clear) Proof.RECALL else Proof.SELF, record)
    }

    private fun verdictOf(card: Kamus, given: String): Verdict =
        if (_state.value.spelling) Imla.judge(given, spellings(card)) else Quiz.judge(given, Quiz.answers(card, language).accepted)

    /** The seconds for a quiz question ran out with no answer: it counts as wrong. */
    fun timeUp() {
        val card = queue.firstOrNull() ?: return
        if (_state.value.level == Level.CARDS || _state.value.verdict != null) return
        judged(card, Verdict.WRONG, "", Proof.RECOGNITION)
    }

    /** On to the next card after a quiz answer. */
    fun next() {
        if (_state.value.verdict != null) advance(passed)
    }

    private fun judged(card: Kamus, verdict: Verdict, given: String, proof: Proof, record: Boolean = true) {
        passed = verdict != Verdict.WRONG
        val spelling = _state.value.spelling
        if (record) {
            val skill = if (spelling) CardProgress.SPELLING else CardProgress.MEANING
            study.answer(card, language, skill, passed, proof)
        }
        _state.value = _state.value.copy(
            verdict = verdict,
            given = given,
            correct = if (spelling) _state.value.answer else Quiz.answers(card, language).accepted.joinToString(", "),
        )
    }

    private fun advance(known: Boolean) {
        val card = queue.firstOrNull() ?: return
        queue = if (known) queue.drop(1) else queue.drop(1) + card
        show()
    }

    /** Draws the first card of the queue afresh, with new choices. */
    private fun show() {
        val now = _state.value
        val card = queue.firstOrNull()
        val base = StudyUiState(
            card = card, level = now.level, levels = now.levels, done = now.total - queue.size, total = now.total, turn = now.turn + 1,
            mastered = study.mastered(favorites(), language, CardProgress.MEANING), favorites = favorites().size,
        )
        _state.value = when {
            card == null || now.level == Level.CARDS -> base
            asksSpelling(card) -> spellingQuestion(card, base) ?: meaningQuestion(card, base)
            else -> meaningQuestion(card, base)
        }
    }

    /**
     * A spelling due for review is asked when the meaning is not also due; otherwise about one quiz question in three is
     * about spelling.
     */
    private fun asksSpelling(card: Kamus): Boolean {
        val today = StudyRepository.today()
        val spelling = study.progressOf(card, language, CardProgress.SPELLING)
        val meaning = study.progressOf(card, language, CardProgress.MEANING)
        val spellingDue = spelling != null && Leitner.isDue(spelling, today)

        return (spellingDue && !Leitner.isDue(meaning, today)) || Random.nextInt(SPELLING_ONE_IN) == 0
    }

    private fun meaningQuestion(card: Kamus, base: StudyUiState): StudyUiState {
        val answer = Quiz.answers(card, language)
        return base.copy(options = Quiz.choices(answer, pool(), base.level.choices).orEmpty(), answer = answer.label)
    }

    private fun spellingQuestion(card: Kamus, base: StudyUiState): StudyUiState? {
        val word = Imla.forms(card.arab_1).firstOrNull() ?: return null
        val meaning = card.melayu?.takeUnless { it.isBlank() || it == Constants.EXTRA_EMPTY } ?: card.english.orEmpty()
        if (meaning.isBlank()) return null

        val options = if (base.level.choices == 0) emptyList()
        else Imla.choices(word, spellings(card), base.level.choices) ?: return null

        return base.copy(spelling = true, meaning = meaning, options = options, answer = word)
    }

    private fun spellings(card: Kamus) = Imla.forms(card.arab_1) + Imla.forms(card.arab_2)

    private fun favorites(): List<Kamus> = bookmarks.bookmarks.value.filter { it.bahasa == language }

    private fun pool() = favorites().map { Quiz.answers(it, language) }

    /** A choice level needs enough favorites with different meanings to make wrong answers from. */
    private fun choicesAllowed(level: Level): Boolean {
        if (level.choices == 0) return true
        val pool = pool()
        return pool.isNotEmpty() && pool.all { Quiz.choices(it, pool, level.choices) != null }
    }

    private fun start(cards: List<Kamus>) {
        queue = cards
        _state.value = _state.value.copy(total = cards.size)
        show()
    }

    private companion object {
        const val SPELLING_ONE_IN = 3
    }
}
