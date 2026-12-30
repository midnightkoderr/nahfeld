package com.nahfeld.write

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nahfeld.R
import com.nahfeld.ndef.WifiSecurity
import com.nahfeld.ui.ChoiceChip
import com.nahfeld.ui.SectionCard
import com.nahfeld.vault.Vault

/** The fields of one record. [onMoveUp] is null for the first one. */
@Composable
fun DraftCard(draft: RecordDraft, onChange: (RecordDraft) -> Unit, onMoveUp: (() -> Unit)?, onRemove: () -> Unit) {
    SectionCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(draft.title),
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
            when (draft) {
                is RecordDraft.Link -> LinkFields(draft, onChange)
                is RecordDraft.PlainText -> TextFields(draft, onChange)
                is RecordDraft.Wifi -> WifiFields(draft, onChange)
                is RecordDraft.Contact -> ContactFields(draft, onChange)
                is RecordDraft.App -> AppFields(draft, onChange)
                is RecordDraft.Kept -> KeptFields(draft)
                is RecordDraft.Phone -> PhoneFields(draft, onChange)
                is RecordDraft.Sms -> SmsFields(draft, onChange)
                is RecordDraft.Email -> EmailFields(draft, onChange)
                is RecordDraft.Location -> LocationFields(draft, onChange)
                is RecordDraft.Automation -> AutomationFields(draft, onChange)
            }
        }
    }
}

private val RecordDraft.title: Int
    get() = when (this) {
        is RecordDraft.Link -> R.string.record_uri
        is RecordDraft.PlainText -> R.string.record_text
        is RecordDraft.Wifi -> R.string.record_wifi
        is RecordDraft.Contact -> R.string.record_contact
        is RecordDraft.App -> R.string.record_app
        is RecordDraft.Kept -> R.string.record_kept
        is RecordDraft.Phone -> R.string.record_phone
        is RecordDraft.Sms -> R.string.record_sms
        is RecordDraft.Email -> R.string.record_email
        is RecordDraft.Location -> R.string.record_location
        is RecordDraft.Automation -> R.string.record_automation
    }

/** [hint] is shown below the field, as an error if [isError]. */
@Composable
private fun Field(
    label: Int,
    value: String,
    onChange: (String) -> Unit,
    keyboard: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    hint: Int? = null,
    isError: Boolean = false,
    transformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
) {
    OutlinedTextField(
        value,
        onChange,
        Modifier.fillMaxWidth(),
        label = { Text(stringResource(label)) },
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        supportingText = hint?.let { { Text(stringResource(it)) } },
        isError = isError,
        visualTransformation = transformation,
        trailingIcon = trailing,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LinkFields(draft: RecordDraft.Link, onChange: (RecordDraft) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        URI_PREFIXES.forEach { prefix ->
            AssistChip(
                onClick = { onChange(RecordDraft.Link(applyUriPrefix(draft.uri, prefix))) },
                label = { Text(prefix) },
            )
        }
    }
    Field(
        R.string.field_address,
        draft.uri,
        { onChange(RecordDraft.Link(it)) },
        keyboard = KeyboardType.Uri,
        hint = R.string.link_hint,
        isError = draft.uri.isNotEmpty() && draft.content == null,
    )
}

@Composable
private fun TextFields(draft: RecordDraft.PlainText, onChange: (RecordDraft) -> Unit) {
    Field(R.string.text_input, draft.text, { onChange(draft.copy(text = it)) }, singleLine = false)
    Field(
        R.string.language,
        draft.language,
        { onChange(draft.copy(language = it)) },
        keyboard = KeyboardType.Ascii,
        isError = !draft.validLanguage,
    )
    Row(
        Modifier.fillMaxWidth().toggleable(draft.utf16, role = Role.Switch) { onChange(draft.copy(utf16 = it)) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.utf16), Modifier.weight(1f))
        Switch(draft.utf16, onCheckedChange = null)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WifiFields(draft: RecordDraft.Wifi, onChange: (RecordDraft) -> Unit) {
    Field(
        R.string.field_ssid,
        draft.ssid,
        { onChange(draft.copy(ssid = it)) },
        hint = R.string.ssid_hint,
        isError = draft.ssid.isNotEmpty() && !draft.validSsid,
    )
    val choices = listOf(WifiSecurity.OPEN, WifiSecurity.WPA2)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        choices.forEachIndexed { index, security ->
            SegmentedButton(
                selected = draft.security == security,
                onClick = { onChange(draft.copy(security = security)) },
                shape = SegmentedButtonDefaults.itemShape(index, choices.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = Color.Black,
                    activeContentColor = MaterialTheme.colorScheme.primary,
                    activeBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    inactiveBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
            ) {
                Text(if (security == WifiSecurity.OPEN) stringResource(R.string.wifi_open) else "WPA2/WPA3")
            }
        }
    }
    if (draft.security != WifiSecurity.OPEN) {
        var visible by remember { mutableStateOf(false) }
        Field(
            R.string.field_password,
            draft.password,
            { onChange(draft.copy(password = it)) },
            keyboard = KeyboardType.Password,
            hint = R.string.password_hint,
            isError = draft.password.isNotEmpty() && !draft.validPassword,
            transformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            trailing = {
                TextButton({ visible = !visible }) {
                    Text(stringResource(if (visible) R.string.hide else R.string.show))
                }
            },
        )
    }
}

@Composable
private fun ContactFields(draft: RecordDraft.Contact, onChange: (RecordDraft) -> Unit) {
    Field(R.string.field_name, draft.name, { onChange(draft.copy(name = it)) })
    Field(R.string.field_phone, draft.phone, { onChange(draft.copy(phone = it)) }, KeyboardType.Phone)
    Field(R.string.field_email, draft.email, { onChange(draft.copy(email = it)) }, KeyboardType.Email)
    Field(R.string.field_organization, draft.organization, { onChange(draft.copy(organization = it)) })
}

@Composable
private fun KeptFields(draft: RecordDraft.Kept) {
    Text(draft.record.typeName)
    Text(stringResource(R.string.record_kept_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun PhoneFields(draft: RecordDraft.Phone, onChange: (RecordDraft) -> Unit) {
    Field(
        R.string.field_phone,
        draft.number,
        { onChange(RecordDraft.Phone(it)) },
        keyboard = KeyboardType.Phone,
        isError = draft.number.isNotEmpty() && draft.content == null,
    )
}

@Composable
private fun SmsFields(draft: RecordDraft.Sms, onChange: (RecordDraft) -> Unit) {
    Field(
        R.string.field_phone,
        draft.number,
        { onChange(draft.copy(number = it)) },
        keyboard = KeyboardType.Phone,
        isError = draft.number.isNotEmpty() && draft.content == null,
    )
    Field(R.string.field_message, draft.message, { onChange(draft.copy(message = it)) }, singleLine = false)
}

@Composable
private fun EmailFields(draft: RecordDraft.Email, onChange: (RecordDraft) -> Unit) {
    Field(
        R.string.field_email,
        draft.address,
        { onChange(draft.copy(address = it)) },
        keyboard = KeyboardType.Email,
        isError = draft.address.isNotEmpty() && draft.content == null,
    )
    Field(R.string.field_subject, draft.subject, { onChange(draft.copy(subject = it)) })
    Field(R.string.field_message, draft.message, { onChange(draft.copy(message = it)) }, singleLine = false)
}

@Composable
private fun LocationFields(draft: RecordDraft.Location, onChange: (RecordDraft) -> Unit) {
    // Plain text keyboard: number keyboards often have no minus sign.
    Field(R.string.field_latitude, draft.latitude, { onChange(draft.copy(latitude = it)) })
    Field(
        R.string.field_longitude,
        draft.longitude,
        { onChange(draft.copy(longitude = it)) },
        hint = R.string.location_hint,
        isError = draft.latitude.isNotEmpty() && draft.longitude.isNotEmpty() && draft.content == null,
    )
}

@Composable
private fun AppFields(draft: RecordDraft.App, onChange: (RecordDraft) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    FilledTonalButton({ picking = true }) { Text(stringResource(R.string.choose_app)) }
    Field(
        R.string.field_package,
        draft.packageName,
        { onChange(RecordDraft.App(it)) },
        keyboard = KeyboardType.Uri,
        hint = R.string.app_record_hint,
        isError = draft.packageName.isNotEmpty() && draft.content == null,
    )
    if (picking) {
        AppPickerDialog(
            onPick = {
                picking = false
                onChange(RecordDraft.App(it))
            },
            onDismiss = { picking = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AutomationFields(draft: RecordDraft.Automation, onChange: (RecordDraft) -> Unit) {
    val context = LocalContext.current
    val automations by remember { Vault.get(context).automations }.collectAsStateWithLifecycle(emptyList())
    if (automations.isEmpty()) Text(stringResource(R.string.automation_none))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        automations.forEach { automation ->
            ChoiceChip(automation.name, draft.key == automation.key) {
                onChange(RecordDraft.Automation(automation.key))
            }
        }
    }
    Text(stringResource(R.string.automation_first), color = MaterialTheme.colorScheme.onSurfaceVariant)
}
