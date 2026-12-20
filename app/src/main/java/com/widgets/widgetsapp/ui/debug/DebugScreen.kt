package com.widgets.widgetsapp.ui.debug

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.widgets.widgetsapp.R
import com.widgets.widgetsapp.core.fabric.color.Material
import com.widgets.widgetsapp.core.fabric.engine.StitchStyle
import com.widgets.widgetsapp.widgets.preview.SliceSelection

/** Side of the preview square in dp (a 2x2 widget is about 146 dp). */
const val PREVIEW_DP = 180f

/**
 * v0.5 debug screen (PLAN_02 "Minimal UI for the slice"): material, appearance, preset and
 * stitch, a live preview of `clock-an0`, and "Add to home screen". Real screens come in v0.9.
 */
@Composable
fun DebugScreen(
    selection: SliceSelection,
    preview: Bitmap?,
    status: String?,
    onChange: (SliceSelection) -> Unit,
    onAdd: () -> Unit
) {
    Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.debug_title), style = MaterialTheme.typography.titleLarge)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(Modifier.size(PREVIEW_DP.dp), contentAlignment = Alignment.Center) {
                    preview?.let {
                        Image(
                            bitmap = it.asImageBitmap(),
                            contentDescription = stringResource(R.string.debug_preview),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
            Chips(R.string.debug_material, Material.entries, selection.material, { it.label() }) {
                onChange(selection.withMaterial(it))
            }
            Chips(
                R.string.debug_appearance,
                SliceSelection.APPEARANCES,
                selection.appearance,
                { it.lowercase().replaceFirstChar(Char::uppercase) }
            ) { onChange(selection.withAppearance(it)) }
            val pro = stringResource(R.string.debug_pro)
            Chips(
                R.string.debug_preset,
                selection.presets.map { it.key },
                selection.presetKey,
                { key ->
                    val p = selection.presets.first { it.key == key }
                    if (p.free) p.name else "${p.name} · $pro"
                }
            ) { onChange(selection.withPreset(it)) }
            Chips(R.string.debug_stitch, StitchStyle.entries, selection.stitch, { it.label() }) {
                onChange(selection.withStitch(it))
            }
            Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.debug_add))
            }
            if (status != null) Text(status, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun <T> Chips(
    title: Int,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onPick: (T) -> Unit
) {
    Text(stringResource(title), style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onPick(option) },
                label = { Text(label(option)) }
            )
        }
    }
}

private fun Enum<*>.label(): String = name.lowercase().replaceFirstChar(Char::uppercase)
