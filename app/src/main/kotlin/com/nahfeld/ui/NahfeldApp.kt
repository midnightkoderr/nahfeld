package com.nahfeld.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nahfeld.MainViewModel
import com.nahfeld.R
import com.nahfeld.scan.ScanScreen
import com.nahfeld.settings.AppSettings
import com.nahfeld.settings.SettingsScreen
import com.nahfeld.vault.Vault
import com.nahfeld.vault.VaultScreen
import com.nahfeld.write.WriteScreen
import com.nahfeld.write.WriteSheet

/** The entries of the bottom bar, in order. */
enum class AppTab(@StringRes val label: Int, @DrawableRes val icon: Int) {
    SCAN(R.string.tab_scan, R.drawable.ic_scan),
    WRITE(R.string.tab_write, R.drawable.ic_write),
    VAULT(R.string.tab_vault, R.drawable.ic_vault),
    SETTINGS(R.string.tab_settings, R.drawable.ic_settings),
}

@Composable
fun NahfeldApp(model: MainViewModel, settings: AppSettings, onPlatformSoundsChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val vault = remember { Vault.get(context) }
    val savedTabs = rememberSaveableStateHolder()
    BackHandler(model.tab != AppTab.SCAN) { model.tab = AppTab.SCAN }
    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                AppTab.entries.forEach { tab ->
                    val selected = tab == model.tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { model.tab = tab },
                        icon = {
                            Icon(
                                painterResource(tab.icon),
                                contentDescription = null,
                                Modifier
                                    .border(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.outline else Color.Transparent,
                                        CircleShape,
                                    )
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                            )
                        },
                        label = { Text(stringResource(tab.label)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = Color.Transparent,
                        ),
                    )
                }
            }
        },
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        val modifier = Modifier.padding(padding).consumeWindowInsets(padding)
        savedTabs.SaveableStateProvider(model.tab) {
            when (model.tab) {
                AppTab.SCAN -> ScanScreen(model, vault, modifier)
                AppTab.WRITE -> WriteScreen(model, modifier)
                AppTab.VAULT -> VaultScreen(model, vault, modifier)
                AppTab.SETTINGS -> SettingsScreen(settings, vault, onPlatformSoundsChange, modifier)
            }
        }
    }
    model.session?.let { WriteSheet(model, it) }
}
