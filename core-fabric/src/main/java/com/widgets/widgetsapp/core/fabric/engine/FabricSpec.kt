package com.widgets.widgetsapp.core.fabric.engine

import com.widgets.widgetsapp.core.fabric.color.Appearance
import com.widgets.widgetsapp.core.fabric.color.ColorRequest
import com.widgets.widgetsapp.core.fabric.color.ResolvedColors

/** Stitch styles (02 §5). */
enum class StitchStyle { RUNNING, TOPSTITCH, BLANKET, NONE }

/** Patch shapes the cloth is clipped to (01 §6). */
enum class PatchShape { ROUNDED_RECT, PILL, CIRCLE, ARCH }

/**
 * Everything one bake needs (02 §2). Sizes are pixels; [density] is pixels per dp. Fabric
 * parameters are clamped by [normalized] to the 01 §6 ranges. [instanceId] seeds the
 * per-instance texture offset (layers 4 to 7).
 */
data class FabricSpec(
    val colors: ColorRequest,
    val widthPx: Int,
    val heightPx: Int,
    val density: Float,
    val instanceId: String,
    val stitch: StitchStyle = StitchStyle.RUNNING,
    val shape: PatchShape = PatchShape.ROUNDED_RECT,
    val cornerRadiusDp: Float = FabricParams.CORNER_RADIUS,
    val textureIntensity: Float = FabricParams.TEXTURE_DEFAULT,
    val weaveScale: Float = FabricParams.WEAVE_DEFAULT,
    val zoom: Float = FabricParams.ZOOM_DEFAULT,
    val backgroundOpacity: Float = 1f,
    val shadow: Boolean = true
) {
    /** Same spec with every fabric parameter inside its range. */
    fun normalized(): FabricSpec = copy(
        textureIntensity = textureIntensity.coerceIn(0f, 1f),
        weaveScale = weaveScale.coerceIn(FabricParams.WEAVE_MIN, FabricParams.WEAVE_MAX),
        zoom = zoom.coerceIn(FabricParams.ZOOM_MIN, FabricParams.ZOOM_MAX),
        backgroundOpacity = backgroundOpacity.coerceIn(0f, 1f),
        cornerRadiusDp = cornerRadiusDp.coerceAtLeast(0f)
    )

    /** Stitches are left out for style None and for background opacity 0.3 or less (02 §5). */
    val drawsStitches: Boolean
        get() = stitch != StitchStyle.NONE && backgroundOpacity > FabricParams.STITCH_MIN_OPACITY

    /**
     * Cache key (02 §9): the resolved colours instead of the request, so two requests that
     * resolve to the same colours share a bitmap.
     */
    fun bakeKey(resolved: ResolvedColors): BakeKey {
        val n = normalized()
        return BakeKey(
            resolved = resolved,
            presetKey = colors.preset.key,
            appearance = colors.appearance,
            widthPx = widthPx,
            heightPx = heightPx,
            density = density,
            instanceId = instanceId,
            stitch = stitch,
            shape = shape,
            cornerRadiusDp = n.cornerRadiusDp,
            textureIntensity = n.textureIntensity,
            weaveScale = n.weaveScale,
            zoom = n.zoom,
            backgroundOpacity = n.backgroundOpacity,
            shadow = shadow
        )
    }
}

data class BakeKey(
    val resolved: ResolvedColors,
    val presetKey: String,
    val appearance: Appearance,
    val widthPx: Int,
    val heightPx: Int,
    val density: Float,
    val instanceId: String,
    val stitch: StitchStyle,
    val shape: PatchShape,
    val cornerRadiusDp: Float,
    val textureIntensity: Float,
    val weaveScale: Float,
    val zoom: Float,
    val backgroundOpacity: Float,
    val shadow: Boolean
)

/** Fabric parameter defaults and ranges (01 §6, 02 §4, §7). */
object FabricParams {
    const val TEXTURE_DEFAULT = 0.9f
    const val DARK_TEXTURE_FACTOR = 1.25f
    const val WEAVE_DEFAULT = 0.7f
    const val WEAVE_MIN = 0.4f
    const val WEAVE_MAX = 1.4f
    const val ZOOM_DEFAULT = 1f
    const val ZOOM_MIN = 0.5f
    const val ZOOM_MAX = 2.4f
    const val CORNER_RADIUS = 20f
    const val STITCH_MIN_OPACITY = 0.3f
}
