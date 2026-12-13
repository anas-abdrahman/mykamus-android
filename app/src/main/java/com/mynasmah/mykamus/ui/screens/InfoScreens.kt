package com.mynasmah.mykamus.ui.screens

import android.text.format.Formatter
import android.widget.ImageView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.mynasmah.mykamus.R
import com.mynasmah.mykamus.data.OfflinePackInfo
import com.mynasmah.mykamus.ui.designsystem.MyKamusTheme
import com.mynasmah.mykamus.ui.designsystem.Spacing
import com.mynasmah.mykamus.ui.designsystem.components.KamusCard
import com.mynasmah.mykamus.ui.designsystem.components.ScreenScaffold

// ----------------------------------------------------------------------------------------------------------- About

class AboutActions(val onBack: () -> Unit, val onWebsite: () -> Unit, val onEmail: () -> Unit, val onPrivacyPolicy: () -> Unit)

@Composable
fun AboutScreen(versionDetail: String, actions: AboutActions) {
    ScreenScaffold(title = stringResource(R.string.about_title), onBack = actions.onBack) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(Spacing.screenGutter),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // The launcher icon is an adaptive icon, which Compose cannot paint: an ImageView does.
            AndroidView(
                factory = { ctx -> ImageView(ctx).apply { setImageResource(R.mipmap.ic_launcher) } },
                modifier = Modifier.padding(top = Spacing.md).size(96.dp),
            )
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(versionDetail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                stringResource(R.string.about_description),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            SettingsGroup(stringResource(R.string.about_section_credits)) {
                SettingsItem(stringResource(R.string.about_developer), summary = stringResource(R.string.about_developer_name), trailing = Trailing.None)
                SettingsDivider()
                SettingsItem(stringResource(R.string.about_open_web), icon = R.drawable.ic_ui_open_in_new, onClick = actions.onWebsite)
                SettingsDivider()
                SettingsItem(stringResource(R.string.about_send_email), icon = R.drawable.ic_ui_mail, onClick = actions.onEmail)
            }
            SettingsGroup(stringResource(R.string.about_section_legal)) {
                Text(
                    stringResource(R.string.about_legal_text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(Spacing.lg),
                )
                SettingsDivider()
                SettingsItem(stringResource(R.string.about_privacy_policy), icon = R.drawable.ic_ui_privacy, onClick = actions.onPrivacyPolicy)
            }
        }
    }
}

// ----------------------------------------------------------------------------------------------------- Offline pack

class OfflinePackActions(val onBack: () -> Unit, val onOpenDictionary: () -> Unit)

@Composable
fun OfflinePackScreen(info: OfflinePackInfo, actions: OfflinePackActions) {
    val context = LocalContext.current
    fun size(bytes: Long) = Formatter.formatFileSize(context, bytes)
    val statusColor = if (info.installed) MyKamusTheme.extended.success else MyKamusTheme.extended.warning

    ScreenScaffold(title = stringResource(R.string.offline_title), onBack = actions.onBack) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(Spacing.screenGutter), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            SettingsGroup(stringResource(R.string.offline_packs_section)) {
                Row(Modifier.fillMaxWidth().padding(Spacing.lg), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.offline_pack_name), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(stringResource(R.string.offline_pack_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = Spacing.md)) {
                        Icon(painterResource(if (info.installed) R.drawable.ic_ui_check_circle else R.drawable.ic_ui_warning), null, tint = statusColor)
                        Text(
                            stringResource(if (info.installed) R.string.offline_status_installed else R.string.offline_status_missing),
                            style = MaterialTheme.typography.labelLarge, color = statusColor, modifier = Modifier.padding(start = Spacing.xs),
                        )
                    }
                }
            }
            SettingsGroup(stringResource(R.string.offline_storage_section)) {
                StorageRow(stringResource(R.string.offline_size_label), size(info.dictionaryBytes))
                SettingsDivider(inset = Spacing.lg)
                StorageRow(stringResource(R.string.offline_index_label), size(info.suggestionIndexBytes))
                SettingsDivider(inset = Spacing.lg)
                StorageRow(stringResource(R.string.offline_total_label), size(info.totalBytes), bold = true)
                SettingsDivider(inset = Spacing.lg)
                StorageRow(stringResource(R.string.offline_free_label), size(info.freeBytes))
            }
            Button(onClick = actions.onOpenDictionary, modifier = Modifier.fillMaxWidth()) {
                Icon(painterResource(R.drawable.ic_ui_search), null)
                Text(stringResource(R.string.offline_open_dictionary), Modifier.padding(start = Spacing.sm))
            }
        }
    }
}

@Composable
private fun StorageRow(label: String, value: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        Text(
            value,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            color = if (bold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
