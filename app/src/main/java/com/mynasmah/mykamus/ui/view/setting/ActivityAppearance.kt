package com.mynasmah.mykamus.ui.view.setting

import com.mynasmah.mykamus.ui.designsystem.setComposeScreen
import com.mynasmah.mykamus.ui.designsystem.useNewUi
import com.mynasmah.mykamus.ui.screens.AppearanceActions
import com.mynasmah.mykamus.ui.screens.AppearanceScreen
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.PreferenceManager
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.databinding.ActivityAppearanceBinding
import com.mynasmah.mykamus.ui.widget.SettingsRow
import com.mynasmah.mykamus.ui.ThemeCrossfade
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.FontPrefs
import com.mynasmah.mykamus.utils.ThemeMode
import com.mynasmah.mykamus.utils.addSystemBarPadding
import com.mynasmah.mykamus.utils.asArabic
import com.mynasmah.mykamus.utils.asLatin
import com.mynasmah.mykamus.utils.limitContentWidth
import com.mynasmah.mykamus.utils.setupEdgeToEdge

/**
 * Appearance: the theme (light, dark or the device's) and the text size. Both are saved in the app's preferences, so
 * they are still there the next time the app starts. The theme is applied at once (the screens that are open are
 * recreated); the text size shows in the preview below the choices and on the next screens that are opened.
 */
class ActivityAppearance : AppCompatActivity() {

    private lateinit var binding: ActivityAppearanceBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        setupEdgeToEdge(darkHeader = false)
        super.onCreate(savedInstanceState)

        // The redesign (Settings > New design): same behaviour, Compose screen.
        if (useNewUi()) {
            showComposeScreen()
            return
        }

        binding = ActivityAppearanceBinding.inflate(layoutInflater)
        setContentView(binding.root)
        limitContentWidth()

        binding.header.root.addSystemBarPadding(top = true)
        ThemeCrossfade.play(this)
        binding.root.addSystemBarPadding(bottom = true)
        binding.header.screenTitle.setText(R.string.appearance_title)
        binding.header.ivBack.setOnClickListener { finish() }

        val preferences = PreferenceManager.getDefaultSharedPreferences(this)

        // theme
        val themes = listOf<Pair<SettingsRow, String>>(
                binding.rowThemeLight to "light",
                binding.rowThemeDark to "dark",
                binding.rowThemeSystem to "system"
        )
        val currentTheme = preferences.getString(Constants.PREF_THEME, ActivitySetting.DEFAULT_THEME)

        for ((row, value) in themes) {
            row.setChosen(value == currentTheme)
            row.setOnClickListener {
                themes.forEach { (other, otherValue) -> other.setChosen(otherValue == value) }
                preferences.edit().putString(Constants.PREF_THEME, value).apply()
                if (value != currentTheme) {
                    // The screen is recreated in the new theme; a picture of this one fades away over it.
                    ThemeCrossfade.capture(this)
                    ThemeMode.apply(value)
                }
            }
        }

        // text size
        val sizes = listOf<Pair<SettingsRow, Float>>(
                binding.rowSizeSmall to FontPrefs.SMALL,
                binding.rowSizeMedium to FontPrefs.MEDIUM,
                binding.rowSizeLarge to FontPrefs.LARGE,
                binding.rowSizeHuge to FontPrefs.HUGE
        )
        val currentSize = FontPrefs.baseSp(this)

        for ((row, size) in sizes) {
            row.setChosen(size == currentSize)
            row.setOnClickListener {
                sizes.forEach { (other, otherSize) -> other.setChosen(otherSize == size) }
                FontPrefs.save(this, size)
                showPreview(size)
            }
        }

        showPreview(currentSize)
    }

    private fun showPreview(base: Float) {
        binding.previewArabic.asArabic(base, extra = 6f)
        binding.previewText.asLatin(base)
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
