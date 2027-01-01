package com.widgets.widgetsapp.feature.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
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
import com.widgets.widgetsapp.feature.common.NavStyle
import com.widgets.widgetsapp.feature.common.RAIL_FROM_WIDTH
import com.widgets.widgetsapp.feature.common.READABLE_WIDTH
import com.widgets.widgetsapp.feature.common.navStyle
import com.widgets.widgetsapp.feature.common.readableWidth
import com.widgets.widgetsapp.feature.detail.DetailViewModel
import com.widgets.widgetsapp.feature.licences.LicencesScreen
import timber.log.Timber

/**
 * App shell (04 §1): the four tabs in a bottom bar, or in a side rail when the window is
 * [RAIL_FROM_WIDTH] or wider (tablets, landscape, wide split-screen); content stays within
 * [READABLE_WIDTH]. Edge-to-edge through the [Scaffold] insets, system back (with the predictive
 * animation on API 36) through Navigation. Detail opens over the tab it came from, and that tab
 * stays selected.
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
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val style = navStyle(maxWidth)
        val tabs: @Composable () -> Unit = {
            TabBar(style, tabRoute) { navController.openTab(it) }
        }
        Row {
            if (style == NavStyle.RAIL) tabs()
            Scaffold(
                bottomBar = { if (style == NavStyle.BOTTOM_BAR) tabs() },
                // The rail already keeps clear of the start inset.
                contentWindowInsets = if (style == NavStyle.RAIL) {
                    ScaffoldDefaults.contentWindowInsets.only(
                        WindowInsetsSides.Vertical + WindowInsetsSides.End
                    )
                } else {
                    ScaffoldDefaults.contentWindowInsets
                }
            ) { padding ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    ShellHost(navController, screens, nav, padding)
                }
            }
        }
    }
}

/** The tab and overlay destinations, capped at [READABLE_WIDTH] on wide windows. */
@Composable
private fun ShellHost(
    navController: NavHostController,
    screens: ShellScreens,
    nav: ShellNav,
    padding: PaddingValues
) {
    NavHost(
        navController,
        startDestination = TopLevel.HOME.route,
        modifier = Modifier.readableWidth()
    ) {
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

/** The four tabs as a bottom bar on narrow windows or a side rail on wide ones. */
@Composable
private fun TabBar(style: NavStyle, selectedRoute: String, onOpen: (TopLevel) -> Unit) {
    if (style == NavStyle.RAIL) {
        NavigationRail(Modifier.testTag(TAG_RAIL)) {
            TopLevel.entries.forEach { tab ->
                NavigationRailItem(
                    selected = selectedRoute == tab.route,
                    onClick = { onOpen(tab) },
                    icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                    label = { Text(stringResource(tab.label)) }
                )
            }
        }
    } else {
        NavigationBar(Modifier.testTag(TAG_BAR)) {
            TopLevel.entries.forEach { tab ->
                NavigationBarItem(
                    selected = selectedRoute == tab.route,
                    onClick = { onOpen(tab) },
                    icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                    label = { Text(stringResource(tab.label)) }
                )
            }
        }
    }
}

/** Test tags for the two tab layouts. */
internal const val TAG_RAIL = "nav-rail"
internal const val TAG_BAR = "nav-bar"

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
