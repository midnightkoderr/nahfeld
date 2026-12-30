package com.nahfeld.automation

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nahfeld.MainViewModel
import com.nahfeld.R
import com.nahfeld.ui.ChoiceChip
import com.nahfeld.ui.ConfirmDialog
import com.nahfeld.ui.SectionCard
import com.nahfeld.vault.Vault
import com.nahfeld.write.AppPickerDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ActionKind(@StringRes val label: Int, val create: () -> Action) {
    APP(R.string.action_app, { Action.OpenApp() }),
    PAIR(R.string.action_pair, { Action.OpenPair() }),
    IMAGE(R.string.action_image, { Action.ShowImage() }),
    TIMER(R.string.action_timer, { Action.StartTimer() }),
    ALARM(R.string.action_alarm, { Action.SetAlarm() }),
    SETTINGS(R.string.action_settings, { Action.OpenSettings() }),
    LINK(R.string.action_link, { Action.OpenLink() }),
    TORCH(R.string.action_torch, { Action.ToggleTorch }),
    VOLUME(R.string.action_volume, { Action.SetVolume() }),
}

private val Action.title: Int
    get() = when (this) {
        is Action.OpenApp -> R.string.action_app
        is Action.OpenPair -> R.string.action_pair
        is Action.ShowImage -> R.string.action_image
        is Action.StartTimer -> R.string.action_timer
        is Action.SetAlarm -> R.string.action_alarm
        is Action.OpenSettings -> R.string.action_settings
        is Action.OpenLink -> R.string.action_link
        Action.ToggleTorch -> R.string.action_torch
        is Action.SetVolume -> R.string.action_volume
    }

private val SettingsPage.title: Int
    get() = when (this) {
        SettingsPage.BLUETOOTH -> R.string.settings_bluetooth
        SettingsPage.WIFI -> R.string.settings_wifi
        SettingsPage.SOUND -> R.string.settings_sound
        SettingsPage.DO_NOT_DISTURB -> R.string.settings_dnd
        SettingsPage.HOTSPOT -> R.string.settings_hotspot
    }

/** Edits `model.automation`, which stays open when the user switches to another tab. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutomationEditor(model: MainViewModel, vault: Vault, draft: AutomationDraft, modifier: Modifier = Modifier) {
    var discarding by rememberSaveable { mutableStateOf(false) }
    BackHandler { discarding = true }
    Column(
        modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(if (draft.id == 0L) R.string.automation_new else R.string.automation_edit),
            style = MaterialTheme.typography.headlineMedium,
        )
        OutlinedTextField(
            draft.name,
            { model.automation = draft.copy(name = it) },
            Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.field_name)) },
            singleLine = true,
        )
        draft.entries.forEachIndexed { index, entry ->
            key(entry.id) {
                ActionCard(
                    entry.action,
                    vault.images,
                    // An image arrives later, so this must not use the draft of this composition.
                    onChange = { action -> model.automation = model.automation?.replace(entry.id, action) },
                    onMoveUp = if (index == 0) null else {
                        { model.automation = draft.moveUp(entry.id) }
                    },
                    onRemove = { model.automation = draft.remove(entry.id) },
                )
            }
        }
        if (draft.full) {
            Text(stringResource(R.string.actions_full, AutomationDraft.MAX_ACTIONS))
        } else {
            Text(stringResource(R.string.action_add), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionKind.entries.forEach { kind ->
                    AssistChip(
                        onClick = { model.automation = draft.add(kind.create()) },
                        label = { Text(stringResource(kind.label)) },
                    )
                }
            }
        }
        Text(stringResource(R.string.actions_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!draft.complete) {
            Text(stringResource(R.string.automation_not_ready), color = MaterialTheme.colorScheme.error)
        }
        Button(
            {
                vault.save(draft.toEntity())
                model.automation = null
            },
            Modifier.fillMaxWidth(),
            enabled = draft.complete,
        ) {
            Text(stringResource(R.string.save))
        }
        TextButton({ discarding = true }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.cancel)) }
    }
    if (discarding) {
        ConfirmDialog(
            stringResource(R.string.discard_title),
            stringResource(R.string.discard_text),
            stringResource(R.string.discard),
            onConfirm = { model.automation = null },
            onDismiss = { discarding = false },
        )
    }
}

/** [onMoveUp] is null for the first action. */
@Composable
private fun ActionCard(
    action: Action,
    images: ImageStore,
    onChange: (Action) -> Unit,
    onMoveUp: (() -> Unit)?,
    onRemove: () -> Unit,
) {
    SectionCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(action.title),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (onMoveUp != null) {
                    IconButton(onMoveUp) {
                        Icon(painterResource(R.drawable.ic_up), stringResource(R.string.move_up))
                    }
                }
                IconButton(onRemove) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.remove)) }
            }
            when (action) {
                is Action.OpenApp -> AppButton(action.packageName) { onChange(Action.OpenApp(it)) }
                is Action.OpenPair -> {
                    AppButton(action.first) { onChange(action.copy(first = it)) }
                    AppButton(action.second) { onChange(action.copy(second = it)) }
                    Text(stringResource(R.string.pair_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                is Action.ShowImage -> ImageFields(action, images, onChange)
                is Action.StartTimer -> TimerFields(action, onChange)
                is Action.SetAlarm -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(R.string.hour, action.hour, 23, Modifier.weight(1f)) {
                        onChange(action.copy(hour = it))
                    }
                    NumberField(R.string.minute, action.minute, 59, Modifier.weight(1f)) {
                        onChange(action.copy(minute = it))
                    }
                }
                is Action.OpenSettings -> PageChips(action.page) { onChange(Action.OpenSettings(it)) }
                is Action.OpenLink -> OutlinedTextField(
                    action.url,
                    { onChange(Action.OpenLink(it.trim())) },
                    Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.field_address)) },
                    supportingText = { Text(stringResource(R.string.link_hint)) },
                    isError = action.url.isNotEmpty() && !action.valid,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                Action.ToggleTorch -> Text(
                    stringResource(R.string.torch_hint),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                is Action.SetVolume -> NumberField(R.string.volume_percent, action.percent, 100, Modifier.fillMaxWidth()) {
                    onChange(Action.SetVolume(it))
                }
            }
        }
    }
}

@Composable
private fun AppButton(packageName: String, onPick: (String) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val packageManager = LocalContext.current.packageManager
    val label = remember(packageName) {
        // The app may have been removed since.
        runCatching { packageManager.getApplicationInfo(packageName, 0).loadLabel(packageManager).toString() }
            .getOrDefault(packageName)
    }
    FilledTonalButton({ picking = true }, Modifier.fillMaxWidth()) {
        Text(label.ifEmpty { stringResource(R.string.choose_app) })
    }
    if (picking) {
        AppPickerDialog(
            onPick = {
                picking = false
                onPick(it)
            },
            onDismiss = { picking = false },
        )
    }
}

@Composable
private fun ImageFields(action: Action.ShowImage, images: ImageStore, onChange: (Action) -> Unit) {
    val scope = rememberCoroutineScope()
    var failed by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { source ->
        if (source != null) {
            scope.launch {
                val name = withContext(Dispatchers.IO) { images.import(source) }
                failed = name == null
                if (name != null) onChange(Action.ShowImage(name))
            }
        }
    }
    val preview by produceState<Bitmap?>(null, action.image) {
        value = withContext(Dispatchers.IO) { images.load(action.image) }
    }
    preview?.let {
        Image(
            it.asImageBitmap(),
            contentDescription = null,
            Modifier.fillMaxWidth().height(200.dp).background(Color.White),
        )
    }
    FilledTonalButton(
        { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
        Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.choose_image))
    }
    if (failed) Text(stringResource(R.string.image_failed), color = MaterialTheme.colorScheme.error)
    Text(stringResource(R.string.image_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun TimerFields(action: Action.StartTimer, onChange: (Action) -> Unit) {
    val minutes = action.seconds / 60
    val seconds = action.seconds % 60
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberField(R.string.minutes, minutes, Action.MAX_TIMER_SECONDS / 60 - 1, Modifier.weight(1f)) {
            onChange(Action.StartTimer(it * 60 + seconds))
        }
        NumberField(R.string.seconds, seconds, 59, Modifier.weight(1f)) {
            onChange(Action.StartTimer(minutes * 60 + it))
        }
    }
}

/** An empty field counts as 0. Input above [max] is ignored. */
@Composable
private fun NumberField(label: Int, value: Int, max: Int, modifier: Modifier, onChange: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf(value.toString()) }
    OutlinedTextField(
        text,
        { input ->
            val number = if (input.isEmpty()) 0 else input.toIntOrNull()
            if (number != null && number in 0..max && input.all(Char::isDigit)) {
                text = input
                onChange(number)
            }
        },
        modifier,
        label = { Text(stringResource(label)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PageChips(selected: SettingsPage, onSelect: (SettingsPage) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsPage.entries.forEach { page ->
            ChoiceChip(stringResource(page.title), page == selected) { onSelect(page) }
        }
    }
}
