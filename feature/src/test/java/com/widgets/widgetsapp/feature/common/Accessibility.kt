package com.widgets.widgetsapp.feature.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertTrue

/** Material's minimum touch target (STYLE_GUIDE, PLAN_03 accessibility). */
const val MIN_TOUCH_DP = 48f

/** PLAN_03 test plan: screens must work with the system font at 200%. */
const val LARGE_FONT = 2f

/**
 * T1b (#162): every clickable item that is composed has a label (its own or its children's text or
 * content description, as TalkBack reads it) and a touch area of at least [MIN_TOUCH_DP] each way.
 * Returns how many items were checked.
 */
fun SemanticsNodeInteractionsProvider.assertAccessible(density: Float): Int {
    val count = onAllNodes(hasClickAction()).fetchSemanticsNodes().size
    val problems = (0 until count).mapNotNull { index ->
        val item = onAllNodes(hasClickAction())[index]
        // Touch areas are measured on screen: scroll the item into view first when it can scroll.
        runCatching { item.performScrollTo() }
        problem(item.fetchSemanticsNode(), density)
    }
    assertTrue("not accessible:\n" + problems.joinToString("\n"), problems.isEmpty())
    return count
}

private fun problem(node: SemanticsNode, density: Float): String? {
    val config = node.config
    val label = listOfNotNull(
        config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(),
        config.getOrNull(SemanticsProperties.Text)?.joinToString(),
        config.getOrNull(SemanticsProperties.EditableText)?.text,
        config.getOrNull(SemanticsProperties.StateDescription)
    ).joinToString().trim()
    // Compose widens a small item's touch area to 48 dp; the clipped touch bounds include that.
    val touch = node.touchBoundsInRoot
    val width = touch.width / density
    val height = touch.height / density
    return when {
        label.isEmpty() -> "no label: node ${node.id} at ${node.boundsInRoot}"
        width < MIN_TOUCH_DP - 0.5f || height < MIN_TOUCH_DP - 0.5f ->
            "too small: \"$label\" ${width.toInt()}x${height.toInt()} dp"
        else -> null
    }
}

/** Renders [content] with the system font scaled by [scale] (Settings > Font size). */
@Composable
fun FontScale(scale: Float, content: @Composable () -> Unit) {
    val base = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(base.density, scale)) { content() }
}
