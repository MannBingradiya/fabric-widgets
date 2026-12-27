package com.widgets.widgetsapp.widgets.render

import com.widgets.widgetsapp.core.fabric.engine.FabricSpec
import com.widgets.widgetsapp.core.fabric.engine.PatchGeometry
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The patch inside a bake of a spec, in pixels; text faces lay out inside it. */
data class PatchPixels(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
    val bottomRadius: Float
) {
    /** The prototype's base font size (`16cqmin`): 16% of the patch's short side. */
    val em: Float get() = BASE_OF_SIDE * min(width, height)

    companion object {
        private const val BASE_OF_SIDE = 0.16f

        fun of(spec: FabricSpec): PatchPixels {
            val d = spec.density
            val patch = PatchGeometry.patch(
                spec.shape,
                spec.widthPx / d.toDouble(),
                spec.heightPx / d.toDouble(),
                spec.cornerRadiusDp.toDouble(),
                spec.shadow
            )
            return PatchPixels(
                left = (patch.left * d).roundToInt(),
                top = (patch.top * d).roundToInt(),
                width = max(1, (patch.width * d).roundToInt()),
                height = max(1, (patch.height * d).roundToInt()),
                bottomRadius = (patch.bottomRadius * d).toFloat()
            )
        }
    }
}
