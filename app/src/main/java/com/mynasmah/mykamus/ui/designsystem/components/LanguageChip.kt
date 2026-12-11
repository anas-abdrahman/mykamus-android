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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.fillMaxSize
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
    // One blue for every language: the languages are told apart by their names, not by a colour each.
    LANGUAGE.ARAB, LANGUAGE.MELAYU, LANGUAGE.ENGLISH -> MyKamusTheme.extended.malay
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

/**
 * The three languages as one sliding segmented control: a pill of the selected language's colour glides under the labels
 * when the selection changes (by tap, or by swiping the content below).
 */
@Composable
fun LanguageChipRow(
    selected: LANGUAGE,
    onSelect: (LANGUAGE) -> Unit,
    labelFor: (LANGUAGE) -> String,
    modifier: Modifier = Modifier,
    /** Inside another card (the dock): no shadow of its own, and a tinted track instead of a white one. */
    flat: Boolean = false,
) {
    val entries = LANGUAGE.entries
    val index = entries.indexOf(selected)
    val accent = selected.accent()
    val indicatorColor by animateColorAsState(accent.accent, Motion.enter(), label = "segmentColor")
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(26.dp)

    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(52.dp)
            .then(if (flat) Modifier else Modifier.shadow(4.dp, shape, ambientColor = MaterialTheme.colorScheme.primary, spotColor = MaterialTheme.colorScheme.primary))
            .background(if (flat) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest, shape)
            .padding(4.dp)
            .semantics { role = Role.RadioButton },
    ) {
        val segment = maxWidth / entries.size
        val offset by androidx.compose.animation.core.animateDpAsState(segment * index, Motion.smooth(), label = "segmentOffset")
        Box(
            Modifier
                .offset(x = offset)
                .width(segment)
                .fillMaxHeight()
                .background(indicatorColor, androidx.compose.foundation.shape.RoundedCornerShape(22.dp)),
        )
        Row(Modifier.fillMaxSize()) {
            entries.forEach { language ->
                val on = language == selected
                val textColor by animateColorAsState(
                    if (on) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    Motion.enter(),
                    label = "segmentText",
                )
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(22.dp))
                        .clickable { onSelect(language) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(labelFor(language), style = MaterialTheme.typography.titleSmall, color = textColor)
                }
            }
        }
    }
}
