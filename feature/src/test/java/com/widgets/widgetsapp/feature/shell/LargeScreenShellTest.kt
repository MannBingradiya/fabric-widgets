package com.widgets.widgetsapp.feature.shell

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.feature.common.NavStyle
import com.widgets.widgetsapp.feature.common.READABLE_WIDTH
import com.widgets.widgetsapp.feature.common.navStyle
import com.widgets.widgetsapp.feature.theme.SettingsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * T1c (#164): on tablets, landscape and wide split-screen windows the tabs move to a side rail and
 * the content stays within [READABLE_WIDTH], centred; narrow windows keep the bottom bar.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LargeScreenShellTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val screens = ShellScreens(
        home = { padding, nav ->
            Box(Modifier.padding(padding).fillMaxSize().testTag(CONTENT)) {
                TextButton({ nav.openDetail("clock-an0") }) { Text("home body") }
            }
        },
        explore = { _, _ -> Text("explore body") },
        favourites = { _, _ -> Text("favourites body") },
        settings = { _, _, _ -> Text("settings body") },
        detail = { _, onBack, _ -> TextButton(onBack) { Text("detail body") } },
        paywall = { _, onBack -> TextButton(onBack) { Text("paywall body") } }
    )

    private fun show() = rule.setContent {
        SettingsTheme(AppSettings()) { AppShell(screens = screens) }
    }

    @Test
    fun railFromTheMediumWidthClass() {
        assertEquals(NavStyle.BOTTOM_BAR, navStyle(599.dp))
        assertEquals(NavStyle.RAIL, navStyle(600.dp))
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun phoneKeepsTheBottomBarAndFullWidth() {
        show()
        rule.onNodeWithTag(TAG_BAR).assertExists()
        rule.onNodeWithTag(TAG_RAIL).assertDoesNotExist()
        assertEquals(rule.onRoot().getBoundsInRoot().width, contentWidth())
    }

    @Test
    @Config(qualifiers = "w360dp-h400dp")
    fun splitScreenKeepsTheBottomBar() {
        show()
        rule.onNodeWithTag(TAG_BAR).assertExists()
        rule.onNodeWithText("home body").performClick()
        rule.onNodeWithText("detail body").assertExists()
    }

    @Test
    @Config(qualifiers = "w800dp-h360dp-land")
    fun phoneLandscapeUsesTheRailAndCapsContent() = assertRailAndCap()

    @Test
    @Config(qualifiers = "w840dp-h1200dp")
    fun tabletUsesTheRailAndCapsContent() = assertRailAndCap()

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land")
    fun tabletLandscapeUsesTheRailAndCapsContent() = assertRailAndCap()

    private fun assertRailAndCap() {
        show()
        rule.onNodeWithTag(TAG_RAIL).assertExists()
        rule.onNodeWithTag(TAG_BAR).assertDoesNotExist()
        assertEquals(READABLE_WIDTH, contentWidth())
        // Centred in the space right of the rail.
        val content = rule.onNodeWithTag(CONTENT).getBoundsInRoot()
        val rail = rule.onNodeWithTag(TAG_RAIL).getBoundsInRoot()
        val window = rule.onRoot().getBoundsInRoot()
        val leftGap = content.left - rail.right
        val rightGap = window.right - content.right
        assertTrue("not centred: $leftGap vs $rightGap", (leftGap - rightGap).value in -1f..1f)
        // The rail switches tabs and keeps the selection, as the bottom bar does.
        rule.onNodeWithText("Explore").performClick()
        rule.onNodeWithText("explore body").assertExists()
        rule.onNodeWithText("Explore").assertIsSelected()
        rule.onNodeWithText("Home").performClick()
        rule.onNodeWithText("home body").performClick()
        rule.onNodeWithText("detail body").assertExists()
        rule.onNodeWithText("Home").assertIsSelected()
    }

    private fun contentWidth() = rule.onNodeWithTag(CONTENT).getBoundsInRoot().width

    private companion object {
        const val CONTENT = "content"
    }
}
