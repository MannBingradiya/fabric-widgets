package com.widgets.widgetsapp.feature.favourites

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.widgets.widgetsapp.feature.R
import com.widgets.widgetsapp.feature.common.CARD_PREVIEW_DP
import com.widgets.widgetsapp.feature.common.DefinitionCard
import com.widgets.widgetsapp.feature.common.EmptyState
import com.widgets.widgetsapp.feature.common.ListHeading
import com.widgets.widgetsapp.feature.common.PresetRow
import com.widgets.widgetsapp.feature.common.previewFrame
import com.widgets.widgetsapp.feature.shell.ShellNav

/** Favourites tab: connects [FavouritesScreen] to [FavouritesViewModel]. */
@Composable
fun FavouritesRoute(
    nav: ShellNav,
    modifier: Modifier = Modifier,
    viewModel: FavouritesViewModel = hiltViewModel()
) {
    val frame = previewFrame(CARD_PREVIEW_DP)
    LaunchedEffect(frame) { viewModel.setFrame(frame) }
    val saved by viewModel.saved.collectAsState()
    val previews by viewModel.previews.collectAsState()
    FavouritesScreen(
        saved = saved,
        previews = previews,
        actions = FavouritesActions(
            nav = nav,
            removeFavourite = viewModel::removeFavourite,
            deletePreset = viewModel::deletePreset
        ),
        modifier = modifier
    )
}

/** User actions on Favourites. */
data class FavouritesActions(
    val nav: ShellNav,
    val removeFavourite: (String) -> Unit,
    val deletePreset: (Long) -> Unit
)

/** Favourites (04 §2): saved widgets and presets; loading and empty states. Stateless. */
@Composable
fun FavouritesScreen(
    saved: Saved?,
    previews: Map<String, Bitmap>,
    actions: FavouritesActions,
    modifier: Modifier = Modifier
) {
    when {
        saved == null -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val label = stringResource(R.string.loading)
            CircularProgressIndicator(Modifier.semantics { contentDescription = label })
        }
        saved.isEmpty -> EmptyState(
            stringResource(R.string.favourites_empty_title),
            stringResource(R.string.favourites_empty_body),
            modifier
        )
        else -> SavedList(saved, previews, actions, modifier)
    }
}

@Composable
private fun SavedList(
    saved: Saved,
    previews: Map<String, Bitmap>,
    actions: FavouritesActions,
    modifier: Modifier
) {
    LazyColumn(modifier.padding(horizontal = 16.dp)) {
        item {
            Text(
                stringResource(R.string.favourites_title),
                Modifier.padding(top = 16.dp),
                style = MaterialTheme.typography.headlineSmall
            )
        }
        if (saved.widgets.isNotEmpty()) {
            item { ListHeading(stringResource(R.string.favourites_widgets)) }
            items(saved.widgets, key = { it.id }) { definition ->
                DefinitionCard(
                    definition = definition,
                    preview = previews[definition.id],
                    favourite = true,
                    onOpen = { actions.nav.openDetail(definition.id) },
                    onFavourite = { actions.removeFavourite(definition.id) }
                )
            }
        }
        if (saved.presets.isNotEmpty()) {
            item { ListHeading(stringResource(R.string.favourites_presets)) }
            items(saved.presets, key = { it.id }) { preset ->
                PresetRow(
                    preset,
                    onOpen = { actions.nav.openPreset(preset.id) },
                    onDelete = { actions.deletePreset(preset.id) }
                )
            }
        }
    }
}
