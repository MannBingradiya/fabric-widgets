package com.widgets.widgetsapp.feature.shell

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.core.data.settings.AppearanceMode
import com.widgets.widgetsapp.core.data.settings.ThemeMaterial
import com.widgets.widgetsapp.feature.settings.SettingsActions
import com.widgets.widgetsapp.feature.settings.SettingsScreen
import com.widgets.widgetsapp.feature.theme.SettingsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppShellTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val picked = mutableListOf<Any>()

    private val actions = SettingsActions(
        material = { picked += it },
        appearance = { picked += it },
        unit = { picked += it },
        city = { picked += "city" },
        clearCache = { picked += "clear" },
        licences = {}
    )

    private fun show() = rule.setContent {
        SettingsTheme(AppSettings()) {
            AppShell(
                home = { Text("home body") },
                settings = { padding, onLicences ->
                    SettingsScreen(
                        AppSettings(),
                        null,
                        actions.copy(licences = onLicences),
                        Modifier.padding(padding)
                    )
                }
            )
        }
    }

    @Test
    fun tabsSwitchScreens() {
        show()
        rule.onNodeWithText("home body").assertExists()
        rule.onNodeWithText("Explore").performClick()
        rule.onNodeWithText("Widgets are on the way").assertExists()
        rule.onNodeWithText("Explore").assertIsSelected()
        rule.onNodeWithText("Favourites").performClick()
        rule.onNodeWithText("No favourites yet").assertExists()
        rule.onNodeWithText("Home").performClick()
        rule.onNodeWithText("home body").assertExists()
    }

    @Test
    fun settingsReportChoicesAndOpenLicences() {
        show()
        rule.onNodeWithText("Settings").performClick()
        rule.onNodeWithText("Denim").performClick()
        rule.onNodeWithText("Dark").performClick()
        rule.onNodeWithText("Clear cached fabric images").performScrollTo().performClick()
        assertEquals(listOf(ThemeMaterial.DENIM, AppearanceMode.DARK, "clear"), picked)
        rule.onNodeWithText("Licences").performScrollTo().performClick()
        rule.onNodeWithText("Rough Linen texture (Poly Haven)").assertExists()
        rule.onNodeWithText("Back").performClick()
        rule.onNodeWithText("Clear cached fabric images").assertExists()
    }
}
