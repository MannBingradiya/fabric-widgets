package com.widgets.widgetsapp.feature.favourites

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.widgets.widgetsapp.feature.R
import com.widgets.widgetsapp.feature.common.EmptyState

/** Favourites (04 §2). Until U1c reads `favorite` and `user_preset` it shows its empty state. */
@Composable
fun FavouritesScreen(modifier: Modifier = Modifier) {
    EmptyState(
        stringResource(R.string.favourites_empty_title),
        stringResource(R.string.favourites_empty_body),
        modifier
    )
}
