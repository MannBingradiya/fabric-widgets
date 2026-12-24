package com.widgets.widgetsapp.feature.theme

import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.core.data.settings.AppearanceMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsThemeTest {
    @Test
    fun appearanceDecidesDarkness() {
        assertFalse(isDark(AppSettings(appearance = AppearanceMode.LIGHT), systemDark = true))
        assertTrue(isDark(AppSettings(appearance = AppearanceMode.DARK), systemDark = false))
        assertTrue(isDark(AppSettings(appearance = AppearanceMode.SYSTEM), systemDark = true))
        assertFalse(isDark(AppSettings(appearance = AppearanceMode.SYSTEM), systemDark = false))
    }
}
