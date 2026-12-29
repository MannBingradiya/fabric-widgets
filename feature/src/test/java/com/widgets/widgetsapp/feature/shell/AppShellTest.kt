package com.widgets.widgetsapp.feature.shell

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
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

    private val screens = ShellScreens(
        home = { _, nav ->
            Column {
                Text("home body")
                TextButton({ nav.openDetail("clock-an0") }) { Text("open detail") }
                TextButton({ nav.openPreset(3) }) { Text("open preset") }
                TextButton(nav.openSettings) { Text("open settings") }
            }
        },
        explore = { _, nav ->
            TextButton({ nav.openDetail("clock-an0") }) { Text("explore body") }
        },
        favourites = { _, _ -> Text("favourites body") },
        settings = { padding, onLicences, onPaywall ->
            SettingsScreen(
                AppSettings(),
                null,
                actions.copy(licences = onLicences, pro = onPaywall),
                Modifier.padding(padding)
            )
        },
        detail = { _, onBack, onPaywall ->
            Column {
                TextButton(onBack) { Text("detail body") }
                TextButton(onPaywall) { Text("detail paywall") }
            }
        },
        paywall = { _, onBack -> TextButton(onBack) { Text("paywall body") } }
    )

    private fun show() = rule.setContent {
        SettingsTheme(AppSettings()) { AppShell(screens = screens) }
    }

    @Test
    fun tabsSwitchScreens() {
        show()
        rule.onNodeWithText("home body").assertExists()
        rule.onNodeWithText("Explore").performClick()
        rule.onNodeWithText("explore body").assertExists()
        rule.onNodeWithText("Explore").assertIsSelected()
        rule.onNodeWithText("Favourites").performClick()
        rule.onNodeWithText("favourites body").assertExists()
        rule.onNodeWithText("Home").performClick()
        rule.onNodeWithText("home body").assertExists()
    }

    @Test
    fun detailOpensOverItsTabAndGoesBack() {
        show()
        rule.onNodeWithText("Explore").performClick()
        rule.onNodeWithText("explore body").performClick()
        rule.onNodeWithText("detail body").assertExists()
        rule.onNodeWithText("Explore").assertIsSelected()
        rule.onNodeWithText("Home").assertIsNotSelected()
        rule.onNodeWithText("detail body").performClick()
        rule.onNodeWithText("explore body").assertExists()
        rule.onNodeWithText("Home").performClick()
        rule.onNodeWithText("open preset").performClick()
        rule.onNodeWithText("detail body").assertExists()
        rule.onNodeWithText("Home").assertIsSelected()
    }

    @Test
    fun detailAndSettingsOpenThePaywallOverTheirTab() {
        show()
        rule.onNodeWithText("Explore").performClick()
        rule.onNodeWithText("explore body").performClick()
        rule.onNodeWithText("detail paywall").performClick()
        rule.onNodeWithText("paywall body").assertExists()
        rule.onNodeWithText("Explore").assertIsSelected()
        rule.onNodeWithText("paywall body").performClick()
        rule.onNodeWithText("detail body").assertExists()
        rule.onNodeWithText("Settings").performClick()
        rule.onNodeWithText("Fabric Widgets Pro").performScrollTo().performClick()
        rule.onNodeWithText("paywall body").assertExists()
        rule.onNode(hasText("Settings") and isSelectable()).assertIsSelected()
    }

    @Test
    fun homeOpensSettings() {
        show()
        rule.onNodeWithText("open settings").performClick()
        rule.onNodeWithText("Clear cached fabric images").assertExists()
        rule.onNode(hasText("Settings") and isSelectable()).assertIsSelected()
    }

    @Test
    fun detailRoutesCarryTheIds() {
        assertEquals("detail/clock-an0", Routes.detail("clock-an0"))
        assertEquals("detail/clock-an0?preset=4", Routes.detail(Routes.PRESET_DEFINITION, 4))
        assertEquals("detail/{definitionId}?preset={preset}", Routes.DETAIL)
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
        val metNorway = "Weather data from MET Norway (Locationforecast)"
        rule.onNode(hasScrollAction()).performScrollToNode(hasText(metNorway))
        rule.onNodeWithText(metNorway).assertExists()
        rule.onNode(hasScrollAction()).performScrollToNode(hasText("Back"))
        rule.onNodeWithText("Back").performClick()
        rule.onNodeWithText("Clear cached fabric images").assertExists()
    }
}
