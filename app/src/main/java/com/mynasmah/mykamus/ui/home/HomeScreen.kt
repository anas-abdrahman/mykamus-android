package com.mynasmah.mykamus.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.mynasmah.mykamus.ui.designsystem.shimmer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.ui.designsystem.Motion
import com.mynasmah.mykamus.ui.designsystem.MyKamusTheme
import com.mynasmah.mykamus.ui.designsystem.Spacing
import com.mynasmah.mykamus.ui.designsystem.components.KamusCard
import com.mynasmah.mykamus.ui.designsystem.components.LanguageChipRow
import com.mynasmah.mykamus.ui.designsystem.components.SectionHeader
import com.mynasmah.mykamus.ui.view.home.SearchUi
import com.mynasmah.mykamus.ui.view.home.messageRes
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.LANGUAGE
import kotlinx.coroutines.launch

/**
 * The home screen of the redesign: a gradient header with the search field and language selector floating in it, over
 * either the start page (word of the day, recent searches, shortcuts) or the result of the last search. Stateless: [ui] is
 * drawn, [actions] are reported. [bottomBar] is where the ad banner goes.
 */
@Composable
fun HomeScreen(
    ui: HomeUiState,
    actions: HomeActions,
    modifier: Modifier = Modifier,
    bottomBar: @Composable () -> Unit = {},
) {
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val haptic = LocalHapticFeedback.current

    ModalNavigationDrawer(
        drawerState = drawer,
        modifier = modifier,
        drawerContent = {
            HomeDrawer { destination ->
                scope.launch { drawer.close() }
                actions.onNavigate(destination)
            }
        },
    ) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Hero(
                ui = ui,
                actions = actions,
                onMenu = { scope.launch { drawer.open() } },
                onLanguage = {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    actions.onLanguage(it)
                },
            )
            val added = stringResource(R.string.bookmark_added)
            val removed = stringResource(R.string.bookmark_removed)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                HomeContent(ui, actions) { kamus, nowStarred ->
                    haptic.performHapticFeedback(if (nowStarred) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                    actions.onBookmark(kamus, nowStarred)
                    scope.launch {
                        snackbar.currentSnackbarData?.dismiss()
                        snackbar.showSnackbar(if (nowStarred) added else removed)
                    }
                }
                SuggestionsPopup(ui, actions)
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = Spacing.sm))
            }
            Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))) {
                bottomBar()
            }
        }
    }
}

/** The gradient header: menu and settings, the title (large on the start page, small over results), the search field and the languages. */
@Composable
private fun Hero(ui: HomeUiState, actions: HomeActions, onMenu: () -> Unit, onLanguage: (LANGUAGE) -> Unit) {
    val colors = MyKamusTheme.extended
    val idle = ui.search == SearchUi.Idle
    val labels = LANGUAGE.entries.associateWith { languageLabel(it) }

    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .background(Brush.linearGradient(listOf(colors.heroStart, colors.heroEnd)))
            .drawBehind {
                // Two faint rings: depth without a picture.
                drawCircle(Color.White.copy(alpha = 0.07f), radius = size.width * 0.45f, center = Offset(size.width * 0.95f, size.height * 0.05f))
                drawCircle(Color.White.copy(alpha = 0.05f), radius = size.width * 0.32f, center = Offset(size.width * 0.05f, size.height * 0.95f))
            }
    ) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(bottom = Spacing.lg)
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onMenu) {
                    Icon(painterResource(R.drawable.ic_ui_menu), stringResource(R.string.cd_menu), tint = colors.onHero)
                }
                // The small title fades in as the large one on the start page goes away.
                val titleAlpha by animateFloatAsState(if (idle) 0f else 1f, Motion.enter(), label = "heroTitle")
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onHero,
                    modifier = Modifier.weight(1f).graphicsLayer { alpha = titleAlpha }.semantics { heading() },
                )
                IconButton(onClick = { actions.onNavigate(HomeDestination.SETTINGS) }) {
                    Icon(painterResource(R.drawable.ic_ui_settings), stringResource(R.string.settings), tint = colors.onHero)
                }
            }
            AnimatedVisibility(
                visible = idle,
                enter = fadeIn(Motion.enter()) + expandVertically(Motion.enter()),
                exit = fadeOut(Motion.exit()) + shrinkVertically(Motion.exit()),
            ) {
                Column(Modifier.padding(horizontal = Spacing.screenGutter + Spacing.xs, vertical = Spacing.sm)) {
                    Text(
                        stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displaySmall,
                        color = colors.onHero,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        stringResource(R.string.home_greeting_sub),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onHero.copy(alpha = 0.8f),
                    )
                }
            }
            Spacer(Modifier.height(Spacing.sm))
            SearchField(ui, actions)
            LanguageChipRow(
                selected = ui.language,
                onSelect = onLanguage,
                labelFor = { labels.getValue(it) },
                modifier = Modifier.padding(horizontal = Spacing.screenGutter, vertical = Spacing.md),
            )
        }
    }
}

@Composable
private fun SearchField(ui: HomeUiState, actions: HomeActions) {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val requester = remember { FocusRequester() }
    val arabic = ui.language == LANGUAGE.ARAB

    LaunchedEffect(ui.focusRequest) { if (ui.focusRequest > 0) requester.requestFocus() }

    val hint = stringResource(
        when (ui.language) {
            LANGUAGE.ARAB -> R.string.label_ar
            LANGUAGE.MELAYU -> R.string.label_my
            LANGUAGE.ENGLISH -> R.string.label_eg
        }
    )

    OutlinedTextField(
        value = ui.query,
        onValueChange = actions.onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.screenGutter)
            .shadow(10.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
            .focusRequester(requester),
        singleLine = true,
        shape = CircleShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = Color.Transparent,
        ),
        textStyle = MaterialTheme.typography.bodyLarge.merge(
            TextStyle(textDirection = if (arabic) TextDirection.Rtl else TextDirection.Ltr)
        ),
        placeholder = { Text(hint, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start) },
        leadingIcon = {
            Icon(painterResource(R.drawable.ic_ui_search), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (ui.query.isNotEmpty()) {
                    IconButton(onClick = actions.onClear) {
                        Icon(painterResource(R.drawable.ic_ui_close), stringResource(R.string.cd_clear_search))
                    }
                }
                if (ui.voiceAvailable) {
                    IconButton(onClick = actions.onVoice) {
                        Icon(painterResource(R.drawable.ic_ui_mic), stringResource(R.string.voice_search), tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {
            actions.onSearch(ui.query)
            keyboard?.hide()
            focus.clearFocus()
        }),
    )
}

/** The autocomplete list, over the content while the user types. */
@Composable
private fun SuggestionsPopup(ui: HomeUiState, actions: HomeActions) {
    if (ui.suggestions.isEmpty() || ui.query.isBlank()) return
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenGutter),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
    ) {
        LazyColumn(Modifier.height((ui.suggestions.size.coerceAtMost(6) * 52).dp)) {
            items(ui.suggestions, key = { it }) { word ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickableRow {
                            actions.onSearch(word)
                            keyboard?.hide()
                            focus.clearFocus()
                        }
                        .padding(horizontal = Spacing.lg, vertical = Spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(R.drawable.ic_ui_search), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(word, Modifier.padding(start = Spacing.md), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
private fun HomeContent(ui: HomeUiState, actions: HomeActions, onBookmark: (com.mynasmah.mykamus.data.model.Kamus, Boolean) -> Unit) {
    AnimatedContent(
        targetState = ui.search,
        contentKey = { it::class },
        transitionSpec = {
            (fadeIn(Motion.enter()) + slideInVertically(Motion.enter()) { it / 24 }) togetherWith fadeOut(Motion.exit())
        },
        label = "homeContent",
    ) { search ->
        when (search) {
            SearchUi.Idle -> StartPage(ui, actions)
            is SearchUi.Searching -> Skeleton()
            is SearchUi.Results -> ResultsList(search, ui, actions, onBookmark)
            is SearchUi.NoResult -> NoResult(search, actions)
            is SearchUi.Error -> ErrorState(search, actions)
        }
    }
}

@Composable
private fun StartPage(ui: HomeUiState, actions: HomeActions) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = Spacing.screenGutter, vertical = Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (!ui.hasSearched) {
            item {
                Column(Modifier.padding(vertical = Spacing.sm)) {
                    Text(stringResource(R.string.home_greeting), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(stringResource(R.string.home_greeting_sub), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        ui.discover?.let { word ->
            item { WordOfTheDay(word, ui, actions) }
        }
        item {
            SectionHeader(
                stringResource(R.string.home_recent_title),
                actionLabel = if (ui.recent.isEmpty()) null else stringResource(R.string.home_recent_see_all),
                onAction = actions.onSeeAllHistory,
            )
            if (ui.recent.isEmpty()) {
                Text(stringResource(R.string.home_recent_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    ui.recent.forEach { entry ->
                        AssistChip(onClick = { actions.onRecent(entry) }, label = { Text(entry.text.orEmpty()) })
                    }
                }
            }
        }
        item {
            SectionHeader(stringResource(R.string.home_shortcuts))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                OutlinedButton(onClick = actions.onFavorites, modifier = Modifier.weight(1f)) {
                    Icon(painterResource(R.drawable.ic_ui_favorite), null)
                    Text(stringResource(R.string.home_card_favorites), Modifier.padding(start = Spacing.sm))
                }
                OutlinedButton(onClick = actions.onSeeAllHistory, modifier = Modifier.weight(1f)) {
                    Icon(painterResource(R.drawable.ic_ui_history), null)
                    Text(stringResource(R.string.history), Modifier.padding(start = Spacing.sm))
                }
            }
        }
    }
}

@Composable
private fun WordOfTheDay(word: com.mynasmah.mykamus.data.model.Kamus, ui: HomeUiState, actions: HomeActions) {
    val accent = MyKamusTheme.extended.arabic
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(Brush.linearGradient(listOf(scheme.primaryContainer, scheme.surfaceContainerLowest)))
            .border(1.dp, scheme.outlineVariant, MaterialTheme.shapes.extraLarge)
            .padding(Spacing.xl),
    ) {
        Surface(shape = CircleShape, color = scheme.primary) {
            Text(
                stringResource(R.string.home_word_of_the_day),
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onPrimary,
                modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs).semantics { heading() },
            )
        }
        EntryContent(word, Constants.AR, query = "", textScale = ui.textScale, modifier = Modifier.padding(top = Spacing.md))
        Row(Modifier.fillMaxWidth().padding(top = Spacing.md), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { actions.onSpeak(word.arab_1.orEmpty(), LANGUAGE.ARAB) }) {
                Icon(painterResource(R.drawable.ic_ui_volume), stringResource(R.string.speak_word), tint = accent.accent)
            }
            TextButton(onClick = actions.onDiscoverAnother) { Text(stringResource(R.string.home_discover_another)) }
            Button(onClick = actions.onDiscoverOpen) { Text(stringResource(R.string.discover_open)) }
        }
    }
}

@Composable
private fun ResultsList(
    search: SearchUi.Results,
    ui: HomeUiState,
    actions: HomeActions,
    onBookmark: (com.mynasmah.mykamus.data.model.Kamus, Boolean) -> Unit,
) {
    val state = androidx.compose.runtime.key(search.query, ui.language) { rememberLazyListState() }
    LazyColumn(
        state = state,
        contentPadding = PaddingValues(horizontal = Spacing.screenGutter, vertical = Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "count") {
            Text(
                pluralStringResource(R.plurals.search_results, search.items.size, search.items.size, search.query),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.xs).semantics { heading() },
            )
        }
        itemsIndexed(search.items, key = { _, it -> it.id }) { index, kamus ->
            EntryCard(
                kamus = kamus,
                language = ui.language.text,
                query = search.query,
                bookmarked = kamus.id in ui.bookmarkedIds,
                textScale = ui.textScale,
                actions = actions,
                onBookmarkToggled = { onBookmark(kamus, it) },
                modifier = Modifier.animateItem().staggeredEntrance(index),
            )
        }
    }
}

@Composable
private fun NoResult(search: SearchUi.NoResult, actions: HomeActions) {
    Column(
        Modifier.fillMaxSize().padding(Spacing.screenGutter),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterVertically),
    ) {
        Text(stringResource(R.string.no_result_found), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        Text(search.query, style = MaterialTheme.typography.titleMedium, color = MyKamusTheme.extended.searchMatch)
        Text(stringResource(R.string.no_result_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (search.suggestions.isNotEmpty()) {
            Text(stringResource(R.string.did_you_mean).trim(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Spacing.md))
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterHorizontally)) {
                search.suggestions.forEach { word -> AssistChip(onClick = { actions.onSearch(word) }, label = { Text(word) }) }
            }
        }
    }
}

@Composable
private fun ErrorState(search: SearchUi.Error, actions: HomeActions) {
    Column(
        Modifier.fillMaxSize().padding(Spacing.screenGutter),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.md, Alignment.CenterVertically),
    ) {
        Text(stringResource(R.string.error_dictionary_title), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        Text(stringResource(search.kind.messageRes()), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        // A new search of the same word: the user's Retry starts a new incident.
        Button(onClick = { actions.onSearch(search.query) }) { Text(stringResource(R.string.error_retry)) }
    }
}

/** Three card-shaped placeholders with a band of light sweeping across them while a search that takes a moment runs. */
@Composable
private fun Skeleton() {
    Column(
        Modifier.fillMaxSize().padding(horizontal = Spacing.screenGutter, vertical = Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        repeat(3) {
            Column(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).shimmer().padding(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Box(Modifier.fillMaxWidth(0.45f).height(28.dp))
                Box(Modifier.fillMaxWidth(0.8f).height(16.dp))
                Box(Modifier.fillMaxWidth(0.6f).height(16.dp))
            }
        }
    }
}

@Composable
private fun HomeDrawer(onSelect: (HomeDestination) -> Unit) {
    ModalDrawerSheet {
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(Spacing.xl),
        )
        listOf(
            Triple(HomeDestination.FAVORITES, R.string.bookmarks, R.drawable.ic_ui_favorite),
            Triple(HomeDestination.HISTORY, R.string.history, R.drawable.ic_ui_history),
            Triple(HomeDestination.OFFLINE_PACK, R.string.settings_offline, R.drawable.ic_ui_download),
        ).forEach { (destination, label, icon) -> DrawerRow(destination, label, icon, onSelect) }
        HorizontalDivider(Modifier.padding(vertical = Spacing.sm, horizontal = Spacing.lg))
        listOf(
            Triple(HomeDestination.WEBSITE, R.string.mykamus_web, R.drawable.ic_ui_open_in_new),
            Triple(HomeDestination.SETTINGS, R.string.settings, R.drawable.ic_ui_settings),
            Triple(HomeDestination.ABOUT, R.string.about, R.drawable.ic_ui_info),
            Triple(HomeDestination.EXIT, R.string.exit, R.drawable.ic_ui_exit),
        ).forEach { (destination, label, icon) -> DrawerRow(destination, label, icon, onSelect) }
    }
}

@Composable
private fun DrawerRow(destination: HomeDestination, label: Int, icon: Int, onSelect: (HomeDestination) -> Unit) {
    NavigationDrawerItem(
        label = { Text(stringResource(label)) },
        icon = { Icon(painterResource(icon), null) },
        selected = false,
        onClick = { onSelect(destination) },
        modifier = Modifier.padding(horizontal = Spacing.md),
    )
}

private fun Modifier.clickableRow(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)
