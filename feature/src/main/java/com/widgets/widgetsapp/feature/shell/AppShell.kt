package com.widgets.widgetsapp.feature.shell

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.widgets.widgetsapp.feature.explore.ExploreScreen
import com.widgets.widgetsapp.feature.favourites.FavouritesScreen
import com.widgets.widgetsapp.feature.licences.LicencesScreen
import com.widgets.widgetsapp.feature.settings.SettingsRoute
import timber.log.Timber

/**
 * App shell (04 §1): bottom navigation for the four tabs, edge-to-edge through the [Scaffold]
 * insets, system back (with the predictive animation on API 36) through Navigation. [home] is the
 * Home tab's content; until U1b it is the v0.5 debug screen supplied by the app module.
 */
@Composable
fun AppShell(
    home: @Composable (PaddingValues) -> Unit,
    navController: NavHostController = rememberNavController(),
    settings: @Composable (PaddingValues, onLicences: () -> Unit) -> Unit = { padding, onLicences ->
        SettingsRoute(onLicences, Modifier.padding(padding))
    }
) {
    val entry by navController.currentBackStackEntryAsState()
    val current = entry?.destination?.route
    Scaffold(
        bottomBar = {
            NavigationBar {
                TopLevel.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = current == tab.route,
                        onClick = { navController.openTab(tab) },
                        icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                        label = { Text(stringResource(tab.label)) }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(navController, startDestination = TopLevel.HOME.route) {
            composable(TopLevel.HOME.route) { home(padding) }
            composable(TopLevel.EXPLORE.route) { ExploreScreen(Modifier.padding(padding)) }
            composable(TopLevel.FAVOURITES.route) { FavouritesScreen(Modifier.padding(padding)) }
            composable(TopLevel.SETTINGS.route) {
                settings(padding) { navController.navigate(Routes.LICENCES) }
            }
            composable(Routes.LICENCES) {
                LicencesScreen(onBack = { navController.popBackStack() }, Modifier.padding(padding))
            }
        }
    }
}

/** Opens [tab] with one copy per tab on the back stack, keeping each tab's state. */
private fun NavHostController.openTab(tab: TopLevel) {
    Timber.d("open tab %s", tab)
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
