package com.widgets.widgetsapp.feature.explore

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.widgets.widgetsapp.feature.R
import com.widgets.widgetsapp.feature.common.CARD_PREVIEW_DP
import com.widgets.widgetsapp.feature.common.DefinitionCard
import com.widgets.widgetsapp.feature.common.EmptyState
import com.widgets.widgetsapp.feature.common.previewFrame
import com.widgets.widgetsapp.widgets.registry.WidgetDefinition

/** Explore tab: connects [ExploreScreen] to [ExploreViewModel]. */
@Composable
fun ExploreRoute(
    openDetail: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExploreViewModel = hiltViewModel()
) {
    val frame = previewFrame(CARD_PREVIEW_DP)
    LaunchedEffect(frame) { viewModel.setFrame(frame) }
    val query by viewModel.query.collectAsState()
    val results by viewModel.results.collectAsState()
    val favourites by viewModel.favourites.collectAsState()
    val previews by viewModel.previews.collectAsState()
    ExploreScreen(
        content = ExploreContent(query, viewModel.categories, results, favourites, previews),
        actions = ExploreActions(
            text = viewModel::setText,
            category = viewModel::setCategory,
            tier = viewModel::setTier,
            open = openDetail,
            favourite = viewModel::toggleFavourite
        ),
        modifier = modifier
    )
}

/** What Explore shows. */
data class ExploreContent(
    val query: ExploreQuery,
    val categories: List<String>,
    val results: List<WidgetDefinition>,
    val favourites: Set<String>,
    val previews: Map<String, Bitmap>
)

/** User actions on Explore. */
data class ExploreActions(
    val text: (String) -> Unit,
    val category: (String?) -> Unit,
    val tier: (TierFilter) -> Unit,
    val open: (String) -> Unit,
    val favourite: (String) -> Unit
)

/** Explore (04 §2): search, category and tier filters, definition cards. Stateless. */
@Composable
fun ExploreScreen(content: ExploreContent, actions: ExploreActions, modifier: Modifier = Modifier) {
    LazyColumn(modifier.padding(horizontal = 16.dp)) {
        item { Filters(content, actions) }
        if (content.results.isEmpty()) {
            item {
                // A search with no match, or filters that leave nothing (04 §2 "empty search").
                if (content.query.text.isNotBlank()) {
                    EmptyState(
                        stringResource(R.string.explore_no_results),
                        stringResource(R.string.explore_no_results_body)
                    )
                } else {
                    EmptyState(
                        stringResource(R.string.explore_no_filter),
                        stringResource(R.string.explore_no_filter_body)
                    )
                }
            }
        }
        items(content.results, key = { it.id }) { definition ->
            DefinitionCard(
                definition = definition,
                preview = content.previews[definition.id],
                favourite = definition.id in content.favourites,
                onOpen = { actions.open(definition.id) },
                onFavourite = { actions.favourite(definition.id) }
            )
        }
    }
}

@Composable
private fun Filters(content: ExploreContent, actions: ExploreActions) {
    Text(
        stringResource(R.string.explore_title),
        Modifier.padding(top = 16.dp),
        style = MaterialTheme.typography.headlineSmall
    )
    OutlinedTextField(
        value = content.query.text,
        onValueChange = actions.text,
        label = { Text(stringResource(R.string.explore_search)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
    )
    FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = content.query.category == null,
            onClick = { actions.category(null) },
            label = { Text(stringResource(R.string.explore_all_categories)) }
        )
        content.categories.forEach { category ->
            FilterChip(
                selected = content.query.category == category,
                onClick = { actions.category(category) },
                label = { Text(categoryLabel(category)) }
            )
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TierFilter.entries.forEach { tier ->
            FilterChip(
                selected = content.query.tier == tier,
                onClick = { actions.tier(tier) },
                label = { Text(stringResource(tierFilterLabel(tier))) }
            )
        }
    }
}

/** Known categories get a name; a new one shows its id until it has a string. */
@Composable
private fun categoryLabel(category: String): String = when (category) {
    "clock" -> stringResource(R.string.category_clock)
    "calendar" -> stringResource(R.string.category_calendar)
    "battery" -> stringResource(R.string.category_battery)
    "app" -> stringResource(R.string.category_app)
    else -> category.replaceFirstChar { it.uppercase() }
}

private fun tierFilterLabel(tier: TierFilter) = when (tier) {
    TierFilter.ALL -> R.string.explore_tier_all
    TierFilter.FREE -> R.string.tier_free
    TierFilter.PRO -> R.string.tier_pro
}
