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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.TextButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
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

/** The two-letter tag of the reference design (AR, MY, EN). */
internal fun shortLabel(language: LANGUAGE): String = when (language) {
    LANGUAGE.ARAB -> "AR"
    LANGUAGE.MELAYU -> "MY"
    LANGUAGE.ENGLISH -> "EN"
}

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
            val arabicSection = entry.sections.firstOrNull { it.language == LANGUAGE.ARAB }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Text(
                    highlighted(entry.headline, query, arabic = false, color = match),
                    style = MyKamusTheme.script.latinHeadword.scaled(textScale),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                arabicSection?.let {
                    Text(
                        it.text,
                        style = MyKamusTheme.script.arabicBody.scaled(textScale * 1.15f).merge(RtlStyle),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }
                headlineTrailing()
            }
        }

        val onHeadlineRow = entry.headlineLanguage != LANGUAGE.ARAB
        entry.sections.filterNot { onHeadlineRow && it.language == LANGUAGE.ARAB }.forEach { section ->
            val accent = section.language.accent()
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Surface(shape = CircleShape, color = accent.container, modifier = Modifier.padding(top = Spacing.xs)) {
                    Text(
                        shortLabel(section.language),
                        style = MaterialTheme.typography.labelSmall,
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

/**
 * One search result, laid out like a printed dictionary entry: the searched word first, then each other language under its
 * own small label (Arabic right-aligned in its own script), a hairline, and the actions: favorite and share on the left,
 * "Details" on the right. Tapping anywhere opens the details.
 */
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
    val scheme = MaterialTheme.colorScheme
    val match = MyKamusTheme.extended.searchMatch
    val shape = RoundedCornerShape(18.dp)

    Column(
        modifier
            .fillMaxWidth()
            .shadow(4.dp, shape, ambientColor = scheme.primary, spotColor = scheme.primary)
            .clip(shape)
            .background(scheme.surfaceContainerLowest)
            .clickable(onClick = onOpen),
    ) {
        Column(Modifier.padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.lg, bottom = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            // The searched word, with the matching part marked.
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                EntryLabel(entry.headlineLanguage)
                if (entry.headlineLanguage == LANGUAGE.ARAB) {
                    val text = remember(entry, query, match) {
                        buildAnnotatedString {
                            append(highlighted(entry.headline, query, arabic = true, color = match))
                            entry.derived?.let { withStyle(SpanStyle(color = Color.Unspecified)) { append("  :  $it") } }
                        }
                    }
                    Text(text, style = MyKamusTheme.script.arabicBody.scaled(textScale).merge(RtlStyle), color = scheme.onSurface, modifier = Modifier.fillMaxWidth())
                } else {
                    Text(
                        highlighted(entry.headline, query, arabic = false, color = match),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold).scaled(textScale),
                        color = scheme.onSurface,
                    )
                }
            }
            entry.sections.forEach { section ->
                val accent = section.language.accent()
                val arabic = section.language == LANGUAGE.ARAB
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                    EntryLabel(section.language)
                    Text(
                        section.text,
                        style = (if (arabic) MyKamusTheme.script.arabicBody.merge(RtlStyle) else MaterialTheme.typography.bodyLarge).scaled(textScale),
                        color = if (arabic) scheme.onSurface else accent.accent,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        HorizontalDivider(Modifier.padding(horizontal = Spacing.lg), color = scheme.outlineVariant.copy(alpha = 0.6f))
        Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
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
                    tint = if (bookmarked) MyKamusTheme.extended.favorite else scheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onShare) {
                Icon(painterResource(R.drawable.ic_ui_share), stringResource(R.string.cd_share), tint = scheme.onSurfaceVariant)
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onOpen) {
                Text(stringResource(R.string.details), style = MaterialTheme.typography.labelLarge)
                Icon(painterResource(R.drawable.ic_ui_chevron_right), null, Modifier.padding(start = Spacing.xxs))
            }
        }
    }
}

/** The small caption above a language's text: a coloured dot and the language's name. */
@Composable
private fun EntryLabel(language: LANGUAGE) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Box(Modifier.size(6.dp).background(language.accent().accent, CircleShape))
        Text(languageLabel(language), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
