package com.mynasmah.mykamus.ui.view.activity

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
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
import com.mynasmah.mykamus.ui.adapter.HistoryAdapter
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.addSystemBarPadding
import com.mynasmah.mykamus.utils.limitContentWidth
import com.mynasmah.mykamus.utils.loadAdaptiveBanner
import com.mynasmah.mykamus.utils.setupEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/**
 * The search history. Tapping a magnifier finishes with the word as the result, and the home
 * screen searches it again.
 */
@AndroidEntryPoint
class ActivityHistory : AppCompatActivity() {

    private val viewModel: HistoryViewModel by viewModels()

    private lateinit var binding: ActivityHistoryBinding

    public override fun onCreate(savedInstanceState: Bundle?) {

        setupEdgeToEdge()
        super.onCreate(savedInstanceState)

        binding = ActivityHistoryBinding.inflate(layoutInflater)
        setContentView(binding.root)
        limitContentWidth()

        binding.header.addSystemBarPadding(top = true)
        binding.adContainerHistory.addSystemBarPadding(bottom = true)
        binding.adContainerHistory.loadAdaptiveBanner(this, getString(R.string.app_ads_history))

        val adapter = HistoryAdapter(
                onSearch = ::returnToSearch,
                onRemove = { history -> showUndo(R.string.history_item_removed, viewModel.remove(history)) }
        )

        binding.listHistory.layoutManager = LinearLayoutManager(this)
        binding.listHistory.adapter = adapter

        binding.txtRemoveAll.setOnClickListener {
            showUndo(R.string.history_cleared, viewModel.clear())
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.history.collect { history ->

                    adapter.submitList(history)

                    binding.txtTitleHistory.text = getString(R.string.history_count, history.size)

                    val empty = history.isEmpty()
                    binding.noHistory.visibility = if (empty) View.VISIBLE else View.GONE
                    binding.listHistory.visibility = if (empty) View.GONE else View.VISIBLE
                    binding.txtRemoveAll.visibility = if (empty) View.GONE else View.VISIBLE
                }
            }
        }
    }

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
}
