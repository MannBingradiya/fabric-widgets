package com.widgets.widgetsapp.widgets.clock

import com.widgets.widgetsapp.core.fabric.engine.FabricSpec
import com.widgets.widgetsapp.core.fabric.engine.PatchGeometry
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import timber.log.Timber

/**
 * Where the `clock-an0` clock sits: a square centred on the patch, [INSET_DP] inside its edge so
 * the dial clears the stitch line (largest stitch inset 8 dp plus 3.4 dp thread).
 */
object ClockGeometry {
    const val INSET_DP = 12.0

    /** Side of the clock square in dp for a bake of [spec] (the patch, not its shadow). */
    fun sideDp(spec: FabricSpec): Float {
        val d = spec.density.toDouble()
        val patch = PatchGeometry.patch(
            spec.shape,
            spec.widthPx / d,
            spec.heightPx / d,
            spec.cornerRadiusDp.toDouble(),
            spec.shadow
        ).inset(INSET_DP)
        val side = max(1.0, min(patch.width, patch.height)).toFloat()
        Timber.v("clock side %.1fdp for %dx%dpx", side, spec.widthPx, spec.heightPx)
        return side
    }

    fun sidePx(spec: FabricSpec): Int = max(1, (sideDp(spec) * spec.density).roundToInt())
}
