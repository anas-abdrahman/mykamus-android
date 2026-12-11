package com.mynasmah.mykamus.ui.view.setting

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mynasmah.mykamus.ui.designsystem.AdBanner
import com.mynasmah.mykamus.ui.designsystem.setComposeScreen
import com.mynasmah.mykamus.ui.designsystem.useNewUi
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mynasmah.mykamus.ui.screens.SettingsActions
import com.mynasmah.mykamus.ui.screens.SettingsScreen
import com.mynasmah.mykamus.ui.screens.SettingsUiState
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.preference.PreferenceManager
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.databinding.ActivitySettingsBinding
import com.mynasmah.mykamus.ui.view.about.ActivityAbout
import com.mynasmah.mykamus.ui.view.offline.ActivityOfflinePack
import com.mynasmah.mykamus.utils.AdConsent
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.FontPrefs
import com.mynasmah.mykamus.utils.addSystemBarPadding
import com.mynasmah.mykamus.utils.limitContentWidth
import com.mynasmah.mykamus.utils.setupEdgeToEdge

/**
 * Settings, the hub of the "More" destination of the bottom navigation. Each row opens a screen of its own (language,
 * appearance, the offline pack, about) or is a switch. What is not supported is not here: there are no notifications to
 * switch.
 */
class ActivitySetting : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        setupEdgeToEdge(darkHeader = false)
        super.onCreate(savedInstanceState)

        // The redesign (Settings > New design): same behaviour, Compose screen.
        if (useNewUi()) {
            showComposeScreen()
            return
        }

        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        limitContentWidth()

        binding.header.root.addSystemBarPadding(top = true)

        binding.header.ivBack.setOnClickListener { finish() }
        binding.header.screenTitle.setText(R.string.settings_title)

        binding.rowLanguage.setOnClickListener { startActivity(Intent(this, ActivityLanguage::class.java)) }
        binding.rowAppearance.setOnClickListener { startActivity(Intent(this, ActivityAppearance::class.java)) }
        binding.rowOffline.setOnClickListener { startActivity(Intent(this, ActivityOfflinePack::class.java)) }
        binding.rowAbout.setOnClickListener { startActivity(Intent(this, ActivityAbout::class.java)) }
        binding.rowWebsite.setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Constants.WEB))) }

        // Whether Arabic words typed in another form are matched too (the sarf rules of the Arabic search).
        val preferences = PreferenceManager.getDefaultSharedPreferences(this)
        binding.rowSuggestions.isToggled = preferences.getBoolean(Constants.SARAF_ENABLE, true)
        binding.rowSuggestions.onToggled { preferences.edit().putBoolean(Constants.SARAF_ENABLE, it).apply() }

        // The preview of the Compose home screen. Applies at once: the main screen is restarted so the other one is shown.
        binding.rowNewUi.isToggled = preferences.getBoolean(Constants.NEW_UI_ENABLED, false)
        binding.rowNewUi.onToggled {
            preferences.edit().putBoolean(Constants.NEW_UI_ENABLED, it).apply()
            startActivity(Intent(this, com.mynasmah.mykamus.ui.view.activity.MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        }

        // Required by law where ad consent is asked (EEA, UK, some US states); hidden elsewhere.
        binding.rowPrivacy.visibility = if (AdConsent.privacyOptionsRequired(this)) View.VISIBLE else View.GONE
        binding.rowPrivacy.setOnClickListener { AdConsent.showPrivacyOptions(this) }
    }

    override fun onResume() {
        super.onResume()
        if (useNewUi()) { resumed++; return }
        showCurrentChoices()
    }

    /** What is chosen now, as the summary of the row that changes it. */
    private fun showCurrentChoices() {

        binding.rowLanguage.setSummary(currentLanguageName())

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
        binding.rowAppearance.setSummary("${getString(theme)} · ${getString(size)}")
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
        var newUi by mutableStateOf(preferences.getBoolean(Constants.NEW_UI_ENABLED, false))

        val actions = SettingsActions(
                onBack = { finish() },
                onLanguage = { startActivity(Intent(this, ActivityLanguage::class.java)) },
                onAppearance = { startActivity(Intent(this, ActivityAppearance::class.java)) },
                onOffline = { startActivity(Intent(this, ActivityOfflinePack::class.java)) },
                onSarf = { sarf = it; preferences.edit().putBoolean(Constants.SARAF_ENABLE, it).apply() },
                onNewUi = {
                    newUi = it
                    preferences.edit().putBoolean(Constants.NEW_UI_ENABLED, it).apply()
                    startActivity(Intent(this, com.mynasmah.mykamus.ui.view.activity.MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                },
                onPrivacy = { AdConsent.showPrivacyOptions(this) },
                onWebsite = { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Constants.WEB))) },
                onAbout = { startActivity(Intent(this, ActivityAbout::class.java)) },
        )

        setComposeScreen {
            val summaries = androidx.compose.runtime.remember(resumed) { currentSummaries() }
            SettingsScreen(
                    SettingsUiState(
                            languageName = summaries.first, appearanceSummary = summaries.second,
                            sarfEnabled = sarf, newUiEnabled = newUi,
                            privacyVisible = AdConsent.privacyOptionsRequired(this),
                            versionDetail = getString(R.string.app_version_detail),
                    ),
                    actions,
            )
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
