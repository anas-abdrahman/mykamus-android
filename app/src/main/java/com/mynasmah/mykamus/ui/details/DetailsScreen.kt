package com.mynasmah.mykamus.ui.details

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.CardDefaults
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.TextButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import com.mynasmah.mykamus.ui.designsystem.Motion
import androidx.compose.ui.unit.dp
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.data.online.RelatedWord
import com.mynasmah.mykamus.ui.designsystem.MyKamusTheme
import com.mynasmah.mykamus.ui.designsystem.heroBackground
import com.mynasmah.mykamus.ui.designsystem.Spacing
import com.mynasmah.mykamus.ui.designsystem.components.accent
import com.mynasmah.mykamus.ui.home.EntryText
import com.mynasmah.mykamus.ui.home.languageLabel
import com.mynasmah.mykamus.ui.home.scaled
import com.mynasmah.mykamus.ui.home.staggeredEntrance
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.LANGUAGE
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Everything the details screen draws. */
data class DetailsUiState(
    val kamus: Kamus,
    val bookmarked: Boolean,
    /** Scales the text with the A- / A+ buttons (1 = the default size). */
    val textScale: Float,
    val report: ReportStatus = ReportStatus.IDLE,
    /** Words a person has verified as related to this one. */
    val related: List<RelatedWord> = emptyList(),
    /** The website takes suggestions for this word. */
    val canSuggest: Boolean = false,
)

/** Where a "something is wrong with this word" message stands. */
enum class ReportStatus { IDLE, SENDING, SENT, FAILED }

class DetailsActions(
    val onBack: () -> Unit,
    val onBookmark: (Boolean) -> Unit,
    val onShare: () -> Unit,
    val onBigger: () -> Unit,
    val onSmaller: () -> Unit,
    val onSpeak: (text: String, language: LANGUAGE) -> Unit,
    val onCopy: (String) -> Unit,
    val onReport: (String) -> Unit = {},
    val onShareImage: () -> Unit = {},
    val onSuggest: () -> Unit = {},
    val onOpenWord: (Kamus) -> Unit = {},
)

private const val COPIED_MILLIS = 1400L

private val RtlStyle = TextStyle(textDirection = TextDirection.Rtl, textAlign = TextAlign.Start)

/**
 * One word with its meanings: a page wash with a top bar, then ONE card (the Arabic word on a soft blue band, the Malay and English
 * meanings below it, tap one to copy it or pronounce it), and Share and Copy pinned at the bottom. Stateless.
 */
@Composable
fun DetailsScreen(
    ui: DetailsUiState,
    actions: DetailsActions,
    modifier: Modifier = Modifier,
    bottomBar: @Composable () -> Unit = {},
) {
    val entry = remember(ui.kamus) { EntryText.of(ui.kamus, Constants.AR) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val colors = MyKamusTheme.extended
    val added = stringResource(R.string.bookmark_added)
    val removed = stringResource(R.string.bookmark_removed)
    val copiedMessage = stringResource(R.string.copied_to_clipboard)

    fun say(text: String) = scope.launch {
        snackbar.currentSnackbarData?.dismiss()
        snackbar.showSnackbar(text)
    }

    val arabicText = remember(entry) { entry.headline + (entry.derived?.let { " : $it" } ?: "") }

    val toggleFavorite = {
        val now = !ui.bookmarked
        haptic.performHapticFeedback(if (now) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
        actions.onBookmark(now)
        say(if (now) added else removed)
        Unit
    }

    Column(
        modifier.fillMaxSize().background(Brush.verticalGradient(listOf(colors.heroStart, lerp(colors.heroStart, colors.pageBottom, 0.55f), colors.pageBottom))),
    ) {
        TopBar(actions)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.screenGutter, vertical = Spacing.md),
            ) {
                val cardShape = RoundedCornerShape(24.dp)
                val glow = Color(0xFF052A66)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .popIn(0, fromScale = 0.94f, rise = 56.dp, fade = false)
                        .shadow(22.dp, cardShape, ambientColor = glow.copy(alpha = 0.85f), spotColor = glow)
                        // After the shadow: it clips to the card's bounds, and must not cut the shadow.
                        .animateContentSize(Motion.smooth()),
                    shape = cardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    WordBand(ui, entry, actions, toggleFavorite, onCopy = { actions.onCopy(arabicText); say(copiedMessage) })
                    entry.sections.forEachIndexed { index, section ->
                        if (index > 0) HorizontalDivider(Modifier.padding(horizontal = Spacing.lg), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        MeaningRow(section, ui.textScale, actions, onCopied = { say(copiedMessage) }, modifier = Modifier.popIn(420L + index * 130L, fromScale = 0.97f, rise = 28.dp))
                    }
                }
                if (ui.related.isNotEmpty()) RelatedCard(ui.related, actions.onOpenWord)
                Spacer(Modifier.height(Spacing.md))
                TextButton(onClick = actions.onShareImage, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(stringResource(R.string.share_picture), color = MyKamusTheme.extended.onHero)
                }
                if (ui.canSuggest) {
                    TextButton(onClick = actions.onSuggest, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text(stringResource(R.string.suggest_correction), color = MyKamusTheme.extended.onHero)
                    }
                }
                ReportMistake(ui.report, actions.onReport, Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(Spacing.lg))
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = Spacing.sm))
        }
        Row(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = Spacing.screenGutter, vertical = Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Button(onClick = actions.onShare, modifier = Modifier.weight(1f).height(52.dp).popIn(620, fromScale = 0.9f, rise = 28.dp)) {
                Icon(painterResource(R.drawable.ic_ui_share), null, Modifier.size(20.dp))
                Text(stringResource(R.string.cd_share), Modifier.padding(start = Spacing.sm))
            }
            FilledTonalButton(
                onClick = {
                    actions.onCopy((listOf(arabicText) + entry.sections.map { it.text }).joinToString("\n"))
                    say(copiedMessage)
                },
                modifier = Modifier.weight(1f).height(52.dp).popIn(720, fromScale = 0.9f, rise = 28.dp),
            ) {
                Icon(painterResource(R.drawable.ic_ui_copy), null, Modifier.size(20.dp))
                Text(stringResource(R.string.cd_copy_all), Modifier.padding(start = Spacing.sm))
            }
        }
        Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))) {
            bottomBar()
        }
    }
}

/** The verified related words, each with what it is to the word above: its feminine form, a synonym and so on. */
@Composable
private fun RelatedCard(related: List<RelatedWord>, onOpen: (Kamus) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.md),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    ) {
        Text(
            stringResource(R.string.related_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(Spacing.lg),
        )
        related.forEach { (relation, word) ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(word.toKamus()) }.padding(horizontal = Spacing.lg, vertical = Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(relationName(relation)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(word.malay.ifEmpty { word.english }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                // The whole headword: a phrase keeps its second part.
                Text(
                    listOf(word.arabic, word.form).filter { it.isNotBlank() }.joinToString(" "),
                    style = MyKamusTheme.script.arabicHeadword.scaled(0.6f).merge(RtlStyle),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

private fun relationName(relation: String): Int = when (relation) {
    "synonym" -> R.string.relation_synonym
    "antonym" -> R.string.relation_antonym
    "feminine" -> R.string.relation_feminine
    "masculine" -> R.string.relation_masculine
    "plural" -> R.string.relation_plural
    "singular" -> R.string.relation_singular
    "derived" -> R.string.relation_derived
    "source" -> R.string.relation_source
    "broader" -> R.string.relation_broader
    "narrower" -> R.string.relation_narrower
    "collocation" -> R.string.relation_collocation
    else -> R.string.relation_other
}

/** Lets the reader say that something looks wrong with the word. Nothing about the reader is sent. */
@Composable
private fun ReportMistake(status: ReportStatus, onSend: (String) -> Unit, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf("") }
    val onHero = MyKamusTheme.extended.onHero

    if (status == ReportStatus.SENT) {
        Text(stringResource(R.string.report_thanks), style = MaterialTheme.typography.bodyMedium, color = onHero, textAlign = TextAlign.Center, modifier = modifier)
        return
    }

    TextButton(onClick = { open = true }, modifier = modifier) {
        Text(stringResource(R.string.report_open), color = onHero)
    }

    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(R.string.report_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it.take(REPORT_LENGTH) },
                        placeholder = { Text(stringResource(R.string.report_hint)) },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (status == ReportStatus.FAILED) {
                        Text(stringResource(R.string.report_failed), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onSend(message) }, enabled = message.isNotBlank() && status != ReportStatus.SENDING) {
                    Text(stringResource(if (status == ReportStatus.SENDING) R.string.report_sending else R.string.report_send))
                }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.offline_cancel)) } },
        )
    }
}

/** The website accepts this many characters. */
private const val REPORT_LENGTH = 500

@Composable
private fun TopBar(actions: DetailsActions) {
    val colors = MyKamusTheme.extended
    Row(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(start = Spacing.sm, end = Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = actions.onBack) {
            Icon(painterResource(R.drawable.ic_ui_arrow_back), stringResource(R.string.cd_back), tint = colors.onHero)
        }
        Text(
            stringResource(R.string.details_title),
            style = MaterialTheme.typography.titleLarge,
            color = colors.onHero,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        Surface(shape = CircleShape, color = colors.onHero.copy(alpha = 0.10f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = actions.onSmaller, contentPadding = PaddingValues(horizontal = Spacing.md)) {
                    Text("A\u2212", style = MaterialTheme.typography.titleMedium, color = colors.onHero)
                }
                TextButton(onClick = actions.onBigger, contentPadding = PaddingValues(horizontal = Spacing.md)) {
                    Text("A+", style = MaterialTheme.typography.titleMedium, color = colors.onHero)
                }
            }
        }
    }
}

/** The top of the card: the Arabic word (and its other forms) on a soft blue band; tap it to copy. Pronounce and Save below. */
@Composable
private fun WordBand(ui: DetailsUiState, entry: EntryText, actions: DetailsActions, onToggleFavorite: () -> Unit, onCopy: () -> Unit) {
    val colors = MyKamusTheme.extended
    val accent = Constants.AR.let { LANGUAGE.ARAB.accent() }
    val band = Brush.linearGradient(listOf(colors.heroStart, colors.heroEnd.copy(alpha = 0.55f).compositeOver(colors.heroStart)))
    val scope = rememberCoroutineScope()

    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(COPIED_MILLIS)
            copied = false
        }
    }
    val checkScale by animateFloatAsState(if (copied) 1.3f else 1f, Motion.bouncy(), label = "arabicCheck")

    // A light sheen sweeps across the band once the card has landed.
    val sheen = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(650)
        sheen.animateTo(1f, tween(1000, easing = Motion.Emphasized))
    }

    // The heart bursts when the word is saved (not when the screen opens already saved).
    val heart = remember { Animatable(1f) }
    var firstBookmark by remember { mutableStateOf(true) }
    LaunchedEffect(ui.bookmarked) {
        if (!firstBookmark && ui.bookmarked) {
            heart.animateTo(1.7f, tween(90))
            heart.animateTo(1f, spring(dampingRatio = 0.28f, stiffness = 380f))
        }
        firstBookmark = false
    }
    val speaker = remember { Animatable(1f) }

    Column(
        Modifier
            .fillMaxWidth()
            .background(band)
            .drawWithContent {
                drawContent()
                val p = sheen.value
                if (p > 0.001f && p < 0.999f) {
                    val w = size.width
                    val x = -w * 0.5f + p * w * 2f
                    drawRect(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent),
                            startX = x,
                            endX = x + w * 0.5f,
                        ),
                    )
                }
            }
            .clickable { copied = true; onCopy() }
            .padding(horizontal = Spacing.lg, vertical = Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().popIn(180, fromScale = 0.8f, rise = 10.dp)) {
            Surface(shape = CircleShape, color = accent.container, modifier = Modifier.align(Alignment.Center)) {
                Text(
                    languageLabel(LANGUAGE.ARAB),
                    style = MaterialTheme.typography.labelLarge,
                    color = accent.onContainer,
                    modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs),
                )
            }
            Icon(
                painterResource(if (copied) R.drawable.ic_ui_check_circle else R.drawable.ic_ui_copy),
                contentDescription = stringResource(R.string.cd_copy_all),
                tint = if (copied) colors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterEnd).graphicsLayer { scaleX = checkScale; scaleY = checkScale },
            )
        }
        // The word and its other form on ONE line ("word : form"), as in the result cards.
        val line = buildAnnotatedString {
            append(entry.headline)
            entry.derived?.let {
                withStyle(SpanStyle(color = colors.onHero.copy(alpha = 0.55f))) { append("  :  ") }
                withStyle(SpanStyle(color = colors.onHero.copy(alpha = 0.85f))) { append(it) }
            }
        }
        Text(
            line,
            style = MyKamusTheme.script.arabicHeadword.scaled(ui.textScale * 0.8f).merge(RtlStyle),
            color = colors.onHero,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.md).popIn(280, fromScale = 0.55f, rise = 0.dp),
        )
        Row(Modifier.padding(top = Spacing.lg), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            FilledTonalButton(
                onClick = {
                    actions.onSpeak(ui.kamus.arab_1.orEmpty(), LANGUAGE.ARAB)
                    scope.launch {
                        speaker.animateTo(1.5f, tween(90))
                        speaker.animateTo(1f, spring(dampingRatio = 0.3f, stiffness = 400f))
                    }
                },
                modifier = Modifier.popIn(380, fromScale = 0.85f, rise = 18.dp),
            ) {
                Icon(painterResource(R.drawable.ic_ui_volume), null, Modifier.size(20.dp).graphicsLayer { scaleX = speaker.value; scaleY = speaker.value })
                Text(stringResource(R.string.speak_word), Modifier.padding(start = Spacing.sm))
            }
            FilledTonalButton(onClick = onToggleFavorite, modifier = Modifier.popIn(460, fromScale = 0.85f, rise = 18.dp)) {
                Icon(
                    painterResource(if (ui.bookmarked) R.drawable.ic_ui_favorite_filled else R.drawable.ic_ui_favorite),
                    null,
                    Modifier.size(20.dp).graphicsLayer { scaleX = heart.value; scaleY = heart.value },
                    tint = if (ui.bookmarked) colors.favorite else LocalContentColor.current,
                )
                Text(
                    stringResource(if (ui.bookmarked) R.string.details_saved else R.string.details_save),
                    Modifier.padding(start = Spacing.sm),
                )
            }
        }
    }
}

/** One meaning inside the card: the language pill, the words, pronounce and copy. Tapping the row copies the words. */
@Composable
private fun MeaningRow(
    section: EntryText.Section,
    textScale: Float,
    actions: DetailsActions,
    onCopied: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = section.language.accent()
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(COPIED_MILLIS)
            copied = false
        }
    }
    val flash by animateFloatAsState(if (copied) 0.55f else 0f, tween(320), label = "copyFlash")
    val checkScale by animateFloatAsState(if (copied) 1.35f else 1f, Motion.bouncy(), label = "copyCheck")
    Column(
        modifier
            .fillMaxWidth()
            .background(accent.container.copy(alpha = flash))
            .clickable {
                actions.onCopy(section.text)
                copied = true
                onCopied()
            }
            .padding(Spacing.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = accent.container) {
                Text(
                    languageLabel(section.language),
                    style = MaterialTheme.typography.labelLarge,
                    color = accent.onContainer,
                    modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs),
                )
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { actions.onSpeak(section.text, section.language) }) {
                Icon(painterResource(R.drawable.ic_ui_volume), stringResource(R.string.speak_word), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                painterResource(if (copied) R.drawable.ic_ui_check_circle else R.drawable.ic_ui_copy),
                contentDescription = null,
                tint = if (copied) MyKamusTheme.extended.success else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.sm).graphicsLayer { scaleX = checkScale; scaleY = checkScale },
            )
        }
        Text(
            section.text,
            style = MaterialTheme.typography.titleLarge.scaled(textScale),
            color = accent.accent,
            modifier = Modifier.padding(top = Spacing.sm),
        )
    }
}

/** Springs in after [delayMs]: scales up from [fromScale], rises [rise] and fades in, with a hint of overshoot. */
private fun Modifier.popIn(delayMs: Long, fromScale: Float = 0.85f, rise: Dp = 20.dp, fade: Boolean = true): Modifier = composed {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(delayMs)
        shown = true
    }
    val p by animateFloatAsState(
        if (shown) 1f else 0f,
        spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow),
        label = "popIn",
    )
    graphicsLayer {
        // The card itself does not fade (fade = false): a faded layer is drawn off-screen and would clip its shadow to a rectangle.
        alpha = if (fade) p.coerceIn(0f, 1f) else 1f
        val scale = fromScale + (1f - fromScale) * p
        scaleX = scale
        scaleY = scale
        translationY = (1f - p) * rise.toPx()
    }
}
