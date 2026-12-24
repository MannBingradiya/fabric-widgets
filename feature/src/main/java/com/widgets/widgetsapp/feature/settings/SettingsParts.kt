package com.widgets.widgetsapp.feature.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

// Building blocks of the Settings screen.

@Composable
internal fun <T> Choices(options: List<T>, selected: T, label: (T) -> Int, onPick: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onPick(option) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size)
            ) { Text(stringResource(label(option))) }
        }
    }
}

@Composable
internal fun Section(text: String) {
    Text(
        text,
        Modifier.padding(top = 24.dp, bottom = 4.dp),
        style = MaterialTheme.typography.titleMedium
    )
}

@Composable
internal fun Label(text: String) {
    Text(
        text,
        Modifier.padding(top = 8.dp, bottom = 4.dp),
        style = MaterialTheme.typography.labelLarge
    )
}

@Composable
internal fun Muted(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
