package com.nahfeld.scan

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nahfeld.R
import com.nahfeld.ndef.NdefContent
import com.nahfeld.ndef.WifiSecurity
import com.nahfeld.nfc.toHex
import com.nahfeld.ui.CopyableField

@Composable
fun RecordCard(content: NdefContent, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge) {
        Text(
            stringResource(content.title),
            Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 4.dp),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        RecordFields(content)
        Spacer(Modifier.height(8.dp))
    }
}

private val NdefContent.title: Int
    get() = when (this) {
        NdefContent.Empty -> R.string.record_empty
        is NdefContent.Uri -> R.string.record_uri
        is NdefContent.Text -> R.string.record_text
        is NdefContent.Wifi -> R.string.record_wifi
        is NdefContent.Contact -> R.string.record_contact
        is NdefContent.App -> R.string.record_app
        is NdefContent.SmartPoster -> R.string.record_smart_poster
        is NdefContent.Mime -> R.string.record_mime
        is NdefContent.External -> R.string.record_external
        is NdefContent.Other -> R.string.record_other
    }

@Composable
private fun RecordFields(content: NdefContent) {
    when (content) {
        NdefContent.Empty -> Text(
            stringResource(R.string.record_empty_hint),
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        is NdefContent.Uri -> CopyableField(stringResource(R.string.field_address), content.uri)
        is NdefContent.Text -> TextRecordField(content)
        is NdefContent.Wifi -> {
            CopyableField(stringResource(R.string.field_ssid), content.ssid)
            CopyableField(stringResource(R.string.field_security), content.security.label())
            if (content.password.isNotEmpty()) {
                CopyableField(stringResource(R.string.field_password), content.password, sensitive = true)
            }
        }
        is NdefContent.Contact -> {
            if (content.name.isNotEmpty()) CopyableField(stringResource(R.string.field_name), content.name)
            content.phones.forEach { CopyableField(stringResource(R.string.field_phone), it) }
            content.emails.forEach { CopyableField(stringResource(R.string.field_email), it) }
            if (content.organization.isNotEmpty()) {
                CopyableField(stringResource(R.string.field_organization), content.organization)
            }
        }
        is NdefContent.App -> CopyableField(stringResource(R.string.field_package), content.packageName)
        is NdefContent.SmartPoster -> {
            content.titles.forEach { TextRecordField(it) }
            CopyableField(stringResource(R.string.field_address), content.uri)
            val action = when (content.action) {
                0 -> R.string.poster_do
                1 -> R.string.poster_save
                2 -> R.string.poster_edit
                else -> null
            }
            if (action != null) CopyableField(stringResource(R.string.field_action), stringResource(action))
        }
        is NdefContent.Mime -> DataFields(content.mimeType, content.data)
        is NdefContent.External -> DataFields(content.type, content.data)
        is NdefContent.Other -> DataFields(content.record.typeName, content.record.payload)
    }
}

@Composable
private fun TextRecordField(text: NdefContent.Text) {
    val encoding = if (text.utf16) "UTF-16" else "UTF-8"
    CopyableField(stringResource(R.string.field_text, text.language, encoding), text.text)
}

/** Data as text if all of it is printable, otherwise as hex. */
@Composable
private fun DataFields(type: String, data: ByteArray) {
    if (type.isNotEmpty()) CopyableField(stringResource(R.string.field_type), type)
    if (data.isEmpty()) return
    val text = data.toString(Charsets.UTF_8)
    val printable = text.none { it == '\uFFFD' || (it.isISOControl() && it !in "\r\n\t") }
    CopyableField(
        stringResource(R.string.field_data, data.size),
        if (printable) text else data.toHex(" "),
        monospace = !printable,
    )
}

@Composable
private fun WifiSecurity.label(): String = when (this) {
    WifiSecurity.OPEN -> stringResource(R.string.wifi_open)
    WifiSecurity.WPA -> "WPA"
    WifiSecurity.WPA2 -> "WPA2/WPA3"
    WifiSecurity.WPA_WPA2 -> "WPA/WPA2"
    WifiSecurity.OTHER -> stringResource(R.string.wifi_other)
}
