package com.widgets.widgetsapp.feature.common

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.widgets.widgetsapp.core.data.library.SavedPreset
import com.widgets.widgetsapp.feature.R
import com.widgets.widgetsapp.widgets.registry.DefinitionTier
import com.widgets.widgetsapp.widgets.registry.WidgetDefinition

// Building blocks shared by Home, Explore and Favourites.

/** A section title inside a list. */
@Composable
internal fun ListHeading(text: String) {
    Text(
        text,
        Modifier.padding(top = 24.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleMedium
    )
}

/** Heart toggle with a 48 dp target; the description says what a tap does. */
@Composable
internal fun FavouriteButton(name: String, favourite: Boolean, onToggle: () -> Unit) {
    IconToggleButton(checked = favourite, onCheckedChange = { onToggle() }) {
        val icon = if (favourite) R.drawable.ic_favourite_on else R.drawable.ic_favourite_off
        Icon(
            painterResource(icon),
            contentDescription = stringResource(
                if (favourite) R.string.favourite_remove else R.string.favourite_add,
                name
            )
        )
    }
}

/** One catalogue entry: preview, name, tier and sizes, heart. A tap opens Detail. */
@Composable
internal fun DefinitionCard(
    definition: WidgetDefinition,
    preview: Bitmap?,
    favourite: Boolean,
    onOpen: () -> Unit,
    onFavourite: () -> Unit
) {
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier.size(CARD_PREVIEW_DP.dp).clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                preview?.let {
                    Image(it.asImageBitmap(), contentDescription = null, Modifier.fillMaxSize())
                }
            }
            Column(Modifier.weight(1f)) {
                Text(definition.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(
                        R.string.card_meta,
                        stringResource(tierLabel(definition.tier)),
                        definition.supportedSizes.joinToString(", ")
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FavouriteButton(definition.name, favourite, onFavourite)
        }
    }
}

/** One saved preset; [onDelete] adds a delete button. */
@Composable
internal fun PresetRow(preset: SavedPreset, onOpen: () -> Unit, onDelete: (() -> Unit)? = null) {
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(
            Modifier.padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
                Text(preset.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(presetMaterialLabel(preset.material)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            onDelete?.let {
                TextButton(it) { Text(stringResource(R.string.preset_delete)) }
            }
        }
    }
}

internal fun tierLabel(tier: DefinitionTier) = when (tier) {
    DefinitionTier.FREE -> R.string.tier_free
    DefinitionTier.PRO -> R.string.tier_pro
}

internal fun presetMaterialLabel(material: String) = when (material) {
    "DENIM" -> R.string.settings_material_denim
    else -> R.string.settings_material_linen
}
