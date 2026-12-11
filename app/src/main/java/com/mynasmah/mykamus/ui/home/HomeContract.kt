package com.mynasmah.mykamus.ui.home

import com.mynasmah.mykamus.data.model.History
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.ui.view.home.SearchUi
import com.mynasmah.mykamus.utils.LANGUAGE

/** Where the menu of the home screen goes. */
enum class HomeDestination { FAVORITES, HISTORY, OFFLINE_PACK, SETTINGS, ABOUT, WEBSITE, EXIT }

/** Everything the Compose home screen draws. Built by FragmentHomeCompose from the view models, so the screen itself holds no business state. */
data class HomeUiState(
    val language: LANGUAGE,
    val query: String,
    val search: SearchUi,
    val bookmarkedIds: Set<Int>,
    /** The autocomplete words of the field; empty when there are none (or it is not being used). */
    val suggestions: List<String> = emptyList(),
    /** Recent searches of [language], newest first. */
    val recent: List<History> = emptyList(),
    /** Whether anything was ever searched (until then the start page greets the user). */
    val hasSearched: Boolean = true,
    /** The word of the day, or null while there is none. */
    val discover: Kamus? = null,
    val voiceAvailable: Boolean = false,
    /** Scales the entry text to the size the user chose in Appearance (1 = the default). */
    val textScale: Float = 1f,
    /** Increases when something asks the search field to take focus (the dictionary shortcut). */
    val focusRequest: Int = 0,
)

/** What the user can do on the home screen. */
class HomeActions(
    val onLanguage: (LANGUAGE) -> Unit,
    val onQueryChange: (String) -> Unit,
    val onSearch: (String) -> Unit,
    val onClear: () -> Unit,
    val onVoice: () -> Unit,
    val onOpen: (Kamus) -> Unit,
    val onBookmark: (Kamus, Boolean) -> Unit,
    val onShare: (Kamus) -> Unit,
    val onSpeak: (text: String, language: LANGUAGE) -> Unit,
    val onRecent: (History) -> Unit,
    val onSeeAllHistory: () -> Unit,
    val onFavorites: () -> Unit,
    val onDiscoverAnother: () -> Unit,
    val onDiscoverOpen: () -> Unit,
    val onNavigate: (HomeDestination) -> Unit,
)
