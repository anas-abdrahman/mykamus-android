package com.mynasmah.mykamus.ui.view.activity

import androidx.core.net.toUri
import android.content.Intent
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mynasmah.mykamus.ui.designsystem.MyKamusTheme
import com.mynasmah.mykamus.ui.details.DetailsActions
import com.mynasmah.mykamus.ui.details.DetailsScreen
import com.mynasmah.mykamus.ui.details.DetailsUiState
import com.mynasmah.mykamus.voice.Pronouncer
import androidx.appcompat.app.AppCompatActivity
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.FontPrefs
import com.mynasmah.mykamus.utils.limitContentWidth
import com.mynasmah.mykamus.utils.loadAdaptiveBanner
import com.mynasmah.mykamus.utils.setupEdgeToEdge
import com.mynasmah.mykamus.data.RatingPrompt
import com.mynasmah.mykamus.ui.details.ShareCard
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** One word with its meanings: bookmark it, copy a line, share it, change the text size. */
@AndroidEntryPoint
class ActivityDetails : AppCompatActivity() {

    private val viewModel: DetailsViewModel by viewModels()
    private val reporter: ReportViewModel by viewModels()
    private val related: RelatedViewModel by viewModels()

    @Inject lateinit var rating: RatingPrompt

    override fun onCreate(savedInstanceState: Bundle?) {

        setupEdgeToEdge(darkHeader = false)
        super.onCreate(savedInstanceState)

        showComposeDetails(savedInstanceState)
        if (savedInstanceState == null) rating.wordOpened()
    }

    /** The Compose details screen: the same view model, and the same copy, share, favorite and text size behaviour. */
    private fun showComposeDetails(savedInstanceState: Bundle?) {

        if (savedInstanceState == null) viewModel.setFontSize(FontPrefs.baseSp(this))

        val pronouncer = Pronouncer(this, this) { Toast.makeText(this, R.string.speak_unavailable, Toast.LENGTH_LONG).show() }
        val kamus = viewModel.kamus
        related.load(kamus.id)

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
                onReport = { reporter.send(kamus.id, it) },
                onSuggest = { related.related.value.suggestUrl?.let { open(it) } },
                onShareImage = { ShareCard.share(this, kamus) },
                onOpenWord = { startActivity(intent(this, viewModel.language, it)) },
        )

        val compose = ComposeView(this).apply {
            setContent {
                MyKamusTheme {
                    val bookmarked by viewModel.isBookmarked.collectAsStateWithLifecycle()
                    val size by viewModel.fontSize.collectAsStateWithLifecycle()
                    val report by reporter.status.collectAsStateWithLifecycle()
                    val online by related.related.collectAsStateWithLifecycle()
                    DetailsScreen(
                            ui = DetailsUiState(kamus, bookmarked, textScale = size / DetailsViewModel.DEFAULT_FONT_SIZE, report = report,
                                    related = online.words, canSuggest = online.suggestUrl != null),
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
    }

    companion object {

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
    /** The community pages are on the website, so they open in the browser, where Google sign-in works. */
    private fun open(address: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, address.toUri()))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.suggest_no_browser, Toast.LENGTH_LONG).show()
        }
    }
}
