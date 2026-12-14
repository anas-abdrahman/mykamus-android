package com.mynasmah.mykamus.ui.home

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.core.net.toUri
import com.mynasmah.mykamus.data.RatingPrompt
import javax.inject.Inject
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.ui.designsystem.MyKamusTheme
import com.mynasmah.mykamus.ui.view.about.ActivityAbout
import com.mynasmah.mykamus.ui.view.activity.ActivityBookmarks
import com.mynasmah.mykamus.ui.view.activity.ActivityDetails
import com.mynasmah.mykamus.ui.view.activity.ActivityHistory
import com.mynasmah.mykamus.ui.view.activity.MainActivity
import com.mynasmah.mykamus.ui.view.home.DiscoverViewModel
import com.mynasmah.mykamus.ui.view.home.HomeRequests
import com.mynasmah.mykamus.ui.view.home.HomeViewModel
import com.mynasmah.mykamus.ui.view.home.RecentSearchesViewModel
import com.mynasmah.mykamus.ui.view.home.SuggestionsUi
import com.mynasmah.mykamus.ui.view.intro.Intro
import com.mynasmah.mykamus.ui.view.offline.ActivityOfflinePack
import com.mynasmah.mykamus.ui.view.setting.ActivitySetting
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.FontPrefs
import com.mynasmah.mykamus.utils.LANGUAGE
import com.mynasmah.mykamus.utils.loadAdaptiveBanner
import com.mynasmah.mykamus.voice.Pronouncer
import com.mynasmah.mykamus.voice.SpeechLocales
import dagger.hilt.android.AndroidEntryPoint

/**
 * The home screen of the redesign (the Compose one): it hosts [HomeScreen] and connects it to the view models, to the
 * other screens, to voice input and to text-to-speech. It does what FragmentHome does for the View screen: the first-run
 * intro, the "dictionary could not be installed" dialog, the ad banner, and the requests other screens make through
 * the intent of MainActivity.
 */
@AndroidEntryPoint
class FragmentHomeCompose : Fragment(), HomeRequests {

    private val search: HomeSearchViewModel by viewModels()
    private val home: HomeViewModel by viewModels()
    private val discover: DiscoverViewModel by viewModels()
    private val recent: RecentSearchesViewModel by viewModels()

    @Inject lateinit var rating: RatingPrompt

    private var pronouncer: Pronouncer? = null
    private var focusRequest by mutableIntStateOf(0)

    private val voiceLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val heard = SpeechLocales.bestMatch(result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS))
            if (heard != null) search.search(heard)
        }
    }

    private val historyLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            val text = data.getStringExtra(Constants.EXTRA_HISTORY_TEXT) ?: return@registerForActivityResult
            val bahasa = data.getStringExtra(Constants.EXTRA_HISTORY_BAHASA) ?: return@registerForActivityResult
            searchAgain(text, bahasa)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // First run only: the intro is shown while the dictionary is copied (see HomeViewModel).
        if (home.consumeIntro()) startActivity(Intent(activity, Intro::class.java))
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { MyKamusTheme { HomeContent() } }
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        pronouncer = Pronouncer(requireContext(), viewLifecycleOwner) {
            Toast.makeText(requireContext(), R.string.speak_unavailable, Toast.LENGTH_LONG).show()
        }
        handleRequests(requireActivity().intent)
    }

    private var lightStatusBars = true

    /** The header is dark blue: the status bar icons are light while this screen shows, and go back after. */
    override fun onResume() {
        super.onResume()
        val controller = androidx.core.view.WindowCompat.getInsetsController(requireActivity().window, requireView())
        lightStatusBars = controller.isAppearanceLightStatusBars
        val night = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        controller.isAppearanceLightStatusBars = !night
    }

    override fun onPause() {
        view?.let { androidx.core.view.WindowCompat.getInsetsController(requireActivity().window, it).isAppearanceLightStatusBars = lightStatusBars }
        super.onPause()
    }

    override fun onDestroyView() {
        pronouncer = null
        super.onDestroyView()
    }

    override fun handleRequests(intent: Intent?) {
        if (intent?.getBooleanExtra(Constants.EXTRA_FOCUS_SEARCH, false) == true) {
            intent.removeExtra(Constants.EXTRA_FOCUS_SEARCH)
            focusRequest++
        }
        intent?.getStringExtra(Constants.EXTRA_LOOK_UP)?.let { text ->
            intent.removeExtra(Constants.EXTRA_LOOK_UP)
            search.search(text, LookUpText.language(text, search.language.value))
        }
    }

    private fun searchAgain(text: String, bahasa: String) {
        if (LANGUAGE.entries.none { it.text == bahasa }) return
        search.search(text, bahasa)
    }

    private fun voiceIntent(language: String): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, SpeechLocales.recognitionTag(language))
        .putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.voice_prompt))
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)

    private fun voiceAvailable(): Boolean =
        voiceIntent(Constants.EN).resolveActivity(requireContext().packageManager) != null

    @Composable
    private fun HomeContent() {
        val languageText by search.language.collectAsStateWithLifecycle()
        val query by search.query.collectAsStateWithLifecycle()
        val state by search.state.collectAsStateWithLifecycle()
        val starred by search.bookmarkedIds.collectAsStateWithLifecycle()
        val suggestionsUi by home.suggestions.collectAsStateWithLifecycle(SuggestionsUi.Cleared)
        val recentFlow = remember(languageText) { recent.recent(languageText) }
        val recentList by recentFlow.collectAsStateWithLifecycle(emptyList())
        val hasSearched by remember { recent.hasSearched() }.collectAsStateWithLifecycle(true)
        val discoverEntry by discover.entry.collectAsStateWithLifecycle()

        val language = LANGUAGE.entries.firstOrNull { it.text == languageText } ?: LANGUAGE.ARAB
        val context = requireContext()
        val voiceCapable = remember { voiceAvailable() }
        // The microphone is opt-in (Settings > Search); read again when coming back from Settings.
        val prefs = remember { androidx.preference.PreferenceManager.getDefaultSharedPreferences(context) }
        var voiceOn by remember { androidx.compose.runtime.mutableStateOf(prefs.getBoolean(Constants.PREF_VOICE_SEARCH, false)) }
        androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
            voiceOn = prefs.getBoolean(Constants.PREF_VOICE_SEARCH, false)
        }
        val voice = voiceCapable && voiceOn
        val scale = remember { FontPrefs.baseSp(context) / FontPrefs.MEDIUM }

        val ui = HomeUiState(
            language = language,
            query = query,
            search = state,
            bookmarkedIds = starred,
            suggestions = (suggestionsUi as? SuggestionsUi.Loaded)?.items?.map { it.body }.orEmpty(),
            recent = recentList,
            hasSearched = hasSearched,
            discover = discoverEntry,
            voiceAvailable = voice,
            textScale = scale,
            focusRequest = focusRequest,
        )

        val actions = remember(languageText) {
            HomeActions(
                onLanguage = {
                    search.selectLanguage(it.text)
                    home.onSearchSubmitted(it.text)
                },
                onQueryChange = {
                    search.onQueryChange(it)
                    home.onQueryChanged(it, search.language.value)
                },
                onSearch = {
                    // A late autocomplete list must not appear over the results of this search.
                    home.onSearchSubmitted(search.language.value)
                    search.search(it)
                },
                onClear = {
                    home.onSearchSubmitted(search.language.value)
                    search.clear()
                },
                onVoice = {
                    try {
                        voiceLauncher.launch(voiceIntent(search.language.value))
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(context, R.string.speak_unavailable, Toast.LENGTH_SHORT).show()
                    }
                },
                onOpen = { startActivity(ActivityDetails.intent(context, search.language.value, it)) },
                onBookmark = { kamus, nowStarred -> search.setBookmarked(kamus, nowStarred) },
                onShare = { share(it) },
                onSpeak = { text, lang -> pronouncer?.speak(text, lang.text) },
                onRecent = { searchAgain(it.text.orEmpty(), it.bahasa.orEmpty()) },
                onSeeAllHistory = { openHistory() },
                onFavorites = { openFavorites() },
                onDiscoverAnother = { discover.another() },
                onDiscoverOpen = { discover.entry.value?.let { startActivity(ActivityDetails.intent(context, search.language.value, it)) } },
                onNavigate = { navigate(it) },
            )
        }

        RatingDialog()

        HomeScreen(ui, actions, bottomBar = {
            AndroidView(
                factory = { ctx ->
                    FrameLayout(ctx).also { it.loadAdaptiveBanner(viewLifecycleOwner, getString(R.string.app_ads_home)) }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        })

    }

    /** Looked at each time the home screen comes back, for example after reading a word. */
    @Composable
    private fun RatingDialog() {
        var show by remember { androidx.compose.runtime.mutableStateOf(false) }
        androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { show = rating.due() }
        if (!show) return

        fun close() {
            rating.asked()
            show = false
        }
        AlertDialog(
            onDismissRequest = { close() },
            title = { Text(stringResource(R.string.rate_title)) },
            text = { Text(stringResource(R.string.rate_text)) },
            confirmButton = {
                TextButton(onClick = {
                    close()
                    val id = requireContext().packageName
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, "market://details?id=$id".toUri()))
                    } catch (_: ActivityNotFoundException) {
                        startActivity(Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=$id".toUri()))
                    }
                }) { Text(stringResource(R.string.rate_yes)) }
            },
            dismissButton = { TextButton(onClick = { close() }) { Text(stringResource(R.string.rate_later)) } },
        )
    }

    private fun share(kamus: Kamus) {
        Constants.shareText(
            requireContext(), search.language.value,
            kamus.arab_1.orEmpty(), kamus.arab_2.orEmpty(), kamus.melayu.orEmpty(), kamus.english.orEmpty(),
        )
    }

    private fun openHistory() {
        historyLauncher.launch(Intent(requireContext(), ActivityHistory::class.java).putExtra(Constants.EXTRA_BAHASA, search.language.value))
    }

    private fun openFavorites() {
        startActivity(Intent(requireContext(), ActivityBookmarks::class.java).putExtra(Constants.EXTRA_BAHASA, search.language.value))
    }

    private fun navigate(destination: HomeDestination) {
        val context = requireContext()
        when (destination) {
            HomeDestination.FAVORITES -> openFavorites()
            HomeDestination.HISTORY -> openHistory()
            HomeDestination.OFFLINE_PACK -> startActivity(Intent(context, ActivityOfflinePack::class.java))
            HomeDestination.SETTINGS -> startActivity(Intent(context, ActivitySetting::class.java))
            HomeDestination.ABOUT -> startActivity(Intent(context, ActivityAbout::class.java))
            HomeDestination.WEBSITE -> startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Constants.WEB)))
            HomeDestination.EXIT -> (activity as? MainActivity)?.confirmExit()
        }
    }
}
