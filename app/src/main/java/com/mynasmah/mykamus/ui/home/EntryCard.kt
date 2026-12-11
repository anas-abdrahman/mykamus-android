package com.mynasmah.mykamus.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import com.mynasmah.mykamus.ui.designsystem.Motion
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.ui.designsystem.MyKamusTheme
import com.mynasmah.mykamus.ui.designsystem.Spacing
import com.mynasmah.mykamus.ui.designsystem.components.KamusCard
import com.mynasmah.mykamus.ui.designsystem.components.accent
import com.mynasmah.mykamus.utils.LANGUAGE

@Composable
fun languageLabel(language: LANGUAGE): String = stringResource(
    when (language) {
        LANGUAGE.ARAB -> R.string.tab_arab
        LANGUAGE.MELAYU -> R.string.tab_melayu
        LANGUAGE.ENGLISH -> R.string.tab_english
    }
)

internal fun TextStyle.scaled(scale: Float): TextStyle = copy(
    fontSize = if (fontSize == TextUnit.Unspecified) fontSize else fontSize * scale,
    lineHeight = if (lineHeight == TextUnit.Unspecified) lineHeight else lineHeight * scale,
)

/** Arabic text is right to left and read from the right; Latin text from the left. */
private val RtlStyle = TextStyle(textDirection = TextDirection.Rtl, textAlign = TextAlign.Start)

/** The words of one entry, in the language [language] that was searched; the word that matches [query] is marked. */
@Composable
fun EntryContent(
    kamus: Kamus,
    language: String,
    query: String,
    textScale: Float,
    modifier: Modifier = Modifier,
    /** Shown at the end of the headline line (the pronounce, share and favorite buttons of a result). */
    headlineTrailing: @Composable () -> Unit = {},
) {
    val entry = remember(kamus, language) { EntryText.of(kamus, language) }
    val match = MyKamusTheme.extended.searchMatch
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        if (entry.headlineLanguage == LANGUAGE.ARAB) {
            val text = remember(entry, query, match, quiet) {
                buildAnnotatedString {
                    append(highlighted(entry.headline, query, arabic = true, color = match))
                    entry.derived?.let { withStyle(SpanStyle(color = quiet)) { append("  :  $it") } }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                headlineTrailing()
                Text(
                    text,
                    style = MyKamusTheme.script.arabicHeadword.scaled(textScale).merge(RtlStyle),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    highlighted(entry.headline, query, arabic = false, color = match),
                    style = MyKamusTheme.script.latinHeadword.scaled(textScale),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                headlineTrailing()
            }
        }

        entry.sections.forEach { section ->
            val accent = section.language.accent()
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Surface(shape = CircleShape, color = accent.container, modifier = Modifier.padding(top = Spacing.xs)) {
                    Text(
                        languageLabel(section.language),
                        style = MaterialTheme.typography.labelMedium,
                        color = accent.onContainer,
                        modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xxs),
                    )
                }
                val arabic = section.language == LANGUAGE.ARAB
                Text(
                    section.text,
                    style = (if (arabic) MyKamusTheme.script.arabicBody.merge(RtlStyle) else MaterialTheme.typography.bodyLarge).scaled(textScale),
                    color = if (arabic) MaterialTheme.colorScheme.onSurface else accent.accent,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** One search result: the entry, with pronounce, favorite and share on the end of the headline row. Tapping it opens the details. */
@Composable
fun EntryCard(
    kamus: Kamus,
    language: String,
    query: String,
    bookmarked: Boolean,
    textScale: Float,
    onOpen: () -> Unit,
    onSpeak: (text: String, language: LANGUAGE) -> Unit,
    onShare: () -> Unit,
    onBookmarkToggled: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val entry = remember(kamus, language) { EntryText.of(kamus, language) }
    // A short word has its buttons on the headline line; a long one gets the whole line, and the buttons go below the card's text.
    val longHeadline = entry.headline.length > LONG_HEADLINE
    val actionRow: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onSpeak(speakable(kamus, entry), entry.headlineLanguage) }) {
                Icon(painterResource(R.drawable.ic_ui_volume), stringResource(R.string.speak_word), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onShare) {
                Icon(painterResource(R.drawable.ic_ui_share), stringResource(R.string.cd_share), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // The heart pops when it becomes a favorite (not when a list that already has it is drawn).
            val pop = remember { Animatable(1f) }
            var drawnOnce by remember { mutableStateOf(false) }
            LaunchedEffect(bookmarked) {
                if (bookmarked && drawnOnce) {
                    pop.snapTo(0.5f)
                    pop.animateTo(1f, Motion.bouncy())
                }
                drawnOnce = true
            }
            IconButton(onClick = { onBookmarkToggled(!bookmarked) }) {
                Icon(
                    modifier = Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value },
                    painter = painterResource(if (bookmarked) R.drawable.ic_ui_favorite_filled else R.drawable.ic_ui_favorite),
                    contentDescription = stringResource(if (bookmarked) R.string.cd_remove_favorite else R.string.cd_favorite),
                    tint = if (bookmarked) MyKamusTheme.extended.favorite else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    KamusCard(modifier = modifier.fillMaxWidth(), onClick = onOpen) {
        EntryContent(kamus, language, query, textScale, headlineTrailing = if (longHeadline) ({}) else actionRow)
        if (longHeadline) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { actionRow() }
    }
}

private const val LONG_HEADLINE = 18

/** The text the pronounce button reads: the headline word alone (not its Arabic forms after the colon). */
private fun speakable(kamus: Kamus, entry: EntryText): String =
    if (entry.headlineLanguage == LANGUAGE.ARAB) kamus.arab_1.orEmpty() else entry.headline

