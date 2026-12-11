package com.mynasmah.mykamus.ui.view.activity

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.preference.PreferenceManager
import com.mynasmah.mykamus.ui.designsystem.MyKamusTheme
import com.mynasmah.mykamus.ui.details.DetailsActions
import com.mynasmah.mykamus.ui.details.DetailsScreen
import com.mynasmah.mykamus.ui.details.DetailsUiState
import com.mynasmah.mykamus.voice.Pronouncer
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.widget.TextViewCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.snackbar.Snackbar
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.databinding.ActivityDetailsBinding
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.FontPrefs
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

        setupEdgeToEdge(darkHeader = false)
        super.onCreate(savedInstanceState)

        // The redesign's details screen (Settings > New design). The View screen below stays the default.
        if (PreferenceManager.getDefaultSharedPreferences(this).getBoolean(Constants.NEW_UI_ENABLED, false)) {
            showComposeDetails(savedInstanceState)
            return
        }

        binding = ActivityDetailsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        limitContentWidth()

        binding.header.root.addSystemBarPadding(top = true)
        binding.adContainerDetails.addSystemBarPadding(bottom = true)
        binding.adContainerDetails.loadAdaptiveBanner(this, getString(R.string.app_ads_details))

        // The text size chosen in Appearance is where this screen starts; the A- / A+ buttons change it for this word only.
        if (savedInstanceState == null) viewModel.setFontSize(FontPrefs.baseSp(this))

        binding.header.screenTitle.setText(R.string.details_title)
        binding.header.ivBack.setOnClickListener { finish() }

        layoutInflater.inflate(R.layout.view_font_actions, binding.header.screenActions, true)
        val fontDown = binding.header.screenActions.findViewById<View>(R.id.iv_font_down)
        val fontUp = binding.header.screenActions.findViewById<View>(R.id.iv_font_up)

        val kamus = viewModel.kamus
        val arab2 = kamus.arab_2.orEmpty()
        val english = kamus.english.orEmpty()
        val melayu = kamus.melayu.orEmpty()

        binding.erti1.text = kamus.arab_1
        binding.erti3.text = melayu

        if (arab2.isBlank() || arab2 == Constants.EXTRA_EMPTY) {
            binding.erti2.visibility = View.GONE
        } else {
            binding.erti2.text = arab2
        }

        if (melayu.isBlank() || melayu == Constants.EXTRA_EMPTY) {
            binding.label1.visibility = View.GONE
            binding.cardMalay.visibility = View.GONE
        }

        if (english.isBlank() || english == Constants.EXTRA_EMPTY) {
            binding.label2.visibility = View.GONE
            binding.cardEnglish.visibility = View.GONE
        } else {
            binding.erti4.text = english
        }

        // the hairline between the two meanings is only there when both are
        binding.dividerMeanings.visibility =
                if (binding.cardMalay.visibility == View.VISIBLE && binding.cardEnglish.visibility == View.VISIBLE) View.VISIBLE else View.GONE

        for (line in listOf(binding.erti1, binding.erti2, binding.erti3, binding.erti4)) {
            line.setOnClickListener { copyToClipboard(it as TextView) }
        }

        // A tap anywhere on a wide button does what its icon does.
        binding.tileFav.setOnClickListener { binding.btnFav.performClick() }
        binding.tileShare.setOnClickListener { binding.btnShare.performClick() }

        binding.btnFav.setOnClickListener { view ->

            // The star has already flipped itself by the time this runs.
            val bookmarked = viewModel.setBookmarked(binding.btnFav.isChecked)

            Snackbar.make(view, if (bookmarked) R.string.bookmark_added else R.string.bookmark_removed, Snackbar.LENGTH_SHORT).show()
        }

        binding.btnShare.setOnClickListener {
            Constants.shareText(this, viewModel.language, kamus.arab_1.orEmpty(), arab2, melayu, english)
        }

        fontUp.setOnClickListener { viewModel.biggerFont() }
        fontDown.setOnClickListener { viewModel.smallerFont() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {

                launch {
                    viewModel.isBookmarked.collect { if (binding.btnFav.isChecked != it) binding.btnFav.isChecked = it }
                }

                launch {
                    viewModel.fontSize.collect { size ->
                        // The Arabic word is the largest thing on the screen, but not more: the vowel marks need the room.
                        binding.erti1.textSize = size + 14
                        binding.erti2.textSize = size + 4
                        binding.erti3.textSize = size + 2
                        binding.erti4.textSize = size + 2
                    }
                }
            }
        }
    }

    /** The Compose details screen: the same view model, and the same copy, share, favorite and text size behaviour. */
    private fun showComposeDetails(savedInstanceState: Bundle?) {

        if (savedInstanceState == null) viewModel.setFontSize(FontPrefs.baseSp(this))

        val pronouncer = Pronouncer(this, this) { Toast.makeText(this, R.string.speak_unavailable, Toast.LENGTH_LONG).show() }
        val kamus = viewModel.kamus

        val actions = DetailsActions(
                onBack = { finish() },
                onBookmark = { viewModel.setBookmarked(it) },
                onShare = { Constants.shareText(this, viewModel.language, kamus.arab_1.orEmpty(), kamus.arab_2.orEmpty(), kamus.melayu.orEmpty(), kamus.english.orEmpty()) },
                onBigger = viewModel::biggerFont,
                onSmaller = viewModel::smallerFont,
                onSpeak = { text, language -> pronouncer.speak(text, language.text) },
                onCopy = { text ->
                    (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("mykamus", text))
                },
        )

        val compose = ComposeView(this).apply {
            setContent {
                MyKamusTheme {
                    val bookmarked by viewModel.isBookmarked.collectAsStateWithLifecycle()
                    val size by viewModel.fontSize.collectAsStateWithLifecycle()
                    DetailsScreen(
                            ui = DetailsUiState(kamus, bookmarked, textScale = size / DetailsViewModel.DEFAULT_FONT_SIZE),
                            actions = actions,
                            bottomBar = {
                                AndroidView(
                                        factory = { ctx -> FrameLayout(ctx).also { it.loadAdaptiveBanner(this@ActivityDetails, getString(R.string.app_ads_details)) } },
                                        modifier = Modifier.fillMaxWidth(),
                                )
                            },
                    )
                }
            }
        }
        setContentView(compose)
        limitContentWidth()
        // The header is dark blue: light status bar icons.
        WindowCompat.getInsetsController(window, compose).isAppearanceLightStatusBars = false
    }

    private val restoreCopyIcon = HashMap<TextView, Runnable>()

    private fun copyToClipboard(line: TextView) {

        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("mykamus", line.text))

        showCopied(line)

        Snackbar.make(line, R.string.copied_to_clipboard, Snackbar.LENGTH_SHORT).show()
    }

    /**
     * The copy icon at the end of a line becomes a check mark for a moment: the copy worked. (The Arabic lines have no icon;
     * the message tells them.)
     */
    private fun showCopied(line: TextView) {

        val original = TextViewCompat.getCompoundDrawablesRelative(line)[2] ?: return

        restoreCopyIcon.remove(line)?.let { line.removeCallbacks(it) }

        val check = ContextCompat.getDrawable(this, R.drawable.ic_ui_check_circle)
        line.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, check, null)
        TextViewCompat.setCompoundDrawableTintList(line, ColorStateList.valueOf(ContextCompat.getColor(this, R.color.state_success)))

        val restore = Runnable {
            line.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, original, null)
            TextViewCompat.setCompoundDrawableTintList(line, ColorStateList.valueOf(ContextCompat.getColor(this, R.color.icon_default)))
            restoreCopyIcon.remove(line)
        }
        restoreCopyIcon[line] = restore
        line.postDelayed(restore, COPIED_MILLIS)
    }

    override fun onDestroy() {
        restoreCopyIcon.forEach { (line, restore) -> line.removeCallbacks(restore) }
        restoreCopyIcon.clear()
        super.onDestroy()
    }

    companion object {

        private const val COPIED_MILLIS = 1400L

        /** The intent that opens the details of [kamus] as found on the page of [language]. */
        fun intent(context: android.content.Context, language: String?, kamus: com.mynasmah.mykamus.data.model.Kamus): android.content.Intent =
                android.content.Intent(context, ActivityDetails::class.java)
                        .putExtra(Constants.EXTRA_BAHASA, language)
                        .putExtra(Constants.EXTRA_ERTI_0, kamus.id)
                        .putExtra(Constants.EXTRA_ERTI_1, kamus.arab_1)
                        .putExtra(Constants.EXTRA_ERTI_2, kamus.arab_2)
                        .putExtra(Constants.EXTRA_ERTI_3, kamus.melayu)
                        .putExtra(Constants.EXTRA_ERTI_4, kamus.english)
    }
}
