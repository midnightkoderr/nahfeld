package com.nahfeld.vault

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nahfeld.R

/** Asks for the nickname and the folder of a tag. */
@Composable
fun TagNameDialog(
    nickname: String,
    folder: String,
    onSave: (nickname: String, folder: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var newName by rememberSaveable { mutableStateOf(nickname) }
    var newFolder by rememberSaveable { mutableStateOf(folder) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.save_to_vault)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    newName,
                    { newName = it },
                    Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.field_name)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    newFolder,
                    { newFolder = it },
                    Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.folder_optional)) },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton({ onSave(newName.trim(), newFolder.trim()) }, enabled = newName.isNotBlank()) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
