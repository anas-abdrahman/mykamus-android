package com.mynasmah.mykamus.ui.view.setting

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat

import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.utils.AdConsent
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.ThemeMode
import com.mynasmah.mykamus.utils.addSystemBarPadding
import com.mynasmah.mykamus.utils.limitContentWidth
import com.mynasmah.mykamus.utils.setupEdgeToEdge

class ActivitySetting : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        setupEdgeToEdge(darkHeader = false)
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_settings)
        findViewById<View>(R.id.settings_root).addSystemBarPadding(top = true, bottom = true)
        limitContentWidth()

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                    .replace(R.id.settings_container, SettingsFragment())
                    .commit()
        }
    }

    class SettingsFragment : PreferenceFragmentCompat() {

        private companion object {
            const val PREF_PRIVACY = "privacy_options"
        }

        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.preferences, rootKey)

            // Required by law where ad consent is asked (EEA, UK, some US states); hidden elsewhere.
            findPreference<Preference>(PREF_PRIVACY)?.apply {
                isVisible = AdConsent.privacyOptionsRequired(requireContext())
                setOnPreferenceClickListener {
                    AdConsent.showPrivacyOptions(requireActivity())
                    true
                }
            }

            findPreference<ListPreference>(Constants.PREF_THEME)?.apply {
                summaryProvider = ListPreference.SimpleSummaryProvider.getInstance()

                // Applying a new mode recreates the running screens, so the change shows at once.
                setOnPreferenceChangeListener { _, newValue ->
                    ThemeMode.apply(newValue as String)
                    true
                }
            }
        }
    }
}
