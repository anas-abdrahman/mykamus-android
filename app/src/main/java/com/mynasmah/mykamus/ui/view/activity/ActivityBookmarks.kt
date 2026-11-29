package com.mynasmah.mykamus.ui.view.activity

import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.snackbar.Snackbar
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.databinding.ActivityBookmarkBinding
import com.mynasmah.mykamus.ui.adapter.KamusAdapter
import com.mynasmah.mykamus.utils.addSystemBarPadding
import com.mynasmah.mykamus.utils.limitContentWidth
import com.mynasmah.mykamus.utils.loadAdaptiveBanner
import com.mynasmah.mykamus.utils.setupEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/** The bookmarked words, newest first. A removed bookmark leaves the list at once; the message offers to undo it. */
@AndroidEntryPoint
class ActivityBookmarks : AppCompatActivity() {

    private val viewModel: BookmarksViewModel by viewModels()

    private lateinit var binding: ActivityBookmarkBinding

    public override fun onCreate(savedInstanceState: Bundle?) {

        setupEdgeToEdge()
        super.onCreate(savedInstanceState)

        binding = ActivityBookmarkBinding.inflate(layoutInflater)
        setContentView(binding.root)
        limitContentWidth()

        binding.txtFav.addSystemBarPadding(top = true)
        binding.adContainerBookmark.addSystemBarPadding(bottom = true)
        binding.adContainerBookmark.loadAdaptiveBanner(this, getString(R.string.app_ads_bookmark))

        binding.listFav.layoutManager = LinearLayoutManager(this, RecyclerView.VERTICAL, false)

        // Every row on this screen is a bookmark, so a star turned off removes the row.
        val adapter = KamusAdapter(
                language = "favorite",
                layout = R.layout.listview_kamus_favourite,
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
        binding.listFav.adapter = adapter

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.ids.collect { adapter.bookmarkedIds = it } }
                launch { viewModel.bookmarks.collect { show(adapter, it) } }
            }
        }
    }

    private fun show(adapter: KamusAdapter, bookmarks: List<Kamus>) {

        val empty = bookmarks.isEmpty()

        binding.noBookmarks.visibility = if (empty) View.VISIBLE else View.GONE
        binding.listFav.visibility = if (empty) View.GONE else View.VISIBLE
        binding.txtFav.text = if (empty) getString(R.string.bookmarks) else getString(R.string.bookmarks_count, bookmarks.size)

        adapter.submitList(bookmarks)
    }
}
