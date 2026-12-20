package com.widgets.widgetsapp.core.fabric.engine

import kotlin.math.max
import kotlin.math.min

/**
 * The patch inside the bitmap, in dp: position, size, and corner radii (top corners share
 * [topRadius], bottom corners share [bottomRadius]).
 */
data class PatchRect(
    val left: Double,
    val top: Double,
    val width: Double,
    val height: Double,
    val topRadius: Double,
    val bottomRadius: Double
) {
    val right: Double get() = left + width
    val bottom: Double get() = top + height

    /** The same shape moved [d] dp inward on every side. */
    fun inset(d: Double): PatchRect = PatchRect(
        left = left + d,
        top = top + d,
        width = max(0.0, width - 2 * d),
        height = max(0.0, height - 2 * d),
        topRadius = max(0.0, topRadius - d),
        bottomRadius = max(0.0, bottomRadius - d)
    )
}

/** Pure geometry for the patch and the per-instance offset. No Android types. */
object PatchGeometry {
    /** Shadow margin around the patch (01 §6: 6 to 12 dp). */
    const val SHADOW_MARGIN_DP = 12.0

    /**
     * Inset from the patch edge to the area where text sits, inside the stitch line. The contrast
     * guard measures the baked pixels there (02 §6 step 1).
     */
    const val TEXT_INSET_DP = 24.0

    /** Per-instance texture offset range (01 §6: 0 to 420 dp). */
    const val MAX_OFFSET_DP = 420

    // Prototype arch: CSS border-radius 999px 999px 24px 24px, scaled down as CSS does.
    private const val ARCH_TOP = 999.0
    private const val ARCH_BOTTOM = 24.0
    private const val FNV_OFFSET = 0x811C9DC5L
    private const val FNV_PRIME = 0x01000193L
    private const val MASK_32 = 0xFFFFFFFFL
    private const val BYTE_MASK = 0xFFL

    fun patch(
        shape: PatchShape,
        widthDp: Double,
        heightDp: Double,
        cornerRadiusDp: Double,
        shadow: Boolean
    ): PatchRect {
        val margin = if (shadow) min(SHADOW_MARGIN_DP, min(widthDp, heightDp) / 4) else 0.0
        val w = max(1.0, widthDp - 2 * margin)
        val h = max(1.0, heightDp - 2 * margin)
        val half = min(w, h) / 2
        return when (shape) {
            PatchShape.ROUNDED_RECT -> {
                val r = min(cornerRadiusDp, half)
                PatchRect(margin, margin, w, h, r, r)
            }
            PatchShape.PILL -> PatchRect(margin, margin, w, h, half, half)
            PatchShape.CIRCLE -> {
                val side = min(w, h)
                PatchRect(
                    margin + (w - side) / 2,
                    margin + (h - side) / 2,
                    side,
                    side,
                    side / 2,
                    side / 2
                )
            }
            PatchShape.ARCH -> {
                // CSS scales all radii by one factor when adjacent radii overflow a side.
                val f = min(1.0, min(w / (2 * ARCH_TOP), h / (ARCH_TOP + ARCH_BOTTOM)))
                PatchRect(margin, margin, w, h, ARCH_TOP * f, ARCH_BOTTOM * f)
            }
        }
    }

    /** Stable offset (x, y) in 0..[MAX_OFFSET_DP] dp from the instance id (FNV-1a 32-bit). */
    fun instanceOffset(instanceId: String): Pair<Double, Double> {
        var hash = FNV_OFFSET
        instanceId.toByteArray(Charsets.UTF_8).forEach { b ->
            hash = ((hash xor (b.toLong() and BYTE_MASK)) * FNV_PRIME) and MASK_32
        }
        val range = MAX_OFFSET_DP + 1L
        return (hash % range).toDouble() to ((hash / range) % range).toDouble()
    }
}
