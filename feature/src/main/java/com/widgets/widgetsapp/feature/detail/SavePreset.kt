package com.widgets.widgetsapp.feature.detail

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.widgets.widgetsapp.core.fabric.color.FabricPresets
import com.widgets.widgetsapp.feature.R

/** Longest preset name kept; a name is a label on a card, not a note. */
const val PRESET_NAME_MAX = 40

/** The current preset's display name, for the default "My <preset>" label. */
fun presetName(state: CustomiseState): String =
    FabricPresets.byKey(state.presetKey)?.name ?: state.material.name.lowercase()

/**
 * "Name this preset" (Pro, #160). Empty keeps [fallback]; the name is user text and is never
 * logged.
 */
@Composable
fun SavePresetDialog(fallback: String, onSave: (String) -> Unit, onCancel: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.detail_preset_name_title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(PRESET_NAME_MAX) },
                label = { Text(stringResource(R.string.detail_preset_name_label)) },
                placeholder = { Text(fallback) },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton({ onSave(name) }) { Text(stringResource(R.string.detail_preset_name_save)) }
        },
        dismissButton = {
            TextButton(onCancel) { Text(stringResource(R.string.app_picker_cancel)) }
        }
    )
}
