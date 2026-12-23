package com.widgets.widgetsapp.widgets.render

import android.appwidget.AppWidgetManager
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import kotlin.math.abs
import timber.log.Timber

/**
 * The one widget size that gets a full cloth bake (#96).
 *
 * With `SizeMode.Exact`, Glance draws the widget once for every size in the launcher's
 * `OPTION_APPWIDGET_SIZES`. A launcher may list several sizes (portrait and landscape, or more),
 * and baking each one costs 100 ms or more. The app cannot know which listed size is on
 * screen, so it follows the Android convention: the portrait size is the minimum width and the
 * maximum height the launcher reports. The listed size closest to that is the main size; every
 * other size shows the cached bake or the never-blank fallback cloth.
 *
 * All values are in dp, so the rule is the same on every screen size and density.
 */
object MainSize {
    /** Sizes closer than this (dp) count as the same size; launchers report fractional dp. */
    private const val TOLERANCE_DP = 0.5f

    data class Box(val widthDp: Float, val heightDp: Float)

    /**
     * The main size, or null when every size Glance draws may be baked (the launcher gave
     * neither a size list nor min and max sizes; Glance then draws one size only).
     */
    fun pick(minWidthDp: Int, maxHeightDp: Int, sizes: List<Box>): Box? {
        val portrait = if (minWidthDp > 0 && maxHeightDp > 0) {
            Box(minWidthDp.toFloat(), maxHeightDp.toFloat())
        } else {
            null
        }
        return when {
            sizes.isEmpty() -> portrait
            portrait == null -> sizes.first()
            else -> sizes.minBy { squareDistance(it, portrait) }
        }
    }

    /** Reads the launcher's options bundle (Glance's `LocalAppWidgetOptions`). */
    fun fromOptions(options: Bundle): Box? {
        val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val maxHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        val sizes = sizesOf(options).map { Box(it.width, it.height) }
        val main = pick(minWidth, maxHeight, sizes)
        Timber.v(
            "main size %s from min width %d, max height %d, %d listed sizes %s",
            main,
            minWidth,
            maxHeight,
            sizes.size,
            sizes
        )
        return main
    }

    /** True when [size] should be baked: it is the main size, or there is no main size. */
    fun isMain(size: Box, main: Box?): Boolean {
        if (main == null) return true
        return abs(size.widthDp - main.widthDp) <= TOLERANCE_DP &&
            abs(size.heightDp - main.heightDp) <= TOLERANCE_DP
    }

    private fun sizesOf(options: Bundle): List<SizeF> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            options.getParcelableArrayList(
                AppWidgetManager.OPTION_APPWIDGET_SIZES,
                SizeF::class.java
            )
        } else {
            @Suppress("DEPRECATION")
            options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES)
        }.orEmpty()

    private fun squareDistance(a: Box, b: Box): Float {
        val dw = a.widthDp - b.widthDp
        val dh = a.heightDp - b.heightDp
        return dw * dw + dh * dh
    }
}
