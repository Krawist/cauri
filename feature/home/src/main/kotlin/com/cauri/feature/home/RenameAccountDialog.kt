package com.cauri.feature.home

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.cauri.core.design.component.CauriTextField
import com.cauri.core.design.component.rememberCauriHaptics
import com.cauri.core.design.theme.CauriTheme

/**
 * « Renommer le compte »: an empty field over its [name] as hint, so that what is typed replaces it; a blank name is
 * refused. [onRename] with the new one.
 */
@Composable
internal fun RenameAccountDialog(name: String, onRename: (String) -> Unit, onDismiss: () -> Unit) {
    val palette = CauriTheme.palette
    val haptics = rememberCauriHaptics()
    var typed by rememberSaveable { mutableStateOf("") }
    var refused by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.background,
        title = { Text(text = stringResource(R.string.home_account_rename_title)) },
        text = {
            CauriTextField(
                value = typed,
                onValueChange = {
                    typed = it.take(MAX_LENGTH)
                    refused = false
                },
                missing = refused,
                textStyle = MaterialTheme.typography.titleMedium,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                placeholder = name,
                autoFocus = true,
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (typed.isNotBlank()) {
                        haptics.confirm()
                        onRename(typed)
                    } else {
                        haptics.reject()
                        refused = true
                    }
                },
            ) { Text(text = stringResource(R.string.home_account_rename_save), color = palette.accentText) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.home_account_rename_cancel), color = palette.muted)
            }
        },
    )
}

// A name fits on an account's card.
private const val MAX_LENGTH = 30
