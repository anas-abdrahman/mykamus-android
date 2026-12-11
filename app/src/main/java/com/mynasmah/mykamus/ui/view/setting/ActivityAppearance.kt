package com.mynasmah.mykamus.ui.view.setting

import com.mynasmah.mykamus.ui.designsystem.setComposeScreen
import com.mynasmah.mykamus.ui.screens.AppearanceActions
import com.mynasmah.mykamus.ui.screens.AppearanceScreen
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.PreferenceManager
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.FontPrefs
import com.mynasmah.mykamus.utils.ThemeMode
import com.mynasmah.mykamus.utils.setupEdgeToEdge

/**
 * Appearance: the theme (light, dark or the device's) and the text size. Both are saved in the app's preferences, so
 * they are still there the next time the app starts. The theme is applied at once (the screens that are open are
 * recreated); the text size shows in the preview below the choices and on the next screens that are opened.
 */
class ActivityAppearance : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        setupEdgeToEdge(darkHeader = false)
        super.onCreate(savedInstanceState)

        showComposeScreen()
    }

    private fun showComposeScreen() {
        val preferences = PreferenceManager.getDefaultSharedPreferences(this)
        val theme = preferences.getString(Constants.PREF_THEME, ActivitySetting.DEFAULT_THEME) ?: ActivitySetting.DEFAULT_THEME
        setComposeScreen {
            AppearanceScreen(theme, FontPrefs.baseSp(this), AppearanceActions(
                    onBack = { finish() },
                    onTheme = { value ->
                        preferences.edit().putString(Constants.PREF_THEME, value).apply()
                        // The screens that are open are recreated in the new theme.
                        if (value != theme) ThemeMode.apply(value)
                    },
                    onSize = { FontPrefs.save(this, it) },
            ))
        }
    }

}
