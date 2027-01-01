package com.widgets.widgetsapp.feature.licences

import androidx.compose.ui.test.junit4.createComposeRule
import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.feature.common.FontScale
import com.widgets.widgetsapp.feature.common.LARGE_FONT
import com.widgets.widgetsapp.feature.common.SPLIT_SCREEN
import com.widgets.widgetsapp.feature.common.WIDE_SHORT
import com.widgets.widgetsapp.feature.common.assertAccessible
import com.widgets.widgetsapp.feature.theme.SettingsTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** T1b (#162): Licences is readable and reachable at normal and large text. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LicencesScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private fun show(scale: Float) = rule.setContent {
        FontScale(scale) { SettingsTheme(AppSettings()) { LicencesScreen(onBack = {}) } }
    }

    @Test
    fun itemsHaveLabelsAndLargeTouchTargets() {
        show(1f)
        rule.assertAccessible(rule.density.density)
    }

    @Test
    fun itemsStayAccessibleWithLargeText() {
        show(LARGE_FONT)
        rule.assertAccessible(rule.density.density)
    }

    @Test
    @Config(qualifiers = SPLIT_SCREEN)
    fun itemsFitASplitScreenWindow() {
        show(1f)
        rule.assertAccessible(rule.density.density)
    }

    @Test
    @Config(qualifiers = WIDE_SHORT)
    fun itemsFitTheWidestShortWindow() {
        show(1f)
        rule.assertAccessible(rule.density.density)
    }
}
