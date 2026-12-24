package com.widgets.widgetsapp.feature.shell

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.widgets.widgetsapp.feature.R

/** Bottom navigation tabs (04 §1), in order. */
enum class TopLevel(val route: String, @StringRes val label: Int, @DrawableRes val icon: Int) {
    HOME("home", R.string.nav_home, R.drawable.ic_nav_home),
    EXPLORE("explore", R.string.nav_explore, R.drawable.ic_nav_explore),
    FAVOURITES("favourites", R.string.nav_favourites, R.drawable.ic_nav_favourites),
    SETTINGS("settings", R.string.nav_settings, R.drawable.ic_nav_settings)
}

/** Routes outside the tabs. */
object Routes {
    const val LICENCES = "licences"
}
