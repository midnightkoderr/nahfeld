package com.nahfeld.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nahfeld.R
import com.nahfeld.ui.dynamicColorSupported
import com.nahfeld.vault.BackupPage
import com.nahfeld.vault.Vault

@Composable
fun SettingsScreen(
    settings: AppSettings,
    vault: Vault,
    onPlatformSoundsChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var backupOpen by rememberSaveable { mutableStateOf(false) }
    if (backupOpen) {
        BackupPage(vault, onClose = { backupOpen = false }, modifier)
        return
    }
    val context = LocalContext.current
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.tab_settings),
            Modifier.padding(horizontal = 16.dp),
            style = MaterialTheme.typography.headlineMedium,
        )

        Section(R.string.section_backup)
        LinkRow(stringResource(R.string.backup_and_restore), backupSummary(vault)) { backupOpen = true }

        Section(R.string.section_tags)
        SwitchRow(
            stringResource(R.string.vibration),
            stringResource(R.string.vibration_hint),
            settings.vibration,
        ) { settings.vibration = it }
        SwitchRow(
            stringResource(R.string.write_sounds),
            stringResource(R.string.write_sounds_hint),
            settings.writeSounds,
        ) { settings.writeSounds = it }
        SwitchRow(
            stringResource(R.string.platform_sounds),
            stringResource(R.string.platform_sounds_hint),
            settings.platformSounds,
            onPlatformSoundsChange,
        )
        LinkRow(stringResource(R.string.nfc_settings), stringResource(R.string.nfc_settings_hint)) {
            context.open(Intent(Settings.ACTION_NFC_SETTINGS), R.string.nfc_absent)
        }

        Section(R.string.section_appearance)
        if (dynamicColorSupported) {
            SwitchRow(
                stringResource(R.string.dynamic_color),
                stringResource(R.string.dynamic_color_hint),
                settings.dynamicColor,
            ) { settings.dynamicColor = it }
        }
        AppIconPicker(Modifier.padding(horizontal = 16.dp, vertical = 12.dp))

        Section(R.string.section_about)
        val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
        TextRow(stringResource(R.string.version, version), stringResource(R.string.about_hint))
        TextRow(stringResource(R.string.privacy), stringResource(R.string.privacy_hint))
        LinkRow(stringResource(R.string.source_code), SOURCE_URL.removePrefix("https://")) {
            context.open(Intent(Intent.ACTION_VIEW, SOURCE_URL.toUri()), R.string.no_browser)
        }
        LinkRow(stringResource(R.string.license), stringResource(R.string.license_hint)) {
            context.open(Intent(Intent.ACTION_VIEW, "$SOURCE_URL/blob/main/LICENSE".toUri()), R.string.no_browser)
        }
    }
}

private const val SOURCE_URL = "https://github.com/midnightkoderr/nahfeld"

/** Shows [missing] if no app can open [intent]. */
private fun Context.open(intent: Intent, missing: Int) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, missing, Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun backupSummary(vault: Vault): String {
    val state by vault.backups.state.collectAsStateWithLifecycle()
    return when {
        state.problem != null -> stringResource(R.string.backup_summary_problem)
        state.folder == null -> stringResource(R.string.backup_folder_none)
        else -> state.folderName ?: stringResource(R.string.backup_folder_unnamed)
    }
}

@Composable
private fun Section(title: Int) {
    Text(
        stringResource(title),
        Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun LinkRow(title: String, hint: String, onClick: () -> Unit) =
    TextRow(title, hint, Modifier.clickable(role = Role.Button, onClick = onClick))

@Composable
private fun TextRow(title: String, hint: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
            hint,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SwitchRow(title: String, hint: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                hint,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked, onCheckedChange = null)
    }
}
