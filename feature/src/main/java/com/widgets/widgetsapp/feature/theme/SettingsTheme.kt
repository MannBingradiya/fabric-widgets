package com.widgets.widgetsapp.feature.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.core.data.settings.AppearanceMode
import com.widgets.widgetsapp.core.data.settings.ThemeMaterial
import com.widgets.widgetsapp.core.design.FabricAppTheme

/** Whether [settings] ask for the dark token set, given the phone's own dark theme. */
fun isDark(settings: AppSettings, systemDark: Boolean): Boolean = when (settings.appearance) {
    AppearanceMode.LIGHT -> false
    AppearanceMode.DARK -> true
    AppearanceMode.SYSTEM -> systemDark
}

/** App theme from the stored settings (material and appearance). */
@Composable
fun SettingsTheme(settings: AppSettings, content: @Composable () -> Unit) {
    FabricAppTheme(
        denim = settings.material == ThemeMaterial.DENIM,
        dark = isDark(settings, isSystemInDarkTheme()),
        content = content
    )
}
