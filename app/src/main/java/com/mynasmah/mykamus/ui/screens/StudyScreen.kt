package com.mynasmah.mykamus.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.coroutines.delay
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import com.mynasmah.mykamus.data.study.Verdict
import com.mynasmah.mykamus.data.study.Level
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.ui.designsystem.MyKamusTheme
import com.mynasmah.mykamus.ui.designsystem.Spacing
import com.mynasmah.mykamus.ui.designsystem.components.ScreenScaffold
import com.mynasmah.mykamus.ui.home.EntryText
import com.mynasmah.mykamus.ui.home.languageLabel
import com.mynasmah.mykamus.ui.home.scaled
import com.mynasmah.mykamus.utils.LANGUAGE

data class StudyUiState(
    /** The word asked now; null when there is none (nothing due, or the round is over). */
    val card: Kamus? = null,
    val level: Level = Level.CARDS,
    /** The levels that can be picked: the choice levels need enough different words. */
    val levels: Set<Level> = emptySet(),
    /** The answers to pick from, on a choice level. */
    val options: List<String> = emptyList(),
    /** The right choice. */
    val answer: String = "",
    /** Set once a quiz question is answered, with what was given and everything that would have counted. */
    val verdict: Verdict? = null,
    val given: String = "",
    val correct: String = "",
    /** A spelling question: [meaning] is shown, and the choices (or what is typed) are Arabic spellings. */
    val spelling: Boolean = false,
    val meaning: String = "",
    /** How many of the favorites of this language are mastered. */
    val mastered: Int = 0,
    val favorites: Int = 0,
    val flipped: Boolean = false,
    /** Words of this round that have been answered "I know it". */
    val done: Int = 0,
    val total: Int = 0,
    /** Changes with every card shown, so the same word coming back starts face up again. */
    val turn: Int = 0,
)

class StudyActions(
    val onBack: () -> Unit,
    val onFlip: () -> Unit,
    val onAnswer: (Boolean) -> Unit,
    val onPractiseAnyway: () -> Unit,
    val onSpeak: (String, LANGUAGE) -> Unit,
    val onLevel: (Level) -> Unit,
    val onChoose: (String) -> Unit,
    val onCheck: (String) -> Unit,
    /** Listens to the student say the answer. */
    val onSay: () -> Unit,
    val onNext: () -> Unit,
    val onTimeUp: () -> Unit,
)

/** Flashcards: the word, a tap to see what it means, then "Not yet" or "I know it". */
@Composable
fun StudyScreen(ui: StudyUiState, language: String, textScale: Float, actions: StudyActions) {
    ScreenScaffold(title = stringResource(R.string.study_title), onBack = actions.onBack) {
        val card = ui.card
        if (card == null) {
            Column(
                Modifier.fillMaxSize().padding(Spacing.screenGutter),
                verticalArrangement = Arrangement.spacedBy(Spacing.lg, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    stringResource(if (ui.total == 0) R.string.study_nothing_due else R.string.study_done, ui.total),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
                Text(
                    stringResource(R.string.study_mastered, ui.mastered, ui.favorites),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Button(onClick = actions.onBack) { Text(stringResource(R.string.study_close)) }
                OutlinedButton(onClick = actions.onPractiseAnyway) { Text(stringResource(R.string.study_again)) }
            }
            return@ScreenScaffold
        }

        Column(Modifier.fillMaxSize().padding(Spacing.screenGutter), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            LevelRow(ui, actions)
            LinearProgressIndicator(progress = { ui.done.toFloat() / ui.total }, modifier = Modifier.fillMaxWidth())
            Text(
                stringResource(R.string.study_progress, ui.done, ui.total),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            key(ui.turn) {
                if (ui.level == Level.CARDS) Cards(card, ui, language, textScale, actions)
                else Question(card, ui, language, textScale, actions)
            }
        }
    }
}

@Composable
private fun LevelRow(ui: StudyUiState, actions: StudyActions) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Level.entries.forEach { level ->
            FilterChip(
                selected = ui.level == level,
                enabled = level in ui.levels,
                onClick = { actions.onLevel(level) },
                label = {
                    Text(
                        stringResource(
                            when (level) {
                                Level.CARDS -> R.string.study_level_cards
                                Level.EASY -> R.string.study_level_easy
                                Level.MEDIUM -> R.string.study_level_medium
                                Level.ADVANCED -> R.string.study_level_advanced
                            },
                        ),
                    )
                },
            )
        }
    }
}

@Composable
private fun ColumnScope.Cards(card: Kamus, ui: StudyUiState, language: String, textScale: Float, actions: StudyActions) {
    Flashcard(EntryText.of(card, language), ui.flipped, textScale, actions, Modifier.weight(1f).fillMaxWidth())
    if (ui.flipped) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            OutlinedButton(onClick = { actions.onAnswer(false) }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.study_not_yet)) }
            Button(onClick = { actions.onAnswer(true) }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.study_known)) }
        }
    } else {
        Button(onClick = actions.onFlip, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.study_show)) }
    }
}

/** A quiz question: the word, then either the choices or a place to type or say the answer. */
@Composable
private fun ColumnScope.Question(card: Kamus, ui: StudyUiState, language: String, textScale: Float, actions: StudyActions) {
    val entry = remember(card, language) { EntryText.of(card, language) }
    val arabicAnswer = ui.spelling || entry.headlineLanguage != LANGUAGE.ARAB
    var typed by rememberSaveable { mutableStateOf("") }
    val answered = ui.verdict != null

    Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (!answered) Countdown(ui.level.seconds, actions.onTimeUp)
        if (ui.spelling) {
            Text(
                stringResource(if (ui.level == Level.ADVANCED) R.string.study_imla_write else R.string.study_imla_pick),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Word(ui.meaning, LANGUAGE.MELAYU, textScale, headline = true)
        } else {
            Word(entry.headline, entry.headlineLanguage, textScale, headline = true)
        }
        // On a spelling question the sound is of the Arabic word asked for.
        if (!ui.spelling || ui.level == Level.ADVANCED || answered) {
            IconButton(
                onClick = {
                    if (ui.spelling) actions.onSpeak(ui.answer, LANGUAGE.ARAB) else actions.onSpeak(entry.headline, entry.headlineLanguage)
                },
            ) {
                Icon(painterResource(R.drawable.ic_ui_volume), stringResource(R.string.speak_word))
            }
        }

        if (ui.level == Level.ADVANCED) {
            OutlinedTextField(
                value = typed,
                onValueChange = { typed = it },
                enabled = !answered,
                singleLine = true,
                label = { Text(stringResource(if (arabicAnswer) R.string.study_type_arabic else R.string.study_type_meaning)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { actions.onCheck(typed) }),
                modifier = Modifier.fillMaxWidth(),
            )
            if (!answered) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    // Saying a word does not show that it can be spelt.
                    if (!ui.spelling) {
                        OutlinedButton(onClick = actions.onSay, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.study_say)) }
                    }
                    Button(onClick = { actions.onCheck(typed) }, enabled = typed.isNotBlank(), modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.study_check))
                    }
                }
            }
        } else {
            ui.options.forEachIndexed { index, option ->
                val right = answered && option == ui.answer
                val wrong = answered && option == ui.given && !right
                val colors = MaterialTheme.colorScheme
                OutlinedButton(
                    onClick = { actions.onChoose(option) },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (right) colors.primaryContainer else if (wrong) colors.errorContainer else colors.surfaceContainerLowest,
                        contentColor = if (right) colors.onPrimaryContainer else if (wrong) colors.onErrorContainer else colors.onSurface,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("ABC"[index].toString(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(end = Spacing.md))
                    Box(Modifier.weight(1f)) {
                        Word(option, if (arabicAnswer) LANGUAGE.ARAB else LANGUAGE.ENGLISH, textScale)
                    }
                }
            }
        }

        ui.verdict?.let { verdict ->
            Text(
                stringResource(
                    when (verdict) {
                        Verdict.RIGHT -> R.string.study_right
                        Verdict.CLOSE -> R.string.study_close_enough
                        Verdict.WRONG -> if (ui.given.isEmpty()) R.string.study_time_up else R.string.study_wrong
                    },
                ),
                style = MaterialTheme.typography.titleLarge,
                color = if (verdict == Verdict.WRONG) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
            if (ui.level == Level.ADVANCED) Word(ui.correct, if (arabicAnswer) LANGUAGE.ARAB else LANGUAGE.ENGLISH, textScale)
        }
    }
    if (answered) {
        Button(onClick = actions.onNext, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.study_next)) }
    }
}

/**
 * The seconds left for a question. It only counts while this screen is in front, so it waits while the student is
 * speaking into the phone's speech screen, or has left the app.
 */
@Composable
private fun Countdown(seconds: Int, onEnd: () -> Unit) {
    var left by rememberSaveable { mutableIntStateOf(seconds) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (left > 0) {
                delay(1000)
                left--
            }
            onEnd()
        }
    }

    Text(
        stringResource(R.string.study_seconds, left),
        style = MaterialTheme.typography.titleMedium,
        color = if (left <= 5) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.End,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun Flashcard(entry: EntryText, flipped: Boolean, textScale: Float, actions: StudyActions, modifier: Modifier) {
    val turn by animateFloatAsState(if (flipped) 180f else 0f, tween(350), label = "flip")
    // Past the half-way point the back is showing; it is turned once more so that it does not read mirrored.
    val back = turn > 90f

    Card(
        onClick = actions.onFlip,
        modifier = modifier.graphicsLayer {
            rotationY = if (back) turn - 180f else turn
            cameraDistance = 12f * density
        },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = Spacing.xs),
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!back) {
                Word(entry.headline, entry.headlineLanguage, textScale, headline = true)
                IconButton(onClick = { actions.onSpeak(entry.headline, entry.headlineLanguage) }) {
                    Icon(painterResource(R.drawable.ic_ui_volume), stringResource(R.string.speak_word))
                }
            } else {
                entry.derived?.let { Word(it, LANGUAGE.ARAB, textScale) }
                val sections = remember(entry) { entry.sections }
                sections.forEach { section ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                        Text(languageLabel(section.language), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Word(section.text, section.language, textScale)
                    }
                }
            }
        }
    }
}

@Composable
private fun Word(text: String, language: LANGUAGE, textScale: Float, headline: Boolean = false) {
    val script = MyKamusTheme.script
    val style = when {
        language == LANGUAGE.ARAB -> (if (headline) script.arabicHeadword else script.arabicBody).merge(TextStyle(textDirection = TextDirection.Rtl))
        headline -> script.latinHeadword
        else -> MaterialTheme.typography.titleLarge
    }
    Text(text, style = style.scaled(textScale), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
}
