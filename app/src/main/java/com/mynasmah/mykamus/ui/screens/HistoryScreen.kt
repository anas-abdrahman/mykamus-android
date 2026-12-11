package com.mynasmah.mykamus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.TextStyle
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.model.History
import com.mynasmah.mykamus.ui.designsystem.Spacing
import com.mynasmah.mykamus.ui.designsystem.components.KamusCard
import com.mynasmah.mykamus.ui.designsystem.components.LanguageChipRow
import com.mynasmah.mykamus.ui.designsystem.components.ScreenScaffold
import com.mynasmah.mykamus.ui.home.languageLabel
import com.mynasmah.mykamus.ui.home.staggeredEntrance
import com.mynasmah.mykamus.utils.LANGUAGE
import kotlinx.coroutines.launch

data class HistoryUiState(val language: LANGUAGE, val items: List<History>)

class HistoryActions(
    val onBack: () -> Unit,
    val onLanguage: (LANGUAGE) -> Unit,
    /** The user picked a past search: the home screen searches it again. */
    val onPick: (History) -> Unit,
    val onRemove: (History) -> List<History>,
    val onClear: () -> List<History>,
    val onUndo: (List<History>) -> Unit,
)

/** The searches of one language, newest first. Removing one, or clearing all, can be undone. */
@Composable
fun HistoryScreen(ui: HistoryUiState, actions: HistoryActions, bottomBar: @Composable () -> Unit = {}) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val undo = stringResource(R.string.undo)
    val itemRemoved = stringResource(R.string.history_item_removed)
    val cleared = stringResource(R.string.history_cleared)
    val labels = LANGUAGE.entries.associateWith { languageLabel(it) }
    val empty = ui.items.isEmpty()

    fun offerUndo(message: String, before: List<History>) = scope.launch {
        snackbar.currentSnackbarData?.dismiss()
        if (snackbar.showSnackbar(message, undo, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) actions.onUndo(before)
    }

    ScreenScaffold(
        title = if (empty) stringResource(R.string.history_title) else stringResource(R.string.history_count, ui.items.size),
        onBack = actions.onBack,
        snackbar = snackbar,
        bottomBar = bottomBar,
        actions = {
            if (!empty) {
                TextButton(onClick = { offerUndo(cleared, actions.onClear()) }) {
                    Text(stringResource(R.string.history_remove_all), color = com.mynasmah.mykamus.ui.designsystem.MyKamusTheme.extended.onHero)
                }
            }
        },
        header = {
            LanguageChipRow(
                selected = ui.language,
                onSelect = actions.onLanguage,
                labelFor = { labels.getValue(it) },
                modifier = Modifier.padding(horizontal = Spacing.screenGutter, vertical = Spacing.sm),
            )
        },
    ) {
        if (empty) {
            EmptyState(R.drawable.ic_ui_history, stringResource(R.string.history_empty_title), stringResource(R.string.history_empty))
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = Spacing.screenGutter, vertical = Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                modifier = Modifier.fillMaxSize(),
            ) {
                itemsIndexed(ui.items, key = { _, it -> "${it.id}:${it.text}" }) { index, entry ->
                    KamusCard(Modifier.fillMaxWidth().staggeredEntrance(index), onClick = { actions.onPick(entry) }) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Icon(painterResource(R.drawable.ic_ui_history), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                entry.text.orEmpty(),
                                style = MaterialTheme.typography.titleMedium.merge(
                                    TextStyle(textDirection = if (ui.language == LANGUAGE.ARAB) TextDirection.Rtl else TextDirection.Content)
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f).padding(horizontal = Spacing.md),
                            )
                            IconButton(onClick = { offerUndo(itemRemoved, actions.onRemove(entry)) }) {
                                Icon(painterResource(R.drawable.ic_ui_close), stringResource(R.string.cd_remove_history_item), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
