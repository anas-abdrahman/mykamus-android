package com.mynasmah.mykamus.ui.view.setting

import com.mynasmah.mykamus.ui.designsystem.setComposeScreen
import com.mynasmah.mykamus.ui.screens.LanguageActions
import com.mynasmah.mykamus.ui.screens.LanguageScreen
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.mynasmah.mykamus.utils.setupEdgeToEdge

/**
 * The language of the app's own text. Only the languages whose translation is complete are listed (English and Bahasa
 * Melayu); "System default" follows the device. AppCompat stores the choice and recreates the screens that are open.
 */
class ActivityLanguage : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        setupEdgeToEdge(darkHeader = false)
        super.onCreate(savedInstanceState)

        showComposeScreen()
    }

    private fun showComposeScreen() {
        val locales = AppCompatDelegate.getApplicationLocales()
        val current = if (locales.isEmpty) "" else locales[0]?.language.orEmpty()
        setComposeScreen {
            LanguageScreen(current, LanguageActions(
                    onBack = { finish() },
                    onSelect = { tag ->
                        AppCompatDelegate.setApplicationLocales(
                                if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag))
                    },
            ))
        }
    }

}
