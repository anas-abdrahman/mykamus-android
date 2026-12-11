package com.mynasmah.mykamus.ui.designsystem.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mynasmah.mykamus.ui.designsystem.LanguageAccent
import com.mynasmah.mykamus.ui.designsystem.Motion
import com.mynasmah.mykamus.ui.designsystem.MyKamusTheme
import com.mynasmah.mykamus.ui.designsystem.Spacing
import com.mynasmah.mykamus.utils.LANGUAGE

/** The accent of [this] language in the current theme. */
@Composable
fun LANGUAGE.accent(): LanguageAccent = when (this) {
    LANGUAGE.ARAB -> MyKamusTheme.extended.arabic
    LANGUAGE.MELAYU -> MyKamusTheme.extended.malay
    LANGUAGE.ENGLISH -> MyKamusTheme.extended.english
}

/** One language as a selectable chip: a coloured dot, the label, and a colour change that animates when it is selected. */
@Composable
fun LanguageChip(
    label: String,
    language: LANGUAGE,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = language.accent()
    val container by animateColorAsState(
        targetValue = if (selected) accent.container else MaterialTheme.colorScheme.surfaceContainerLowest,
        animationSpec = Motion.enter(),
        label = "languageChipContainer",
    )
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
        leadingIcon = {
            Box(Modifier.size(8.dp).background(accent.accent, CircleShape))
        },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            selectedContainerColor = container,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedLabelColor = accent.onContainer,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outlineVariant,
            selectedBorderColor = accent.accent,
        ),
    )
}

/** The three languages in a row: Arabic, Malay, English. The caller supplies the labels (they come from string resources). */
@Composable
fun LanguageChipRow(
    selected: LANGUAGE,
    onSelect: (LANGUAGE) -> Unit,
    labelFor: (LANGUAGE) -> String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().semantics { role = Role.RadioButton },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LANGUAGE.entries.forEach { language ->
            LanguageChip(labelFor(language), language, language == selected, onClick = { onSelect(language) })
        }
    }
}
