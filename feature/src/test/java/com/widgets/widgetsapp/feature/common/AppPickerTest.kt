package com.widgets.widgetsapp.feature.common

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.widgets.widgetsapp.widgets.shortcut.AppShortcutOptions
import com.widgets.widgetsapp.widgets.shortcut.InstalledApps
import com.widgets.widgetsapp.widgets.shortcut.LauncherApp
import com.widgets.widgetsapp.widgets.shortcut.ResolvedApp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppPickerTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val notes = LauncherApp("Notes", AppShortcutOptions("com.example.notes", "a.Main"))
    private val maps = LauncherApp("Maps", AppShortcutOptions("com.example.maps", "b.Main"))

    private val apps = object : InstalledApps {
        override fun launcherApps(context: Context) = listOf(maps, notes)

        override fun resolve(context: Context, app: AppShortcutOptions): ResolvedApp? = null

        override fun icon(context: Context, app: AppShortcutOptions): Drawable? =
            if (app == notes.app) ColorDrawable(Color.RED) else null
    }

    @Test
    fun listShowsTheAppsAndPicksOne() {
        val picked = mutableListOf<LauncherApp>()
        rule.setContent { AppPickerList(onPick = { picked += it }, apps = apps) }
        rule.waitUntil(5_000) {
            rule.onAllNodesWithTextCount("Notes") > 0
        }
        rule.onNodeWithText("Maps").assertExists()
        rule.onNodeWithText("Notes").performClick()
        assertEquals(listOf(notes), picked)
    }

    @Test
    fun appRowsAreLabelledAndLargeEnoughAtLargeText() {
        rule.setContent { FontScale(LARGE_FONT) { AppPickerList(onPick = {}, apps = apps) } }
        rule.waitUntil(5_000) { rule.onAllNodesWithTextCount("Notes") > 0 }
        assertEquals(2, rule.assertAccessible(rule.density.density))
    }

    private fun AndroidComposeTestRule<*, *>.onAllNodesWithTextCount(text: String) =
        onAllNodes(hasText(text)).fetchSemanticsNodes().size
}
