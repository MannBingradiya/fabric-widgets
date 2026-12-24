package com.widgets.widgetsapp.feature.explore

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.widgets.widgetsapp.feature.R
import com.widgets.widgetsapp.feature.common.EmptyState

/** Explore (04 §2). Until the registry screens (U1c) it shows its empty state. */
@Composable
fun ExploreScreen(modifier: Modifier = Modifier) {
    EmptyState(
        stringResource(R.string.explore_empty_title),
        stringResource(R.string.explore_empty_body),
        modifier
    )
}
