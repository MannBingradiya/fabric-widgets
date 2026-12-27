package com.widgets.widgetsapp.feature.home

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.widgets.widgetsapp.core.data.library.SavedPreset
import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.core.data.settings.AppearanceMode
import com.widgets.widgetsapp.core.data.settings.ThemeMaterial
import com.widgets.widgetsapp.feature.R
import com.widgets.widgetsapp.feature.common.CARD_PREVIEW_DP
import com.widgets.widgetsapp.feature.common.DefinitionCard
import com.widgets.widgetsapp.feature.common.ListHeading
import com.widgets.widgetsapp.feature.common.PresetRow
import com.widgets.widgetsapp.feature.common.previewFrame
import com.widgets.widgetsapp.feature.shell.ShellNav
import com.widgets.widgetsapp.widgets.registry.WidgetDefinition

/** Home tab: connects [HomeScreen] to [HomeViewModel]. */
@Composable
fun HomeRoute(
    nav: ShellNav,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val frame = previewFrame(CARD_PREVIEW_DP)
    LaunchedEffect(frame) { viewModel.setFrame(frame) }
    val settings by viewModel.settings.collectAsState()
    val presets by viewModel.presets.collectAsState()
    val favourites by viewModel.favourites.collectAsState()
    val previews by viewModel.previews.collectAsState()
    HomeScreen(
        content = HomeContent(settings, viewModel.featured, presets, favourites, previews),
        nav = nav,
        onFavourite = viewModel::toggleFavourite,
        modifier = modifier
    )
}

/** What Home shows; [presets] is null while loading. */
data class HomeContent(
    val settings: AppSettings,
    val featured: List<WidgetDefinition>,
    val presets: List<SavedPreset>?,
    val favourites: Set<String>,
    val previews: Map<String, Bitmap>
)

/** Home (04 §2): theme summary, featured widgets, saved presets. Stateless. */
@Composable
fun HomeScreen(
    content: HomeContent,
    nav: ShellNav,
    onFavourite: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(modifier.padding(horizontal = 16.dp)) {
        item {
            Text(
                stringResource(R.string.home_title),
                Modifier.padding(top = 16.dp),
                style = MaterialTheme.typography.headlineSmall
            )
            ThemeCard(content.settings, nav.openSettings)
            ListHeading(stringResource(R.string.home_featured))
        }
        items(content.featured, key = { it.id }) { definition ->
            DefinitionCard(
                definition = definition,
                preview = content.previews[definition.id],
                favourite = definition.id in content.favourites,
                onOpen = { nav.openDetail(definition.id) },
                onFavourite = { onFavourite(definition.id) }
            )
        }
        item { ListHeading(stringResource(R.string.home_presets)) }
        presetItems(content.presets, nav)
    }
}

private fun LazyListScope.presetItems(presets: List<SavedPreset>?, nav: ShellNav) {
    when {
        presets == null -> item {
            val label = stringResource(R.string.loading)
            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.semantics { contentDescription = label })
            }
        }
        presets.isEmpty() -> item {
            Text(
                stringResource(R.string.home_presets_empty),
                Modifier.padding(bottom = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        else -> items(presets, key = { it.id }) { preset ->
            PresetRow(preset, onOpen = { nav.openPreset(preset.id) })
        }
    }
}

@Composable
private fun ThemeCard(settings: AppSettings, openSettings: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.home_theme), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(
                    R.string.home_theme_value,
                    stringResource(materialLabel(settings.material)),
                    stringResource(appearanceLabel(settings.appearance))
                ),
                style = MaterialTheme.typography.bodyLarge
            )
            TextButton(openSettings) { Text(stringResource(R.string.home_theme_change)) }
        }
    }
}

private fun materialLabel(material: ThemeMaterial) = when (material) {
    ThemeMaterial.LINEN -> R.string.settings_material_linen
    ThemeMaterial.DENIM -> R.string.settings_material_denim
}

private fun appearanceLabel(appearance: AppearanceMode) = when (appearance) {
    AppearanceMode.LIGHT -> R.string.settings_appearance_light
    AppearanceMode.DARK -> R.string.settings_appearance_dark
    AppearanceMode.SYSTEM -> R.string.settings_appearance_system
}
