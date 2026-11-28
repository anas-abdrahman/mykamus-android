package com.mynasmah.mykamus.ui.view.activity

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.data.model.save.SaveBookmark
import com.mynasmah.mykamus.databinding.ActivityBookmarkBinding
import com.mynasmah.mykamus.ui.adapter.KamusAdapter
import com.mynasmah.mykamus.utils.addSystemBarPadding
import com.mynasmah.mykamus.utils.limitContentWidth
import com.mynasmah.mykamus.utils.loadAdaptiveBanner
import com.mynasmah.mykamus.utils.setupEdgeToEdge

class ActivityBookmarks : AppCompatActivity() {

    private lateinit var binding: ActivityBookmarkBinding

    internal lateinit var saveBookmark: SaveBookmark
    internal var favorites: List<Kamus>? = null

    internal var kamusAdapter: KamusAdapter? = null

    public override fun onCreate(savedInstanceState: Bundle?) {

        setupEdgeToEdge()
        super.onCreate(savedInstanceState)

        binding = ActivityBookmarkBinding.inflate(layoutInflater)
        setContentView(binding.root)
        limitContentWidth()

        binding.txtFav.addSystemBarPadding(top = true)
        binding.adContainerBookmark.addSystemBarPadding(bottom = true)
        binding.adContainerBookmark.loadAdaptiveBanner(this, getString(R.string.app_ads_bookmark))

        saveBookmark = SaveBookmark()
        favorites = saveBookmark.getBookmarks(this)
        binding.listFav.layoutManager = LinearLayoutManager(this, RecyclerView.VERTICAL, false)

        val saved = favorites

        if (saved != null && saved.isNotEmpty()) {

            binding.noBookmarks.visibility = View.GONE
            binding.listFav.visibility = View.VISIBLE

            setCountBookmark(saved.size)

            // newest bookmark first
            kamusAdapter = KamusAdapter(this, saved.reversed(), "favorite", R.layout.listview_kamus_favourite)

            binding.listFav.adapter = kamusAdapter

        } else {

            binding.txtFav.text = getString(R.string.bookmarks)
            binding.noBookmarks.visibility = View.VISIBLE
            binding.listFav.visibility = View.GONE

        }
    }

    fun setCountBookmark(count: Int) {

        val textOfFavorite = "Bookmarks ( $count )"

        binding.txtFav.text = textOfFavorite
    }

}
