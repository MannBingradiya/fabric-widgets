package com.widgets.widgetsapp.feature.shell

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.widgets.widgetsapp.feature.R
import com.widgets.widgetsapp.feature.detail.DetailViewModel.Companion.ARG_DEFINITION
import com.widgets.widgetsapp.feature.detail.DetailViewModel.Companion.ARG_PRESET
import com.widgets.widgetsapp.widgets.clock.ClockAnalog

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
    const val PAYWALL = "paywall"

    /** Detail/Customise for one definition, optionally seeded from a saved preset. */
    const val DETAIL = "detail/{$ARG_DEFINITION}?$ARG_PRESET={$ARG_PRESET}"

    /**
     * Saved presets are fabric looks, not widgets; until more definitions exist they open on
     * `clock-an0`.
     */
    const val PRESET_DEFINITION = ClockAnalog.DEFINITION_ID

    fun detail(definitionId: String, presetId: Long? = null): String =
        "detail/$definitionId" + (presetId?.let { "?$ARG_PRESET=$it" } ?: "")
}
