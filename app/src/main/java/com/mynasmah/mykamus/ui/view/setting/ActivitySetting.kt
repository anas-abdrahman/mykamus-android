package com.mynasmah.mykamus.ui.view.setting

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mynasmah.mykamus.ui.designsystem.AdBanner
import com.mynasmah.mykamus.ui.designsystem.setComposeScreen
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mynasmah.mykamus.ui.screens.SettingsActions
import com.mynasmah.mykamus.ui.screens.SettingsScreen
import com.mynasmah.mykamus.ui.screens.SettingsUiState
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.preference.PreferenceManager
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.ui.view.about.ActivityAbout
import com.mynasmah.mykamus.ui.view.activity.ActivityBookmarks
import com.mynasmah.mykamus.ui.view.activity.ActivityHistory
import com.mynasmah.mykamus.ui.view.offline.ActivityOfflinePack
import com.mynasmah.mykamus.utils.AdConsent
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.FontPrefs
import com.mynasmah.mykamus.utils.setupEdgeToEdge

/**
 * Settings, the hub of the "More" destination of the bottom navigation. Each row opens a screen of its own (language,
 * appearance, the offline pack, about) or is a switch. What is not supported is not here: there are no notifications to
 * switch.
 */
class ActivitySetting : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        setupEdgeToEdge(darkHeader = false)
        super.onCreate(savedInstanceState)

        showComposeScreen()
    }

    override fun onResume() {
        super.onResume()
        resumed++
    }

    private fun currentLanguageName(): String {
        val locales = AppCompatDelegate.getApplicationLocales()
        return when (if (locales.isEmpty) "" else locales[0]?.language) {
            "ms" -> getString(R.string.language_malay)
            "en" -> getString(R.string.language_english)
            else -> getString(R.string.language_system)
        }
    }

    companion object {
        /** Light is the default (the owner's choice); the user can switch to dark or to the device's setting. */
        const val DEFAULT_THEME = "light"
    }

    /** Bumped when the screen is shown again, so the summaries (language, appearance) are read again. */
    private var resumed by mutableIntStateOf(0)

    private fun showComposeScreen() {

        val preferences = PreferenceManager.getDefaultSharedPreferences(this)
        var sarf by mutableStateOf(preferences.getBoolean(Constants.SARAF_ENABLE, true))
        var voice by mutableStateOf(preferences.getBoolean(Constants.PREF_VOICE_SEARCH, false))

        val actions = SettingsActions(
                onBack = { finish() },
                onLanguage = { startActivity(Intent(this, ActivityLanguage::class.java)) },
                onAppearance = { startActivity(Intent(this, ActivityAppearance::class.java)) },
                onOffline = { startActivity(Intent(this, ActivityOfflinePack::class.java)) },
                onSarf = { sarf = it; preferences.edit().putBoolean(Constants.SARAF_ENABLE, it).apply() },
                onVoice = { voice = it; preferences.edit().putBoolean(Constants.PREF_VOICE_SEARCH, it).apply() },
                onFavorites = { startActivity(Intent(this, ActivityBookmarks::class.java)) },
                onHistory = { startActivity(Intent(this, ActivityHistory::class.java)) },
                onShare = { shareApp() },
                onRate = { rateApp() },
                onContact = { startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + getString(R.string.about_email_address)))) },
                onPrivacy = { AdConsent.showPrivacyOptions(this) },
                onWebsite = { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Constants.WEB))) },
                onAbout = { startActivity(Intent(this, ActivityAbout::class.java)) },
        )

        setComposeScreen {
            val summaries = androidx.compose.runtime.remember(resumed) { currentSummaries() }
            SettingsScreen(
                    SettingsUiState(
                            languageName = summaries.first, appearanceSummary = summaries.second,
                            sarfEnabled = sarf,
                            voiceEnabled = voice,
                            privacyVisible = AdConsent.privacyOptionsRequired(this),
                            versionDetail = getString(R.string.app_version_detail),
                    ),
                    actions,
            )
        }
    }

    private fun shareApp() {
        val link = "https://play.google.com/store/apps/details?id=$packageName"
        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, getString(R.string.settings_share_text, link))
        startActivity(Intent.createChooser(send, getString(R.string.settings_share)))
    }

    /** Opens the store page; the web page when no store app is installed. */
    private fun rateApp() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")))
        } catch (e: android.content.ActivityNotFoundException) {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName")))
        }
    }

    /** The language name and the "Light · Small" line, as the View screen shows them. */
    private fun currentSummaries(): Pair<String, String> {
        val theme = when (PreferenceManager.getDefaultSharedPreferences(this).getString(Constants.PREF_THEME, DEFAULT_THEME)) {
            "dark" -> R.string.theme_dark
            "system" -> R.string.theme_system
            else -> R.string.theme_light
        }
        val size = when (FontPrefs.baseSp(this)) {
            FontPrefs.SMALL -> R.string.text_size_small
            FontPrefs.LARGE -> R.string.text_size_large
            FontPrefs.HUGE -> R.string.text_size_huge
            else -> R.string.text_size_medium
        }
        return currentLanguageName() to "${getString(theme)} · ${getString(size)}"
    }

}
