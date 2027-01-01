package com.widgets.widgetsapp.feature.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Widest a screen's content grows on tablets, landscape and wide split-screen windows. */
val READABLE_WIDTH: Dp = 640.dp

/** Window width from which the tabs move to a side rail (Material 3 medium width class). */
val RAIL_FROM_WIDTH: Dp = 600.dp

/** How the four tabs are shown for a window [width]. */
enum class NavStyle { BOTTOM_BAR, RAIL }

fun navStyle(width: Dp): NavStyle = if (width >=
    RAIL_FROM_WIDTH
) {
    NavStyle.RAIL
} else {
    NavStyle.BOTTOM_BAR
}

/** Fills the width up to [READABLE_WIDTH]; centre it with the parent's alignment. */
fun Modifier.readableWidth(): Modifier = widthIn(max = READABLE_WIDTH).fillMaxWidth()
