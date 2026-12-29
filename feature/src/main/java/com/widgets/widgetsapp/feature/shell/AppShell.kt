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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.widgets.widgetsapp.feature.detail.DetailViewModel
import com.widgets.widgetsapp.feature.licences.LicencesScreen
import timber.log.Timber

/**
 * App shell (04 §1): bottom navigation for the four tabs, edge-to-edge through the [Scaffold]
 * insets, system back (with the predictive animation on API 36) through Navigation. Detail opens
 * over the tab it came from, and that tab stays selected.
 */
@Composable
fun AppShell(
    navController: NavHostController = rememberNavController(),
    screens: ShellScreens = remember { ShellScreens() }
) {
    val entry by navController.currentBackStackEntryAsState()
    val current = entry?.destination?.route
    // Detail, the Paywall and Licences open over a tab; that tab stays selected beneath them.
    var tabRoute by rememberSaveable { mutableStateOf(TopLevel.HOME.route) }
    if (TopLevel.entries.any { it.route == current }) tabRoute = checkNotNull(current)
    val nav = remember(navController) {
        ShellNav(
            openDetail = { navController.navigate(Routes.detail(it)) },
            openPreset = { navController.navigate(Routes.detail(Routes.PRESET_DEFINITION, it)) },
            openSettings = { navController.openTab(TopLevel.SETTINGS) }
        )
    }
    Scaffold(
        bottomBar = {
            NavigationBar {
                TopLevel.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = tabRoute == tab.route,
                        onClick = { navController.openTab(tab) },
                        icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                        label = { Text(stringResource(tab.label)) }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(navController, startDestination = TopLevel.HOME.route) {
            composable(TopLevel.HOME.route) { screens.home(padding, nav) }
            composable(TopLevel.EXPLORE.route) { screens.explore(padding, nav) }
            composable(TopLevel.FAVOURITES.route) { screens.favourites(padding, nav) }
            composable(TopLevel.SETTINGS.route) {
                screens.settings(
                    padding,
                    { navController.navigate(Routes.LICENCES) },
                    { navController.navigate(Routes.PAYWALL) }
                )
            }
            overlays(navController, screens, padding)
        }
    }
}

/** Screens that open over a tab: the Paywall, Licences and Detail. */
private fun NavGraphBuilder.overlays(
    navController: NavHostController,
    screens: ShellScreens,
    padding: PaddingValues
) {
    composable(Routes.PAYWALL) {
        screens.paywall(padding) { navController.popBackStack() }
    }
    composable(Routes.LICENCES) {
        LicencesScreen(onBack = { navController.popBackStack() }, Modifier.padding(padding))
    }
    composable(
        Routes.DETAIL,
        arguments = listOf(
            navArgument(DetailViewModel.ARG_DEFINITION) { type = NavType.StringType },
            navArgument(DetailViewModel.ARG_PRESET) {
                type = NavType.LongType
                defaultValue = DetailViewModel.NO_PRESET
            }
        )
    ) {
        screens.detail(
            padding,
            { navController.popBackStack() },
            { navController.navigate(Routes.PAYWALL) }
        )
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
