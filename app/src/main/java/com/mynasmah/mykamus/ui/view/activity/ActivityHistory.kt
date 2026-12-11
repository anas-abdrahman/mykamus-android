package com.mynasmah.mykamus.ui.view.activity

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mynasmah.mykamus.ui.designsystem.AdBanner
import com.mynasmah.mykamus.ui.designsystem.setComposeScreen
import com.mynasmah.mykamus.ui.designsystem.useNewUi
import com.mynasmah.mykamus.ui.screens.HistoryActions
import com.mynasmah.mykamus.ui.screens.HistoryScreen
import com.mynasmah.mykamus.ui.screens.HistoryUiState
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.snackbar.Snackbar
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.model.History
import com.mynasmah.mykamus.databinding.ActivityHistoryBinding
import com.mynasmah.mykamus.ui.Motion
import com.mynasmah.mykamus.ui.adapter.HistoryAdapter
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.LANGUAGE
import com.mynasmah.mykamus.utils.addSystemBarPadding
import com.mynasmah.mykamus.utils.limitContentWidth
import com.mynasmah.mykamus.utils.loadAdaptiveBanner
import com.mynasmah.mykamus.utils.setupEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/**
 * The search history of ONE language at a time (the language of the page it was opened from, or the one picked in the selector).
 * Tapping a row finishes with the word as the result, and the home screen searches it again (it answers for the result).
 */
@AndroidEntryPoint
class ActivityHistory : AppCompatActivity() {

    private val viewModel: HistoryViewModel by viewModels()

    private lateinit var binding: ActivityHistoryBinding

    public override fun onCreate(savedInstanceState: Bundle?) {

        setupEdgeToEdge(darkHeader = false)
        super.onCreate(savedInstanceState)

        // The redesign (Settings > New design): same behaviour, Compose screen.
        if (useNewUi()) {
            showComposeScreen()
            return
        }

        binding = ActivityHistoryBinding.inflate(layoutInflater)
        setContentView(binding.root)
        limitContentWidth()

        binding.header.root.addSystemBarPadding(top = true)
        binding.adContainerHistory.loadAdaptiveBanner(this, getString(R.string.app_ads_history))

        binding.header.ivBack.setOnClickListener { finish() }
        binding.header.screenTitle.setText(R.string.history_title)

        // The history is kept per language: the selector under the header chooses which list is shown.
        binding.languageSelector.bind(LANGUAGE_LABELS, languageIndex(viewModel.language.value)) { index ->
            viewModel.selectLanguage(LANGUAGE.entries[index].text)
        }

        // "Clear all" at the end of the header.
        val clearAll = LayoutInflater.from(this).inflate(R.layout.view_clear_all_action, binding.header.screenActions, false) as TextView
        binding.header.screenActions.addView(clearAll)
        clearAll.setOnClickListener { showUndo(R.string.history_cleared, viewModel.clear()) }

        val adapter = HistoryAdapter(
                onSearch = ::returnToSearch,
                onRemove = { history -> showUndo(R.string.history_item_removed, viewModel.remove(history)) }
        )

        binding.listHistory.layoutManager = LinearLayoutManager(this)
        binding.listHistory.adapter = adapter

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.language.collect { binding.languageSelector.select(languageIndex(it)) } }
                launch { viewModel.history.collect { history ->

                    adapter.submitList(history) {
                        Motion.staggerRows(binding.listHistory)
                    }

                    binding.header.screenTitle.text = if (history.isEmpty()) getString(R.string.history_title) else getString(R.string.history_count, history.size)

                    val empty = history.isEmpty()
                    binding.noHistory.visibility = if (empty) View.VISIBLE else View.GONE
                    binding.listHistory.visibility = if (empty) View.GONE else View.VISIBLE
                    clearAll.visibility = if (empty) View.GONE else View.VISIBLE
                } }
            }
        }
    }

    private fun languageIndex(language: String): Int = LANGUAGE.entries.indexOfFirst { it.text == language }.coerceAtLeast(0)

    private fun returnToSearch(history: History) {

        val data = Intent()
                .putExtra(Constants.EXTRA_HISTORY_TEXT, history.text)
                .putExtra(Constants.EXTRA_HISTORY_BAHASA, history.bahasa)

        setResult(Activity.RESULT_OK, data)
        finish()
    }

    /** Anchored to the screen, not to the row: the row is gone by the time the message shows. */
    private fun showUndo(message: Int, before: List<History>) {
        Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG)
                .setAction(R.string.undo) { viewModel.undo(before) }
                .show()
    }

    private companion object {
        val LANGUAGE_LABELS = listOf(R.string.tab_arab, R.string.tab_melayu, R.string.tab_english)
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
