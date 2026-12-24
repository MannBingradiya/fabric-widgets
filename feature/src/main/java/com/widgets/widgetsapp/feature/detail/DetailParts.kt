package com.widgets.widgetsapp.feature.detail

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.widgets.widgetsapp.feature.R
import java.util.Locale
import kotlin.math.roundToInt

// Building blocks of the Detail/Customise screen.

/** The live preview with a spinner while a bake runs (04 §2 state "bake in progress"). */
@Composable
internal fun PreviewCard(preview: Bitmap?, baking: Boolean, sizeDp: Float) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(sizeDp.dp), contentAlignment = Alignment.Center) {
            preview?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = stringResource(R.string.detail_preview),
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (baking) {
                val label = stringResource(R.string.detail_baking)
                CircularProgressIndicator(Modifier.semantics { contentDescription = label })
            }
        }
    }
}

/** A labelled value with − and + buttons (STYLE_GUIDE: no sliders, 48 dp targets). */
@Composable
internal fun Stepper(
    label: String,
    value: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onStep: (up: Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        val less = stringResource(R.string.detail_decrease, label)
        val more = stringResource(R.string.detail_increase, label)
        OutlinedIconButton(onClick = {
            onStep(false)
        }, enabled = canDecrease, modifier = Modifier.size(48.dp)) {
            Text("−", Modifier.semantics { contentDescription = less })
        }
        Text(
            value,
            Modifier.widthIn(min = 56.dp),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        OutlinedIconButton(onClick = {
            onStep(true)
        }, enabled = canIncrease, modifier = Modifier.size(48.dp)) {
            Text("+", Modifier.semantics { contentDescription = more })
        }
    }
}

@Composable
internal fun <T> Segmented(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onPick: (T) -> Unit
) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onPick(option) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size)
            ) { Text(label(option)) }
        }
    }
}

@Composable
internal fun <T> Chips(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onPick: (T) -> Unit
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            FilterChip(selected = option == selected, onClick = {
                onPick(option)
            }, label = { Text(label(option)) })
        }
    }
}

@Composable
internal fun Heading(text: String) {
    Text(
        text,
        Modifier.padding(top = 16.dp, bottom = 4.dp),
        style = MaterialTheme.typography.labelLarge
    )
}

/** Value shown between − and +: shade as a signed number, the rest as percent or a zoom factor. */
internal fun knobText(knob: FabricKnob, value: Float): String = when (knob) {
    FabricKnob.SHADE -> value.roundToInt().let { if (it > 0) "+$it" else "$it" }
    FabricKnob.TEXTURE, FabricKnob.WEAVE -> "${(value * PERCENT).roundToInt()}%"
    FabricKnob.ZOOM -> String.format(Locale.ROOT, "%.2f×", value)
}

private const val PERCENT = 100
