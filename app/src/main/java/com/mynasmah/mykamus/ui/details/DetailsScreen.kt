package com.mynasmah.mykamus.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.ui.designsystem.MyKamusTheme
import com.mynasmah.mykamus.ui.designsystem.Spacing
import com.mynasmah.mykamus.ui.designsystem.components.KamusCard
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
)

class DetailsActions(
    val onBack: () -> Unit,
    val onBookmark: (Boolean) -> Unit,
    val onShare: () -> Unit,
    val onBigger: () -> Unit,
    val onSmaller: () -> Unit,
    val onSpeak: (text: String, language: LANGUAGE) -> Unit,
    val onCopy: (String) -> Unit,
)

private const val COPIED_MILLIS = 1400L

private val RtlStyle = TextStyle(textDirection = TextDirection.Rtl, textAlign = TextAlign.Start)

/**
 * One word with its meanings, as a premium screen: the Arabic word large on a gradient header, the Malay and English
 * meanings as cards (tap one to copy it, or pronounce it), and Favorite and Share at the bottom. Stateless.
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
    val added = stringResource(R.string.bookmark_added)
    val removed = stringResource(R.string.bookmark_removed)
    val copiedMessage = stringResource(R.string.copied_to_clipboard)

    fun say(text: String) = scope.launch {
        snackbar.currentSnackbarData?.dismiss()
        snackbar.showSnackbar(text)
    }

    val toggleFavorite = {
        val now = !ui.bookmarked
        haptic.performHapticFeedback(if (now) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
        actions.onBookmark(now)
        say(if (now) added else removed)
        Unit
    }

    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Hero(ui, entry, actions)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.screenGutter),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                entry.sections.forEachIndexed { index, section ->
                    MeaningCard(
                        section = section,
                        textScale = ui.textScale,
                        actions = actions,
                        onCopied = { say(copiedMessage) },
                        modifier = Modifier.staggeredEntrance(index),
                    )
                }
                Row(Modifier.fillMaxWidth().padding(top = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    if (ui.bookmarked) {
                        FilledTonalButton(onClick = toggleFavorite, modifier = Modifier.weight(1f)) {
                            Icon(painterResource(R.drawable.ic_ui_favorite_filled), null, tint = MyKamusTheme.extended.favorite)
                            Text(stringResource(R.string.cd_remove_favorite), Modifier.padding(start = Spacing.sm))
                        }
                    } else {
                        Button(onClick = toggleFavorite, modifier = Modifier.weight(1f)) {
                            Icon(painterResource(R.drawable.ic_ui_favorite), null)
                            Text(stringResource(R.string.cd_favorite), Modifier.padding(start = Spacing.sm))
                        }
                    }
                    FilledTonalButton(onClick = actions.onShare, modifier = Modifier.weight(1f)) {
                        Icon(painterResource(R.drawable.ic_ui_share), null)
                        Text(stringResource(R.string.cd_share), Modifier.padding(start = Spacing.sm))
                    }
                }
                Spacer(Modifier.height(Spacing.lg))
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = Spacing.sm))
        }
        Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))) {
            bottomBar()
        }
    }
}

@Composable
private fun Hero(ui: DetailsUiState, entry: EntryText, actions: DetailsActions) {
    val colors = MyKamusTheme.extended
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .background(Brush.linearGradient(listOf(colors.heroStart, colors.heroEnd)))
            .drawBehind {
                drawCircle(Color.White.copy(alpha = 0.07f), radius = size.width * 0.45f, center = Offset(size.width * 0.95f, size.height * 0.05f))
                drawCircle(Color.White.copy(alpha = 0.05f), radius = size.width * 0.32f, center = Offset(size.width * 0.05f, size.height * 0.95f))
            }
    ) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(bottom = Spacing.xl)
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = actions.onBack) {
                    Icon(painterResource(R.drawable.ic_ui_arrow_back), stringResource(R.string.cd_back), tint = colors.onHero)
                }
                Text(
                    stringResource(R.string.details_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onHero,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                IconButton(onClick = actions.onSmaller) {
                    Text("A−", style = MaterialTheme.typography.titleMedium, color = colors.onHero)
                }
                IconButton(onClick = actions.onBigger) {
                    Text("A+", style = MaterialTheme.typography.titleLarge, color = colors.onHero)
                }
            }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.xl, vertical = Spacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    entry.headline,
                    style = MyKamusTheme.script.arabicHeadword.scaled(ui.textScale * 1.35f).merge(RtlStyle),
                    color = colors.onHero,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                entry.derived?.let {
                    Text(
                        it,
                        style = MyKamusTheme.script.arabicBody.scaled(ui.textScale).merge(RtlStyle),
                        color = colors.onHero.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                FilledTonalIconButton(
                    onClick = { actions.onSpeak(ui.kamus.arab_1.orEmpty(), LANGUAGE.ARAB) },
                    modifier = Modifier.padding(top = Spacing.md),
                ) {
                    Icon(painterResource(R.drawable.ic_ui_volume), stringResource(R.string.speak_word))
                }
            }
        }
    }
}

/** One meaning: the language tag, the words, and what can be done with them (pronounce, copy). Tapping the card copies the words. */
@Composable
private fun MeaningCard(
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
    KamusCard(
        modifier = modifier.fillMaxWidth(),
        onClick = {
            actions.onCopy(section.text)
            copied = true
            onCopied()
        },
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
                modifier = Modifier.padding(horizontal = Spacing.sm),
            )
        }
        Text(
            section.text,
            style = MaterialTheme.typography.headlineSmall.scaled(textScale),
            color = accent.accent,
            modifier = Modifier.padding(top = Spacing.sm),
        )
    }
}
