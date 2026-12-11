package com.mynasmah.mykamus.ui.view.setting

import com.mynasmah.mykamus.ui.designsystem.setComposeScreen
import com.mynasmah.mykamus.ui.designsystem.useNewUi
import com.mynasmah.mykamus.ui.screens.LanguageActions
import com.mynasmah.mykamus.ui.screens.LanguageScreen
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.databinding.ActivityLanguageBinding
import com.mynasmah.mykamus.ui.widget.SettingsRow
import com.mynasmah.mykamus.utils.addSystemBarPadding
import com.mynasmah.mykamus.utils.limitContentWidth
import com.mynasmah.mykamus.utils.setupEdgeToEdge

/**
 * The language of the app's own text. Only the languages whose translation is complete are listed (English and Bahasa
 * Melayu); "System default" follows the device. AppCompat stores the choice and recreates the screens that are open.
 */
class ActivityLanguage : AppCompatActivity() {

    private lateinit var binding: ActivityLanguageBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        setupEdgeToEdge(darkHeader = false)
        super.onCreate(savedInstanceState)

        // The redesign (Settings > New design): same behaviour, Compose screen.
        if (useNewUi()) {
            showComposeScreen()
            return
        }

        binding = ActivityLanguageBinding.inflate(layoutInflater)
        setContentView(binding.root)
        limitContentWidth()

        binding.header.root.addSystemBarPadding(top = true)
        binding.root.addSystemBarPadding(bottom = true)
        binding.header.screenTitle.setText(R.string.language_title)
        binding.header.ivBack.setOnClickListener { finish() }

        val choices = listOf<Pair<SettingsRow, String>>(
                binding.rowLangSystem to "",
                binding.rowLangEn to "en",
                binding.rowLangMs to "ms"
        )

        val locales = AppCompatDelegate.getApplicationLocales()
        val current = if (locales.isEmpty) "" else locales[0]?.language.orEmpty()

        for ((row, tag) in choices) {
            row.setChosen(tag == current)
            row.setOnClickListener {
                choices.forEach { (other, otherTag) -> other.setChosen(otherTag == tag) }
                AppCompatDelegate.setApplicationLocales(
                        if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag)
                )
            }
        }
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
