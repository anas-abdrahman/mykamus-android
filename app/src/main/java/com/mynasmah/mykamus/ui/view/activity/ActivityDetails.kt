package com.mynasmah.mykamus.ui.view.activity

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.snackbar.Snackbar
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.databinding.ActivityDetailsBinding
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.addSystemBarPadding
import com.mynasmah.mykamus.utils.limitContentWidth
import com.mynasmah.mykamus.utils.loadAdaptiveBanner
import com.mynasmah.mykamus.utils.setupEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/** One word with its meanings: bookmark it, copy a line, share it, change the text size. */
@AndroidEntryPoint
class ActivityDetails : AppCompatActivity() {

    private val viewModel: DetailsViewModel by viewModels()

    private lateinit var binding: ActivityDetailsBinding

    override fun onCreate(savedInstanceState: Bundle?) {

        setupEdgeToEdge()
        super.onCreate(savedInstanceState)

        binding = ActivityDetailsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        limitContentWidth()

        binding.header.addSystemBarPadding(top = true)
        binding.adContainerDetails.addSystemBarPadding(bottom = true)
        binding.adContainerDetails.loadAdaptiveBanner(this, getString(R.string.app_ads_details))

        val kamus = viewModel.kamus
        val arab2 = kamus.arab_2.orEmpty()
        val english = kamus.english.orEmpty()

        binding.erti1.text = kamus.arab_1
        binding.erti3.text = kamus.melayu

        if (arab2 == Constants.EXTRA_EMPTY) {
            binding.erti2.visibility = View.GONE
        } else {
            binding.erti2.text = arab2
        }

        if (english == Constants.EXTRA_EMPTY) {
            binding.label2.visibility = View.GONE
            binding.erti4.visibility = View.GONE
        } else {
            binding.erti4.text = english
        }

        for (line in listOf(binding.erti1, binding.erti2, binding.erti3, binding.erti4)) {
            line.setOnClickListener { copyToClipboard(it as TextView) }
        }

        binding.ivBack.setOnClickListener { finish() }

        binding.btnFav.setOnClickListener { view ->

            // The star has already flipped itself by the time this runs.
            val bookmarked = viewModel.setBookmarked(binding.btnFav.isChecked)

            Snackbar.make(view, if (bookmarked) R.string.bookmark_added else R.string.bookmark_removed, Snackbar.LENGTH_SHORT).show()
        }

        binding.btnShare.setOnClickListener {
            Constants.shareText(this, viewModel.language, kamus.arab_1.orEmpty(), arab2, kamus.melayu.orEmpty(), english)
        }

        binding.ivFontUp.setOnClickListener { viewModel.biggerFont() }
        binding.ivFontDown.setOnClickListener { viewModel.smallerFont() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {

                launch {
                    viewModel.isBookmarked.collect { if (binding.btnFav.isChecked != it) binding.btnFav.isChecked = it }
                }

                launch {
                    viewModel.fontSize.collect { size ->
                        binding.erti1.textSize = size + 4
                        binding.erti2.textSize = size
                        binding.erti3.textSize = size
                        binding.erti4.textSize = size
                    }
                }
            }
        }
    }

    private fun copyToClipboard(line: TextView) {

        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("mykamus", line.text))

        Snackbar.make(line, R.string.copied_to_clipboard, Snackbar.LENGTH_SHORT).show()
    }
}
