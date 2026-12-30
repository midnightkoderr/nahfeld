package com.nahfeld.write

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.nahfeld.R
import com.nahfeld.nfc.PasswordProtection
import com.nahfeld.ui.AppDialog

/** Asks for the password of a tag. A new one has to be typed twice. */
@Composable
fun PasswordDialog(isNew: Boolean, onConfirm: (PasswordProtection.Secret) -> Unit, onDismiss: () -> Unit) {
    // Not saved across rotation, so that the password is never written to disk.
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    val valid = if (isNew) {
        password.length >= PasswordProtection.MIN_LENGTH && password == repeat
    } else {
        password.isNotEmpty()
    }
    AppDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (isNew) R.string.protect else R.string.unprotect)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isNew) Text(stringResource(R.string.protect_warning))
                PasswordField(R.string.field_password, password) { password = it }
                if (isNew) PasswordField(R.string.password_repeat, repeat) { repeat = it }
            }
        },
        confirmButton = {
            TextButton({ onConfirm(PasswordProtection.secretOf(password)) }, enabled = valid) {
                Text(stringResource(R.string.next))
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun PasswordField(label: Int, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value,
        onChange,
        Modifier.fillMaxWidth(),
        label = { Text(stringResource(label)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        visualTransformation = PasswordVisualTransformation(),
    )
}
