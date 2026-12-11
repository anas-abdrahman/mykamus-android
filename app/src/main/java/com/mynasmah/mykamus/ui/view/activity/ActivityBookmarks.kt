package com.mynasmah.mykamus.ui.view.activity

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mynasmah.mykamus.ui.designsystem.AdBanner
import com.mynasmah.mykamus.ui.designsystem.setComposeScreen
import com.mynasmah.mykamus.ui.designsystem.useNewUi
import android.widget.Toast
import com.mynasmah.mykamus.ui.screens.FavoritesActions
import com.mynasmah.mykamus.ui.screens.FavoritesScreen
import com.mynasmah.mykamus.ui.screens.FavoritesUiState
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.FontPrefs
import com.mynasmah.mykamus.voice.Pronouncer
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.snackbar.Snackbar
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.databinding.ActivityBookmarkBinding
import com.mynasmah.mykamus.ui.Motion
import com.mynasmah.mykamus.ui.adapter.KamusAdapter
import com.mynasmah.mykamus.ui.widget.centerHint
import com.mynasmah.mykamus.utils.LANGUAGE
import com.mynasmah.mykamus.utils.addSystemBarPadding
import com.mynasmah.mykamus.utils.limitContentWidth
import com.mynasmah.mykamus.utils.loadAdaptiveBanner
import com.mynasmah.mykamus.utils.setupEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * The favorites of ONE language at a time (the language of the page it was opened from, or the one picked in the selector), newest
 * first, with a search field. A removed favorite leaves the list at once; the message offers to undo it.
 */
@AndroidEntryPoint
class ActivityBookmarks : AppCompatActivity() {

    private val viewModel: BookmarksViewModel by viewModels()

    private lateinit var binding: ActivityBookmarkBinding

    public override fun onCreate(savedInstanceState: Bundle?) {

        setupEdgeToEdge(darkHeader = false)
        super.onCreate(savedInstanceState)

        // The redesign (Settings > New design): same behaviour, Compose screen.
        if (useNewUi()) {
            showComposeScreen()
            return
        }

        binding = ActivityBookmarkBinding.inflate(layoutInflater)
        setContentView(binding.root)
        limitContentWidth()

        binding.header.root.addSystemBarPadding(top = true)
        binding.adContainerBookmark.loadAdaptiveBanner(this, getString(R.string.app_ads_bookmark))

        binding.header.ivBack.setOnClickListener { finish() }
        binding.header.screenTitle.setText(R.string.favorites_title)

        // The favorites are kept per language: the selector under the header chooses which list is shown.
        binding.languageSelector.bind(LANGUAGE_LABELS, languageIndex(viewModel.language.value)) { index ->
            viewModel.selectLanguage(LANGUAGE.entries[index].text)
        }

        binding.listFav.layoutManager = LinearLayoutManager(this, RecyclerView.VERTICAL, false)
        adapter = newAdapter(viewModel.language.value)
        binding.listFav.adapter = adapter

        // The hint in the middle of the field, like every search field; what is typed goes to the start.
        binding.editSearchFav.centerHint()

        binding.editSearchFav.doAfterTextChanged { text ->
            viewModel.search(text?.toString().orEmpty())
            binding.btnClearFavSearch.visibility = if (text.isNullOrEmpty()) View.GONE else View.VISIBLE
        }
        binding.editSearchFav.setOnEditorActionListener { view, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) view.clearFocus()
            false
        }
        binding.btnClearFavSearch.setOnClickListener { binding.editSearchFav.text?.clear() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.language.collect { language ->
                        // The headline of a row is in the language of the list.
                        adapter.language = language
                        binding.languageSelector.select(languageIndex(language))
                    }
                }
                launch { viewModel.ids.collect { adapter.bookmarkedIds = it } }
                launch { combine(viewModel.bookmarks, viewModel.visible) { all, shown -> all to shown }.collect { (all, shown) -> show(adapter, all, shown) } }
            }
        }
    }

    private lateinit var adapter: KamusAdapter

    /** Every row on this screen is a favorite, so a star turned off removes the row. */
    private fun newAdapter(language: String): KamusAdapter = KamusAdapter(
            language = language,
            onBookmark = { _, kamus, bookmarked ->

                if (bookmarked) {
                    viewModel.setBookmarked(kamus, true)
                } else {
                    viewModel.remove(kamus)?.let { before ->
                        Snackbar.make(binding.root, R.string.bookmark_removed, Snackbar.LENGTH_LONG)
                                .setAction(R.string.undo) { viewModel.undo(before) }
                                .show()
                    }
                }
            }
    )

    private fun languageIndex(language: String): Int = LANGUAGE.entries.indexOfFirst { it.text == language }.coerceAtLeast(0)

    private fun show(adapter: KamusAdapter, all: List<Kamus>, shown: List<Kamus>) {

        val none = all.isEmpty()
        val noMatch = !none && shown.isEmpty()

        binding.noBookmarks.visibility = if (none) View.VISIBLE else View.GONE
        binding.noMatch.visibility = if (noMatch) View.VISIBLE else View.GONE
        binding.listFav.visibility = if (shown.isEmpty()) View.GONE else View.VISIBLE
        binding.cardSearchFav.visibility = if (none) View.GONE else View.VISIBLE

        if (noMatch) {
            binding.noMatch.setMessageText(getString(R.string.favorites_no_match, viewModel.searchText.value))
        }

        binding.header.screenTitle.text = if (none) getString(R.string.favorites_title) else getString(R.string.bookmarks_count, shown.size)

        adapter.submitList(shown) {
            Motion.staggerRows(binding.listFav)
        }
    }

    private companion object {
        val LANGUAGE_LABELS = listOf(R.string.tab_arab, R.string.tab_melayu, R.string.tab_english)
    }

    private fun showComposeScreen() {

        val pronouncer = Pronouncer(this, this) { Toast.makeText(this, R.string.speak_unavailable, Toast.LENGTH_LONG).show() }
        val scale = FontPrefs.baseSp(this) / FontPrefs.MEDIUM

        val actions = FavoritesActions(
                onBack = { finish() },
                onLanguage = { viewModel.selectLanguage(it.text) },
                onSearch = viewModel::search,
                onOpen = { startActivity(ActivityDetails.intent(this, viewModel.language.value, it)) },
                onSpeak = { text, language -> pronouncer.speak(text, language.text) },
                onShare = { Constants.shareText(this, viewModel.language.value, it.arab_1.orEmpty(), it.arab_2.orEmpty(), it.melayu.orEmpty(), it.english.orEmpty()) },
                onRemove = viewModel::remove,
                onUndo = viewModel::undo,
        )

        setComposeScreen {
            val language by viewModel.language.collectAsStateWithLifecycle()
            val visible by viewModel.visible.collectAsStateWithLifecycle()
            val all by viewModel.bookmarks.collectAsStateWithLifecycle()
            val text by viewModel.searchText.collectAsStateWithLifecycle()
            val ids by viewModel.ids.collectAsStateWithLifecycle()
            FavoritesScreen(
                    ui = FavoritesUiState(languageOf(language), visible, all.size, text, ids, scale),
                    actions = actions,
                    bottomBar = { AdBanner(this, getString(R.string.app_ads_bookmark)) },
            )
        }
    }

    private fun languageOf(text: String): LANGUAGE = LANGUAGE.entries.firstOrNull { it.text == text } ?: LANGUAGE.ARAB

}
