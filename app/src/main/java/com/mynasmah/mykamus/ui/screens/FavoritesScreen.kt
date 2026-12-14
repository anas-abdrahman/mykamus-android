package com.mynasmah.mykamus.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.ui.designsystem.MyKamusTheme
import com.mynasmah.mykamus.ui.designsystem.Spacing
import com.mynasmah.mykamus.ui.designsystem.components.LanguageChipRow
import com.mynasmah.mykamus.ui.designsystem.components.PillSearchField
import com.mynasmah.mykamus.ui.designsystem.components.ScreenScaffold
import com.mynasmah.mykamus.ui.home.EntryCard
import com.mynasmah.mykamus.ui.home.languageLabel
import com.mynasmah.mykamus.ui.home.staggeredEntrance
import com.mynasmah.mykamus.utils.LANGUAGE
import kotlinx.coroutines.launch

data class FavoritesUiState(
    val language: LANGUAGE,
    /** What the search field matches. */
    val visible: List<Kamus>,
    /** Every favorite of the language, to tell "none yet" from "none match". */
    val total: Int,
    val searchText: String,
    val bookmarkedIds: Set<Int>,
    val textScale: Float,
)

class FavoritesActions(
    val onBack: () -> Unit,
    val onLanguage: (LANGUAGE) -> Unit,
    val onSearch: (String) -> Unit,
    val onOpen: (Kamus) -> Unit,
    val onSpeak: (String, LANGUAGE) -> Unit,
    val onShare: (Kamus) -> Unit,
    /** Removes the favorite; returns what [onUndo] needs, or null when there was nothing to remove. */
    val onRemove: (Kamus) -> List<Kamus>?,
    val onUndo: (List<Kamus>) -> Unit,
    val onPractise: () -> Unit,
)

/** The favorites of one language: a header with the language and a search field, and the words as cards. A removed favorite can be undone. */
@Composable
fun FavoritesScreen(ui: FavoritesUiState, actions: FavoritesActions, bottomBar: @Composable () -> Unit = {}) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val removedMessage = stringResource(R.string.bookmark_removed)
    val undo = stringResource(R.string.undo)
    val labels = LANGUAGE.entries.associateWith { languageLabel(it) }
    var typed by rememberSaveable { mutableStateOf(ui.searchText) }
    val none = ui.total == 0
    val title = if (none) stringResource(R.string.favorites_title) else stringResource(R.string.bookmarks_count, ui.visible.size)

    ScreenScaffold(
        title = title,
        onBack = actions.onBack,
        snackbar = snackbar,
        actions = {
            if (!none) TextButton(onClick = actions.onPractise) {
                Text(stringResource(R.string.study_start), color = MyKamusTheme.extended.onHero)
            }
        },
        bottomBar = bottomBar,
        header = {
            // The text is kept here as typed: the view model trims it, which would eat a space typed between two words.
            if (!none) PillSearchField(typed, { typed = it; actions.onSearch(it) }, stringResource(R.string.favorites_search_hint))
            LanguageChipRow(
                selected = ui.language,
                onSelect = actions.onLanguage,
                labelFor = { labels.getValue(it) },
                modifier = Modifier.padding(horizontal = Spacing.screenGutter, vertical = Spacing.md),
            )
        },
    ) {
        when {
            none -> EmptyState(R.drawable.ic_ui_favorite, stringResource(R.string.favorites_empty_title), stringResource(R.string.home_card_favorites_sub))
            ui.visible.isEmpty() -> EmptyState(R.drawable.ic_ui_search, stringResource(R.string.favorites_no_match, ui.searchText))
            else -> LazyColumn(
                contentPadding = PaddingValues(horizontal = Spacing.screenGutter, vertical = Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
                modifier = Modifier.fillMaxSize(),
            ) {
                itemsIndexed(ui.visible, key = { _, it -> it.id }) { index, kamus ->
                    EntryCard(
                        kamus = kamus,
                        language = ui.language.text,
                        query = "",
                        bookmarked = true,
                        textScale = ui.textScale,
                        onOpen = { actions.onOpen(kamus) },
                        onSpeak = actions.onSpeak,
                        onShare = { actions.onShare(kamus) },
                        // Every card here is a favorite, so the heart removes it (and the message offers to undo).
                        onBookmarkToggled = {
                            haptic.performHapticFeedback(HapticFeedbackType.ToggleOff)
                            val before = actions.onRemove(kamus)
                            if (before != null) scope.launch {
                                snackbar.currentSnackbarData?.dismiss()
                                val result = snackbar.showSnackbar(removedMessage, undo, duration = SnackbarDuration.Long)
                                if (result == SnackbarResult.ActionPerformed) actions.onUndo(before)
                            }
                        },
                        modifier = Modifier.staggeredEntrance(index),
                    )
                }
            }
        }
    }
}
