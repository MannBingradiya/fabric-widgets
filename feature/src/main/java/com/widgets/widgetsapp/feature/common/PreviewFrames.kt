package com.widgets.widgetsapp.feature.common

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import com.widgets.widgetsapp.widgets.preview.PreviewFrame

/**
 * The bake frame for a [sizeDp] preview on this screen. The widget's SYSTEM appearance follows the
 * phone, not the app theme, so previews do too.
 */
@Composable
fun previewFrame(sizeDp: Float): PreviewFrame {
    val density = LocalDensity.current.density
    val dpi = LocalResources.current.displayMetrics.densityDpi
    val night = isSystemInDarkTheme()
    return remember(sizeDp, density, dpi, night) { PreviewFrame(sizeDp, density, dpi, night) }
}
