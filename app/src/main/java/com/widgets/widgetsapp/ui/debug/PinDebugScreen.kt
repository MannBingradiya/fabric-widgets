package com.widgets.widgetsapp.ui.debug

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.widgets.widgetsapp.R
import com.widgets.widgetsapp.widgets.fabric.FabricChoice

/** Minimal debug screen (P1, user decision): fixed fabrics to pin. W1 grows it. */
@Composable
fun PinDebugScreen(status: String?, onAdd: (FabricChoice) -> Unit) {
    Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.debug_title), style = MaterialTheme.typography.titleLarge)
            Button(onClick = { onAdd(FabricChoice(preset = "ivory")) }) {
                Text(stringResource(R.string.debug_add_ivory))
            }
            Button(onClick = { onAdd(FabricChoice(preset = "indigo", appearance = "DARK")) }) {
                Text(stringResource(R.string.debug_add_indigo))
            }
            if (status != null) Text(status, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
