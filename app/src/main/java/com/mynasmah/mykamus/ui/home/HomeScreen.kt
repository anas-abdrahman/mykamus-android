package com.mynasmah.mykamus.ui.home

import com.mynasmah.mykamus.data.recovery.FailureKind
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.NavigationDrawerItemDefaults
import com.mynasmah.mykamus.ui.designsystem.heroBackground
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import androidx.compose.ui.layout.boundsInWindow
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
        val wash = MyKamusTheme.extended
        Column(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0f to wash.heroStart, 0.35f to wash.heroEnd, 1f to wash.pageBottom)
            )
        ) {
            val added = stringResource(R.string.bookmark_added)
            val removed = stringResource(R.string.bookmark_removed)
            var cardBottom by remember { mutableFloatStateOf(0f) }
            var boxTop by remember { mutableFloatStateOf(0f) }
            Box(Modifier.weight(1f).fillMaxWidth().onGloballyPositioned { boxTop = it.positionInRoot().y }) {
                HomeList(
                    ui = ui,
                    actions = actions,
                    onMenu = { scope.launch { drawer.open() } },
                    onLanguage = {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        actions.onLanguage(it)
                    },
                    onBookmark = { kamus, nowStarred ->
                        haptic.performHapticFeedback(if (nowStarred) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                        actions.onBookmark(kamus, nowStarred)
                        scope.launch {
                            snackbar.currentSnackbarData?.dismiss()
                            snackbar.showSnackbar(if (nowStarred) added else removed)
                        }
                    },
                    onCardBottom = { cardBottom = it },
                )
                // The suggestions hang from the bottom of the search card, wherever the card is.
                SuggestionsPopup(ui, actions, Modifier.offset { IntOffset(0, (cardBottom - boxTop).roundToInt().coerceAtLeast(0)) })
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = Spacing.sm))
            }
            // With no bottom bar, the ad keeps clear of the system navigation bar itself.
            Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))) {
                bottomBar()
            }
        }
    }
}

/** The search field and the language tabs (Arab, Melayu, English) in one rounded card, under the greeting. */
@Composable
private fun SearchCard(ui: HomeUiState, actions: HomeActions, onLanguage: (LANGUAGE) -> Unit, compact: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)
    val labels = LANGUAGE.entries.associateWith { languageLabel(it) }
    Column(
        Modifier
            .padding(horizontal = Spacing.md)
            .fillMaxWidth()
            .shadow(14.dp, shape, ambientColor = scheme.primary, spotColor = scheme.primary)
            .clip(shape)
            .background(scheme.surfaceContainerLowest)
            .padding(top = Spacing.sm),
    ) {
        SearchField(ui, actions, Modifier.fillMaxWidth().padding(horizontal = Spacing.sm))
        AnimatedVisibility(
            visible = !compact,
            enter = fadeIn(tween(Motion.Medium)) + expandVertically(tween(Motion.Medium, easing = Motion.Emphasized)),
            exit = fadeOut(tween(Motion.Short)) + shrinkVertically(tween(Motion.Medium, easing = Motion.Emphasized)),
        ) {
            LanguageChipRow(
                selected = ui.language,
                onSelect = onLanguage,
                labelFor = { labels.getValue(it) },
                modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.sm),
                flat = true,
            )
        }
        if (compact) Spacer(Modifier.height(Spacing.sm))
    }
}

/**
 * The whole home page as one list, so the search card can travel: it sits in the middle of the start page, glides up to the
 * top when a search begins, and sticks to the top edge when the results are scrolled.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeList(
    ui: HomeUiState,
    actions: HomeActions,
    onMenu: () -> Unit,
    onLanguage: (LANGUAGE) -> Unit,
    onBookmark: (com.mynasmah.mykamus.data.model.Kamus, Boolean) -> Unit,
    onCardBottom: (Float) -> Unit,
) {
    val wash = MyKamusTheme.extended
    val haptic = LocalHapticFeedback.current
    val languages = LANGUAGE.entries
    val idle = ui.search == SearchUi.Idle
    // While suggestions are showing, the card rises, the tabs fold away and the suggestions take the room.
    val typing = ui.query.isNotBlank() && ui.suggestions.isNotEmpty()
    val listState = rememberLazyListState()
    // Adverts between the cards of the results; one set per search, destroyed when the search changes.
    val context = LocalContext.current
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val adUnit = stringResource(R.string.app_ads_home)
    val adWidth = LocalConfiguration.current.screenWidthDp - (Spacing.screenGutter.value * 2).toInt()
    val resultsKey = (ui.search as? SearchUi.Results)?.let { it.query to ui.language }
    val inlineAds = remember(resultsKey) { InlineAds(context, adUnit, adWidth) }
    DisposableEffect(inlineAds, owner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> inlineAds.pause()
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> inlineAds.resume()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            inlineAds.destroy()
        }
    }
    val resultCount = (ui.search as? SearchUi.Results)?.items?.size ?: 0
    LaunchedEffect(inlineAds, resultCount) {
        if (resultCount > 0) inlineAds.load(InlineAds.slotsFor(resultCount))
    }
    // A new search starts at its first card.
    LaunchedEffect(ui.search::class, (ui.search as? SearchUi.Results)?.query, ui.language) { listState.scrollToItem(0) }
    val pinned by remember { derivedStateOf { listState.firstVisibleItemIndex >= CARD_INDEX } }
    // The tabs fold away while the list moves down and come back as soon as it moves up, like a collapsing toolbar.
    var scrollingUp by remember { mutableStateOf(false) }
    val direction = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 2f) scrollingUp = true else if (available.y < -2f) scrollingUp = false
                return Offset.Zero
            }
        }
    }
    val compact = (pinned && !scrollingUp) || typing
    // Language change: the content slides out the way the user is going, the language switches, and the new content slides in from the other side.
    val slide = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val slideFx = Modifier.graphicsLayer {
        translationX = slide.value * size.width * 0.35f
        alpha = 1f - kotlin.math.abs(slide.value) * 0.9f
    }
    val changeLanguage: (LANGUAGE) -> Unit = { next ->
        val delta = languages.indexOf(next) - languages.indexOf(ui.language)
        if (delta == 0) {
            onLanguage(next)
        } else {
            // The tabs answer at once; the content then glides in from the side the user is heading to.
            onLanguage(next)
            scope.launch {
                slide.snapTo(if (delta > 0) 1f else -1f)
                slide.animateTo(0f, tween(Motion.Long + 100, easing = Motion.Emphasized))
            }
        }
    }
    val band by animateFloatAsState(if (pinned) 1f else 0f, Motion.enter(), label = "pinnedBand")
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val gutter = Modifier.padding(horizontal = Spacing.screenGutter)
    // Only the cards of a search that has just arrived fade in; cards scrolled into view later must be there straight away.
    val query = (ui.search as? SearchUi.Results)?.query
    var fresh by remember { mutableStateOf(true) }
    LaunchedEffect(query, ui.language) {
        fresh = true
        kotlinx.coroutines.delay(700)
        fresh = false
    }

    // Swiping the list left or right moves to the next or previous language, like the tabs in the card.
    val swipe = Modifier.pointerInput(ui.language) {
        var total = 0f
        detectHorizontalDragGestures(
            onDragStart = { total = 0f },
            onHorizontalDrag = { _, amount -> total += amount },
            onDragEnd = {
                val next = languages.getOrNull(languages.indexOf(ui.language) + if (total < -SWIPE_THRESHOLD) 1 else if (total > SWIPE_THRESHOLD) -1 else 0)
                if (next != null && next != ui.language) {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    changeLanguage(next)
                }
            },
        )
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // On the start page the card sits about a fifth of the way down; in a search it rises to the top.
        val gap by animateDpAsState(if (idle && !typing) maxHeight * 0.17f else 0.dp, Motion.smooth(), label = "cardGap")
        // Fine abstract lines behind the page: full on the start page, fainter while reading results.
        val lines by animateFloatAsState(if (idle && !typing) 1f else 0.5f, tween(Motion.Long + 200), label = "lines")
        LineArtBackground(lines, Modifier.fillMaxSize())
        LazyColumn(
            state = listState,
            modifier = swipe.nestedScroll(direction).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            contentPadding = PaddingValues(top = if (pinned) 0.dp else statusBar, bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            item(key = "topBar") { HomeTopBar(onMenu = onMenu, onSettings = { actions.onNavigate(HomeDestination.SETTINGS) }) }
            item(key = "gap") { Spacer(Modifier.height(gap)) }
            item(key = "greeting") {
                AnimatedVisibility(
                    visible = idle && !typing,
                    enter = fadeIn(Motion.enter()) + expandVertically(Motion.enter()),
                    exit = fadeOut(Motion.exit()) + shrinkVertically(Motion.exit()),
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = Spacing.screenGutter).padding(bottom = Spacing.md).staggeredEntrance(0),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        Text(
                            stringResource(R.string.home_greeting),
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            stringResource(R.string.home_greeting_sub),
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            stickyHeader(key = "searchCard") {
                // Pinned, the card sits under the status bar and shrinks to the search row alone.
                val inset by animateDpAsState(if (pinned) statusBar else 0.dp, Motion.enter(), label = "pinnedInset")
                Box(
                    Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            // Solid behind the card, then a soft fade below it so scrolled cards melt away instead of being cut.
                            val fade = Spacing.lg.toPx()
                            val solid = size.height - fade
                            drawRect(wash.heroStart.copy(alpha = band), size = androidx.compose.ui.geometry.Size(size.width, solid))
                            drawRect(
                                Brush.verticalGradient(
                                    listOf(wash.heroStart.copy(alpha = band), Color.Transparent),
                                    startY = solid, endY = size.height,
                                ),
                                topLeft = androidx.compose.ui.geometry.Offset(0f, solid),
                                size = androidx.compose.ui.geometry.Size(size.width, fade),
                            )
                        }
                        .padding(top = inset, bottom = Spacing.lg)
                        .onGloballyPositioned { onCardBottom(it.positionInRoot().y + it.size.height) },
                ) { Box(Modifier.staggeredEntrance(3)) { SearchCard(ui, actions, changeLanguage, compact = compact) } }
            }
            when (val search = ui.search) {
                SearchUi.Idle -> item(key = "start") { StartPage(actions, Modifier) }
                is SearchUi.Searching -> skeletonItems(gutter.then(slideFx))
                is SearchUi.Results -> resultItems(search, ui, actions, onBookmark, gutter.then(slideFx), fresh, inlineAds)
                is SearchUi.NoResult -> noResultItem(search, actions)
                is SearchUi.Error -> errorItem(search, actions)
            }
        }
    }
}

/** Index of the search card in [HomeList]: it is the first thing that has to stay in view. */
private const val CARD_INDEX = 3

@Composable
private fun HomeTopBar(onMenu: () -> Unit, onSettings: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onMenu) {
            Icon(painterResource(R.drawable.ic_ui_menu), stringResource(R.string.cd_menu), tint = scheme.onSurface)
        }
        val pop = remember { androidx.compose.animation.core.Animatable(1f) }
        LaunchedEffect(SplashHandoff.landings) {
            if (SplashHandoff.landings > 0) {
                pop.animateTo(1.4f, androidx.compose.animation.core.tween(110))
                pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.3f, stiffness = 350f))
            }
        }
        androidx.compose.foundation.Image(
            painterResource(R.drawable.brand_logo),
            contentDescription = null,
            modifier = Modifier
                .size(24.dp)
                .onGloballyPositioned { SplashHandoff.logoBounds = it.boundsInWindow() }
                .graphicsLayer {
                    alpha = if (SplashHandoff.hideLogo) 0f else 1f
                    scaleX = pop.value
                    scaleY = pop.value
                }
                .clip(RoundedCornerShape(7.dp)),
        )
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleMedium,
            color = scheme.onSurface,
            modifier = Modifier.weight(1f).padding(start = Spacing.sm).semantics { heading() },
        )
        IconButton(onClick = onSettings) {
            Icon(painterResource(R.drawable.ic_ui_settings), stringResource(R.string.settings), tint = scheme.onSurface)
        }
    }
}

@Composable
private fun SearchField(ui: HomeUiState, actions: HomeActions, modifier: Modifier = Modifier) {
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
        modifier = modifier.focusRequester(requester),
        singleLine = true,
        shape = CircleShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = Color.Transparent,
        ),
        textStyle = MaterialTheme.typography.bodyLarge.merge(
            TextStyle(textDirection = if (arabic) TextDirection.Rtl else TextDirection.Ltr, textAlign = TextAlign.Center)
        ),
        placeholder = {
            // The hint fades out and the next one fades in when the language changes.
            Crossfade(hint, animationSpec = tween(Motion.Medium), label = "hint") { text ->
                Text(text, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
        },
        leadingIcon = {
            // As wide as the trailing buttons (clear and voice, 48 dp each), so the text sits in the true middle of the field.
            val trailing = (if (ui.query.isNotEmpty()) 1 else 0) + (if (ui.voiceAvailable) 1 else 0)
            val width by androidx.compose.animation.core.animateDpAsState(
                (48 * trailing).coerceAtLeast(36).dp,
                tween(Motion.Short),
                label = "searchLead",
            )
            Box(Modifier.width(width)) {
                Icon(
                    painterResource(R.drawable.ic_ui_search),
                    null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    // The buttons on the right are 48 dp touch targets with the icon in the middle: give this icon the same margin.
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp),
                )
            }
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
private fun SuggestionsPopup(ui: HomeUiState, actions: HomeActions, modifier: Modifier = Modifier) {
    if (ui.suggestions.isEmpty() || ui.query.isBlank()) return
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.xs),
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

private const val SWIPE_THRESHOLD = 90f

private fun LazyListScope.resultItems(
    search: SearchUi.Results,
    ui: HomeUiState,
    actions: HomeActions,
    onBookmark: (com.mynasmah.mykamus.data.model.Kamus, Boolean) -> Unit,
    gutter: Modifier,
    fresh: Boolean,
    ads: InlineAds,
) {
    item(key = "count") {
        Text(
            pluralStringResource(R.plurals.search_results, search.items.size, search.items.size, search.query),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = gutter.padding(horizontal = Spacing.xs).semantics { heading() },
        )
    }
    search.items.forEachIndexed { index, kamus ->
        item(key = kamus.id, contentType = "entry") {
            EntryCard(
                kamus = kamus,
                language = ui.language.text,
                query = search.query,
                bookmarked = kamus.id in ui.bookmarkedIds,
                textScale = ui.textScale,
                onOpen = { actions.onOpen(kamus) },
                onSpeak = actions.onSpeak,
                onShare = { actions.onShare(kamus) },
                onBookmarkToggled = { onBookmark(kamus, it) },
                modifier = if (fresh) gutter.staggeredEntrance(index) else gutter,
            )
        }
        // An advert between the cards, once it has loaded.
        ads.loaded[index]?.let { adView ->
            item(key = "ad-$index", contentType = "ad") {
                androidx.compose.ui.viewinterop.AndroidView(
                    factory = {
                        (adView.parent as? android.view.ViewGroup)?.removeView(adView)
                        adView
                    },
                    modifier = Modifier.fillMaxWidth().wrapContentWidth().clip(RoundedCornerShape(16.dp)),
                )
            }
        }
    }
}

private fun LazyListScope.noResultItem(search: SearchUi.NoResult, actions: HomeActions) {
    item(key = "noResult") {
        Column(
            Modifier.fillMaxWidth().padding(Spacing.screenGutter).padding(top = Spacing.xxxl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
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
}

private fun LazyListScope.errorItem(search: SearchUi.Error, actions: HomeActions) {
    item(key = "error") {
        Column(
            Modifier.fillMaxWidth().padding(Spacing.screenGutter).padding(top = Spacing.xxxl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            val title = if (search.kind == FailureKind.NO_CONNECTION) R.string.error_offline_title else R.string.error_dictionary_title
            Text(stringResource(title), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(stringResource(search.kind.messageRes()), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            // A new search of the same word: the user's Retry starts a new incident.
            Button(onClick = { actions.onSearch(search.query) }) { Text(stringResource(R.string.error_retry)) }
        }
    }
}

/** Three card-shaped placeholders with a band of light sweeping across them while a search that takes a moment runs. */
private fun LazyListScope.skeletonItems(gutter: Modifier) {
    items(3, key = { "skeleton$it" }) {
        Column(
            gutter.fillMaxWidth().clip(MaterialTheme.shapes.large).shimmer().padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Box(Modifier.fillMaxWidth(0.45f).height(28.dp))
            Box(Modifier.fillMaxWidth(0.8f).height(16.dp))
            Box(Modifier.fillMaxWidth(0.6f).height(16.dp))
        }
    }
}

@Composable
private fun HomeDrawer(onSelect: (HomeDestination) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    ModalDrawerSheet(drawerContainerColor = scheme.surfaceContainerLowest, windowInsets = WindowInsets(0)) {
        // The header carries the logo on the same blue wash as the home page.
        Column(
            Modifier
                .fillMaxWidth()
                .heroBackground()
                .statusBarsPadding()
                .padding(horizontal = Spacing.xl, vertical = Spacing.xl),
        ) {
            androidx.compose.foundation.Image(
                painterResource(R.drawable.brand_logo),
                contentDescription = null,
                modifier = Modifier.size(64.dp).shadow(8.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)),
            )
            Spacer(Modifier.height(Spacing.md))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, color = scheme.onSurface)
            Text(
                stringResource(R.string.home_greeting_sub),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(Spacing.sm))
        listOf(
            Triple(HomeDestination.FAVORITES, R.string.bookmarks, R.drawable.ic_ui_favorite),
            Triple(HomeDestination.HISTORY, R.string.history, R.drawable.ic_ui_history),
            Triple(HomeDestination.OFFLINE_PACK, R.string.settings_offline, R.drawable.ic_ui_download),
        ).forEach { (destination, label, icon) -> DrawerRow(destination, label, icon, onSelect) }
        HorizontalDivider(Modifier.padding(vertical = Spacing.sm, horizontal = Spacing.xl), color = scheme.outlineVariant)
        listOf(
            Triple(HomeDestination.WEBSITE, R.string.mykamus_web, R.drawable.ic_ui_open_in_new),
            Triple(HomeDestination.SETTINGS, R.string.settings, R.drawable.ic_ui_settings),
            Triple(HomeDestination.ABOUT, R.string.about, R.drawable.ic_ui_info),
        ).forEach { (destination, label, icon) -> DrawerRow(destination, label, icon, onSelect) }
        Spacer(Modifier.weight(1f))
        DrawerRow(HomeDestination.EXIT, R.string.exit, R.drawable.ic_ui_exit, onSelect, tint = scheme.error)
        Spacer(Modifier.height(Spacing.md))
    }
}

@Composable
private fun DrawerRow(
    destination: HomeDestination,
    label: Int,
    icon: Int,
    onSelect: (HomeDestination) -> Unit,
    tint: Color = MaterialTheme.colorScheme.primary,
) {
    NavigationDrawerItem(
        label = { Text(stringResource(label), style = MaterialTheme.typography.titleSmall) },
        icon = { Icon(painterResource(icon), null, tint = tint) },
        selected = false,
        onClick = { onSelect(destination) },
        colors = NavigationDrawerItemDefaults.colors(
            unselectedContainerColor = Color.Transparent,
            unselectedTextColor = if (tint == MaterialTheme.colorScheme.error) tint else MaterialTheme.colorScheme.onSurface,
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.padding(horizontal = Spacing.md),
    )
}

private fun Modifier.clickableRow(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)

/** Under the search card on the start page: two small pill buttons. */
@Composable
private fun StartPage(actions: HomeActions, modifier: Modifier) {
    // Two quiet items, no card and no shadow: a small icon and a label each.
    Row(
        modifier.fillMaxWidth().padding(top = Spacing.md).staggeredEntrance(6),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xxl, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StartAction(R.drawable.ic_ui_favorite, R.string.home_card_favorites, actions.onFavorites)
        StartAction(R.drawable.ic_ui_history, R.string.history, actions.onSeeAllHistory)
    }
}

@Composable
private fun StartAction(icon: Int, label: Int, onClick: () -> Unit) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.clip(CircleShape).clickable(onClick = onClick).padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Icon(painterResource(icon), null, tint = color, modifier = Modifier.size(20.dp))
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = color)
    }
}

/** Fine flowing lines that sway slowly across the page wash, with a few tiny stars that twinkle: abstract and quiet. */
@Composable
private fun LineArtBackground(strength: Float, modifier: Modifier = Modifier) {
    val line = MaterialTheme.colorScheme.primary
    val light = Color.White
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "lines")
    val sway by t.animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(
            tween(9000, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "sway",
    )
    // The phase of the waves: it runs round and round, so the lines roll like a swell that never stops.
    val phase by t.animateFloat(
        0f, (2 * Math.PI).toFloat(),
        androidx.compose.animation.core.infiniteRepeatable(tween(11000, easing = androidx.compose.animation.core.LinearEasing)),
        label = "phase",
    )
    val twinkle by t.animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(tween(4200, easing = androidx.compose.animation.core.LinearEasing)),
        label = "twinkle",
    )
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val thin = 1.3.dp.toPx()
        val stroke = { width: Float -> androidx.compose.ui.graphics.drawscope.Stroke(width, cap = androidx.compose.ui.graphics.StrokeCap.Round) }
        // A line is a sine swell: its height changes along the screen and the whole shape travels sideways with [phase].
        fun wave(y0: Float, amp: Float, offset: Float, speed: Float, color: Color, alpha: Float, width: Float = thin) {
            val path = androidx.compose.ui.graphics.Path()
            val step = w / 36f
            var x = -step
            var first = true
            while (x <= w + step) {
                val u = x / w
                val y = h * y0 + h * amp * (kotlin.math.sin(u * 5.2f + phase * speed + offset) * 0.6f + kotlin.math.sin(u * 2.3f - phase * speed * 0.5f + offset * 1.7f) * 0.4f)
                if (first) { path.moveTo(x, y); first = false } else path.lineTo(x, y)
                x += step
            }
            drawPath(path, color.copy(alpha = alpha * strength), style = stroke(width))
        }
        // A family of lines like contour lines, each a little behind the one before it.
        for (i in 0..5) {
            wave(0.64f + i * 0.04f, 0.022f + i * 0.003f, i * 0.45f, 1f, line, 0.2f - i * 0.022f)
        }
        for (i in 0..3) {
            wave(0.11f + i * 0.04f, 0.018f + i * 0.003f, i * 0.5f + 1.2f, -1f, light, 0.8f - i * 0.12f, 1.7.dp.toPx())
        }
        val ring = stroke(1.3.dp.toPx())
        drawCircle(light.copy(alpha = 0.4f * strength), radius = w * (0.45f + 0.02f * sway), center = Offset(w * 1.02f, h * 0.2f), style = ring)
        drawCircle(light.copy(alpha = 0.3f * strength), radius = w * (0.62f + 0.03f * sway), center = Offset(w * 1.02f, h * 0.2f), style = ring)
        drawCircle(line.copy(alpha = 0.09f * strength), radius = w * (0.38f + 0.02f * sway), center = Offset(-w * 0.05f, h * 0.9f), style = ring)
        // Tiny stars, each twinkling on its own beat.
        val stars = listOf(0.18f to 0.30f, 0.82f to 0.40f, 0.62f to 0.12f, 0.10f to 0.52f, 0.90f to 0.70f, 0.40f to 0.78f, 0.70f to 0.88f)
        stars.forEachIndexed { i, (x, y) ->
            val phase = (twinkle + i * 0.19f) % 1f
            val glow = 1f - kotlin.math.abs(phase * 2f - 1f)
            val r = (5f + 3f * (i % 3)).dp.toPx() * (0.65f + 0.45f * glow)
            val c = Offset(w * x, h * y)
            // A four-point sparkle: two thin diamonds crossing.
            val star = androidx.compose.ui.graphics.Path().apply {
                moveTo(c.x, c.y - r)
                quadraticBezierTo(c.x, c.y, c.x + r, c.y)
                quadraticBezierTo(c.x, c.y, c.x, c.y + r)
                quadraticBezierTo(c.x, c.y, c.x - r, c.y)
                quadraticBezierTo(c.x, c.y, c.x, c.y - r)
                close()
            }
            drawPath(star, light.copy(alpha = (0.45f + 0.5f * glow) * strength))
            drawPath(star, line.copy(alpha = 0.22f * glow * strength), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
        }
    }
}
