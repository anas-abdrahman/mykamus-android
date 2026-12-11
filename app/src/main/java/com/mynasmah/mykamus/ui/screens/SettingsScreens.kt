package com.mynasmah.mykamus.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.ui.designsystem.MyKamusTheme
import com.mynasmah.mykamus.ui.designsystem.Spacing
import com.mynasmah.mykamus.ui.designsystem.components.KamusCard
import com.mynasmah.mykamus.ui.designsystem.components.ScreenScaffold
import com.mynasmah.mykamus.utils.FontPrefs

/** A group title of a settings screen. */
@Composable
fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = Spacing.sm).semantics { heading() },
        )
        KamusCardNoPadding(content)
    }
}

@Composable
private fun KamusCardNoPadding(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) { Column(Modifier.fillMaxWidth(), content = content) }
}

@Composable
fun SettingsDivider(inset: androidx.compose.ui.unit.Dp = 72.dp) = HorizontalDivider(Modifier.padding(start = inset), color = MaterialTheme.colorScheme.outlineVariant)

/** What sits at the end of a [SettingsItem]. */
sealed interface Trailing {
    data object Chevron : Trailing
    data class Toggle(val checked: Boolean, val onChange: (Boolean) -> Unit) : Trailing
    data class Radio(val selected: Boolean) : Trailing
    data object None : Trailing
}

/** One row: an icon in a tinted tile, a title with an optional summary, and a chevron, switch or radio button. */
@Composable
fun SettingsItem(
    title: String,
    modifier: Modifier = Modifier,
    icon: Int? = null,
    summary: String? = null,
    trailing: Trailing = Trailing.Chevron,
    onClick: (() -> Unit)? = null,
) {
    val rowModifier = when {
        trailing is Trailing.Toggle -> Modifier.clickable(role = Role.Switch) { trailing.onChange(!trailing.checked) }
        onClick != null -> Modifier.clickable(role = if (trailing is Trailing.Radio) Role.RadioButton else Role.Button, onClick = onClick)
        else -> Modifier
    }
    Row(
        modifier.fillMaxWidth().then(rowModifier).heightIn(min = 64.dp).padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(44.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = if (icon != null) Spacing.md else 0.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (summary != null) Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        when (trailing) {
            Trailing.Chevron -> Icon(painterResource(R.drawable.ic_ui_chevron_right), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            is Trailing.Toggle -> Switch(checked = trailing.checked, onCheckedChange = null)
            is Trailing.Radio -> RadioButton(selected = trailing.selected, onClick = null)
            Trailing.None -> Unit
        }
    }
}

// ------------------------------------------------------------------------------------------------------ Settings

data class SettingsUiState(
    val languageName: String,
    val appearanceSummary: String,
    val sarfEnabled: Boolean,
    val voiceEnabled: Boolean,
    val privacyVisible: Boolean,
    val versionDetail: String,
)

class SettingsActions(
    val onBack: () -> Unit,
    val onLanguage: () -> Unit,
    val onAppearance: () -> Unit,
    val onOffline: () -> Unit,
    val onSarf: (Boolean) -> Unit,
    val onVoice: (Boolean) -> Unit,
    val onFavorites: () -> Unit,
    val onHistory: () -> Unit,
    val onShare: () -> Unit,
    val onRate: () -> Unit,
    val onContact: () -> Unit,
    val onPrivacy: () -> Unit,
    val onWebsite: () -> Unit,
    val onAbout: () -> Unit,
)

@Composable
fun SettingsScreen(ui: SettingsUiState, actions: SettingsActions) {
    ScreenScaffold(title = stringResource(R.string.settings_title), onBack = actions.onBack) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(Spacing.screenGutter),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            SettingsGroup(stringResource(R.string.settings_section_general)) {
                SettingsItem(stringResource(R.string.settings_language), icon = R.drawable.ic_ui_language, summary = ui.languageName, onClick = actions.onLanguage)
                SettingsDivider()
                SettingsItem(stringResource(R.string.settings_appearance), icon = R.drawable.ic_ui_contrast, summary = ui.appearanceSummary, onClick = actions.onAppearance)
                SettingsDivider()
                SettingsItem(stringResource(R.string.settings_offline), icon = R.drawable.ic_ui_download, summary = stringResource(R.string.settings_offline_sub), onClick = actions.onOffline)
            }
            SettingsGroup(stringResource(R.string.settings_section_search)) {
                SettingsItem(
                    stringResource(R.string.settings_suggestions), icon = R.drawable.ic_ui_search,
                    summary = stringResource(R.string.settings_suggestions_sub), trailing = Trailing.Toggle(ui.sarfEnabled, actions.onSarf),
                )
                SettingsDivider()
                SettingsItem(
                    stringResource(R.string.settings_voice), icon = R.drawable.ic_ui_mic,
                    summary = stringResource(R.string.settings_voice_sub), trailing = Trailing.Toggle(ui.voiceEnabled, actions.onVoice),
                )
            }
            SettingsGroup(stringResource(R.string.settings_section_library)) {
                SettingsItem(stringResource(R.string.settings_favorites), icon = R.drawable.ic_ui_favorite, summary = stringResource(R.string.settings_favorites_sub), onClick = actions.onFavorites)
                SettingsDivider()
                SettingsItem(stringResource(R.string.settings_history), icon = R.drawable.ic_ui_history, summary = stringResource(R.string.settings_history_sub), onClick = actions.onHistory)
            }
            SettingsGroup(stringResource(R.string.settings_section_support)) {
                SettingsItem(stringResource(R.string.settings_share), icon = R.drawable.ic_ui_share, summary = stringResource(R.string.settings_share_sub), onClick = actions.onShare)
                SettingsDivider()
                SettingsItem(stringResource(R.string.settings_rate), icon = R.drawable.ic_ui_check_circle, summary = stringResource(R.string.settings_rate_sub), onClick = actions.onRate)
                SettingsDivider()
                SettingsItem(stringResource(R.string.settings_contact), icon = R.drawable.ic_ui_mail, summary = stringResource(R.string.settings_contact_sub), onClick = actions.onContact)
            }
            SettingsGroup(stringResource(R.string.settings_section_about)) {
                if (ui.privacyVisible) {
                    SettingsItem(stringResource(R.string.settings_privacy), icon = R.drawable.ic_ui_privacy, summary = stringResource(R.string.settings_privacy_sub), onClick = actions.onPrivacy)
                    SettingsDivider()
                }
                SettingsItem(stringResource(R.string.settings_website), icon = R.drawable.ic_ui_open_in_new, onClick = actions.onWebsite)
                SettingsDivider()
                SettingsItem(stringResource(R.string.settings_about_row), icon = R.drawable.ic_ui_info, onClick = actions.onAbout)
            }
            Text(
                ui.versionDetail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.lg),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

// ------------------------------------------------------------------------------------------------------ Language

class LanguageActions(val onBack: () -> Unit, val onSelect: (tag: String) -> Unit)

/** [current] is "" (the device's language), "en" or "ms". */
@Composable
fun LanguageScreen(current: String, actions: LanguageActions) {
    var chosen by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(current) }
    ScreenScaffold(title = stringResource(R.string.language_title), onBack = actions.onBack) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(Spacing.screenGutter), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            Text(stringResource(R.string.language_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            KamusCardNoPadding {
                listOf("" to R.string.language_system, "en" to R.string.language_english, "ms" to R.string.language_malay).forEachIndexed { index, (tag, label) ->
                    if (index > 0) SettingsDivider(inset = Spacing.lg)
                    SettingsItem(stringResource(label), trailing = Trailing.Radio(chosen == tag), onClick = { chosen = tag; actions.onSelect(tag) })
                }
            }
            Text(stringResource(R.string.language_dictionary_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ----------------------------------------------------------------------------------------------------- Appearance

class AppearanceActions(val onBack: () -> Unit, val onTheme: (String) -> Unit, val onSize: (Float) -> Unit)

@Composable
fun AppearanceScreen(theme: String, size: Float, actions: AppearanceActions) {
    var chosenTheme by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(theme) }
    var chosenSize by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(size) }

    ScreenScaffold(title = stringResource(R.string.appearance_title), onBack = actions.onBack) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(Spacing.screenGutter), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            SettingsGroup(stringResource(R.string.appearance_theme)) {
                listOf("light" to R.string.theme_light, "dark" to R.string.theme_dark, "system" to R.string.theme_system).forEachIndexed { index, (value, label) ->
                    if (index > 0) SettingsDivider(inset = Spacing.lg)
                    SettingsItem(stringResource(label), trailing = Trailing.Radio(chosenTheme == value), onClick = { chosenTheme = value; actions.onTheme(value) })
                }
            }
            SettingsGroup(stringResource(R.string.appearance_text_size)) {
                listOf(
                    FontPrefs.SMALL to R.string.text_size_small, FontPrefs.MEDIUM to R.string.text_size_medium,
                    FontPrefs.LARGE to R.string.text_size_large, FontPrefs.HUGE to R.string.text_size_huge,
                ).forEachIndexed { index, (value, label) ->
                    if (index > 0) SettingsDivider(inset = Spacing.lg)
                    SettingsItem(stringResource(label), trailing = Trailing.Radio(chosenSize == value), onClick = { chosenSize = value; actions.onSize(value) })
                }
            }
            // A preview of the chosen size, drawn the way the words are drawn in the results.
            KamusCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.text_size_preview_label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(
                    stringResource(R.string.text_size_preview_arabic),
                    style = MyKamusTheme.script.arabicHeadword.merge(TextStyle(textDirection = TextDirection.Rtl, fontSize = (chosenSize + 16f).sp)),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
                )
                Text(
                    stringResource(R.string.text_size_preview_text),
                    style = MaterialTheme.typography.bodyLarge.merge(TextStyle(fontSize = (chosenSize + 2f).sp)),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
