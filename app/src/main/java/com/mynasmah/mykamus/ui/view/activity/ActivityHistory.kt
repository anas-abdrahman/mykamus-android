package com.mynasmah.mykamus.ui.view.activity

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mynasmah.mykamus.ui.designsystem.AdBanner
import com.mynasmah.mykamus.ui.designsystem.setComposeScreen
import com.mynasmah.mykamus.ui.screens.HistoryActions
import com.mynasmah.mykamus.ui.screens.HistoryScreen
import com.mynasmah.mykamus.ui.screens.HistoryUiState
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.model.History
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.LANGUAGE
import com.mynasmah.mykamus.utils.setupEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint

/**
 * The search history of ONE language at a time (the language of the page it was opened from, or the one picked in the selector).
 * Tapping a row finishes with the word as the result, and the home screen searches it again (it answers for the result).
 */
@AndroidEntryPoint
class ActivityHistory : AppCompatActivity() {

    private val viewModel: HistoryViewModel by viewModels()

    public override fun onCreate(savedInstanceState: Bundle?) {

        setupEdgeToEdge(darkHeader = false)
        super.onCreate(savedInstanceState)

        showComposeScreen()
    }

    private fun languageIndex(language: String): Int = LANGUAGE.entries.indexOfFirst { it.text == language }.coerceAtLeast(0)

    private fun returnToSearch(history: History) {

        val data = Intent()
                .putExtra(Constants.EXTRA_HISTORY_TEXT, history.text)
                .putExtra(Constants.EXTRA_HISTORY_BAHASA, history.bahasa)

        setResult(Activity.RESULT_OK, data)
        finish()
    }

    private fun showComposeScreen() {

        val actions = HistoryActions(
                onBack = { finish() },
                onLanguage = { viewModel.selectLanguage(it.text) },
                onPick = ::returnToSearch,
                onRemove = viewModel::remove,
                onClear = viewModel::clear,
                onUndo = viewModel::undo,
        )

        setComposeScreen {
            val language by viewModel.language.collectAsStateWithLifecycle()
            val history by viewModel.history.collectAsStateWithLifecycle()
            HistoryScreen(
                    ui = HistoryUiState(LANGUAGE.entries.firstOrNull { it.text == language } ?: LANGUAGE.ARAB, history),
                    actions = actions,
                    bottomBar = { AdBanner(this, getString(R.string.app_ads_history)) },
            )
        }
    }

}
