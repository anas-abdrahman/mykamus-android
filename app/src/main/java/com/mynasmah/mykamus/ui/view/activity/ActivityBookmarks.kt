package com.mynasmah.mykamus.ui.view.activity

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mynasmah.mykamus.ui.designsystem.AdBanner
import com.mynasmah.mykamus.ui.designsystem.setComposeScreen
import android.widget.Toast
import com.mynasmah.mykamus.ui.screens.FavoritesActions
import com.mynasmah.mykamus.ui.screens.FavoritesScreen
import com.mynasmah.mykamus.ui.screens.FavoritesUiState
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.FontPrefs
import com.mynasmah.mykamus.voice.Pronouncer
import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.utils.LANGUAGE
import com.mynasmah.mykamus.utils.setupEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint

/**
 * The favorites of ONE language at a time (the language of the page it was opened from, or the one picked in the selector), newest
 * first, with a search field. A removed favorite leaves the list at once; the message offers to undo it.
 */
@AndroidEntryPoint
class ActivityBookmarks : AppCompatActivity() {

    private val viewModel: BookmarksViewModel by viewModels()

    public override fun onCreate(savedInstanceState: Bundle?) {

        setupEdgeToEdge(darkHeader = false)
        super.onCreate(savedInstanceState)

        showComposeScreen()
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
                onPractise = { startActivity(ActivityStudy.intent(this, viewModel.language.value)) },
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
