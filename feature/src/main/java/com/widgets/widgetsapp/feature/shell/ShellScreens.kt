package com.widgets.widgetsapp.feature.shell

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.widgets.widgetsapp.feature.detail.DetailRoute
import com.widgets.widgetsapp.feature.explore.ExploreRoute
import com.widgets.widgetsapp.feature.favourites.FavouritesRoute
import com.widgets.widgetsapp.feature.home.HomeRoute
import com.widgets.widgetsapp.feature.paywall.PaywallRoute
import com.widgets.widgetsapp.feature.settings.SettingsRoute

/** The shell's screens; tests replace them, the app uses the defaults. */
class ShellScreens(
    val home: @Composable (PaddingValues, ShellNav) -> Unit = { padding, nav ->
        HomeRoute(nav, Modifier.padding(padding))
    },
    val explore: @Composable (PaddingValues, ShellNav) -> Unit = { padding, nav ->
        ExploreRoute(nav.openDetail, Modifier.padding(padding))
    },
    val favourites: @Composable (PaddingValues, ShellNav) -> Unit = { padding, nav ->
        FavouritesRoute(nav, Modifier.padding(padding))
    },
    val settings: @Composable (
        PaddingValues,
        onLicences: () -> Unit,
        onPaywall: () -> Unit
    ) -> Unit =
        { padding, open, paywall -> SettingsRoute(open, Modifier.padding(padding), paywall) },
    val detail: @Composable (PaddingValues, onBack: () -> Unit, onPaywall: () -> Unit) -> Unit =
        { padding, back, paywall -> DetailRoute(back, Modifier.padding(padding), paywall) },
    /** Opens the Paywall from Settings and from Detail's Pro gates (#160). */
    val paywall: @Composable (PaddingValues, onBack: () -> Unit) -> Unit = { padding, back ->
        PaywallRoute(back, Modifier.padding(padding))
    }
)
