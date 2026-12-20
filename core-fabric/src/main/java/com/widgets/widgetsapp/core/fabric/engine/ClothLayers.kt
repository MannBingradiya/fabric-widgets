// Layer constants are the 01 §6 table and prototype CSS values, kept as written there.
@file:Suppress("MagicNumber")

package com.widgets.widgetsapp.core.fabric.engine

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.max
import kotlin.math.min

internal const val PAINT_FLAGS =
    Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG

/** Patch outline as a path, in dp. */
internal fun PatchRect.toPath(): Path = Path().apply {
    val t = topRadius.toFloat()
    val b = bottomRadius.toFloat()
    addRoundRect(
        RectF(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat()),
        floatArrayOf(t, t, t, t, b, b, b, b),
        Path.Direction.CW
    )
}

/** SVG / CSS blur sigma (dp) to an Android blur radius (dp at [scale] px per dp). */
internal fun blurRadius(sigmaDp: Float, scale: Float): Float =
    max(0.5f, (sigmaDp * scale - 0.5f) / 0.57735f) / scale

/**
 * Layers 0 to 8 of 01 §6, in that fixed order. The canvas is in dp. Texture layers (4 to 7) are
 * skipped when [tiles] has no tile. Called once per bake; logging is done by the engine.
 */
internal class ClothLayers(private val tiles: TileSource) {
    /** Layer 0: two blurred shadows (prototype `.w` box-shadow), then the patch area cleared. */
    fun shadow(canvas: Canvas, patch: PatchRect, density: Float) {
        val color = Color.argb(0.42f, 18 / 255f, 12 / 255f, 4 / 255f)
        val far = patch.inset(5.0).toPath().apply { offset(0f, 9f) }
        canvas.drawPath(far, blurPaint(color, 9f, density))
        val near = patch.toPath().apply { offset(0f, 2f) }
        canvas.drawPath(
            near,
            blurPaint(Color.argb(0.2f, 18 / 255f, 12 / 255f, 4 / 255f), 1.5f, density)
        )
        canvas.drawPath(patch.toPath(), Paint(PAINT_FLAGS).apply { blendMode = BlendMode.CLEAR })
    }

    /** Layer 1: base colour with background opacity. */
    fun base(canvas: Canvas, patch: PatchRect, color: Int, opacity: Float) {
        val paint = Paint(PAINT_FLAGS).apply {
            this.color = color or (0xFF shl 24)
            alpha = (opacity * 255).toInt()
        }
        canvas.drawRect(patch.rectF(), paint)
    }

    /** Layer 2: radial 130% x 80% at (22%, 0), white 0.34 to clear at 58%. */
    fun softLight(canvas: Canvas, patch: PatchRect) =
        radial(canvas, patch, 0.22f, 0f, 1.3f, 0.8f, Color.argb(0.34f, 1f, 1f, 1f), 0.58f)

    /** Layer 3: radial 110% x 90% at (90%, 115%), black 0.17 to clear at 60%. */
    fun softShade(canvas: Canvas, patch: PatchRect) =
        radial(canvas, patch, 0.9f, 1.15f, 1.1f, 0.9f, Color.argb(0.17f, 0f, 0f, 0f), 0.6f)

    /** Layer 4: fold map tiled at 700 dp, soft light. */
    fun fold(canvas: Canvas, patch: PatchRect, offset: Pair<Double, Double>): Boolean {
        val tile = tiles.tile(TileNames.FOLD) ?: return false
        drawTile(canvas, patch, TileLayer(tile, 700f, 700f, BlendMode.SOFT_LIGHT, 1f), offset)
        return true
    }

    /** Layer 5: warp streaks at 366*w*z by 183*w*z dp, soft light. */
    fun warp(
        canvas: Canvas,
        patch: PatchRect,
        scale: Float,
        offset: Pair<Double, Double>
    ): Boolean {
        val tile = tiles.tile(TileNames.WARP) ?: return false
        drawTile(
            canvas,
            patch,
            TileLayer(tile, 366f * scale, 183f * scale, BlendMode.SOFT_LIGHT, 1f),
            offset
        )
        return true
    }

    /**
     * Layers 6 and 7: weave tile at 366*w*z dp, overlay at intensity [t]; then thread gaps (same
     * tile, colour matrix scale 1.98 translate -0.09, multiply at 0.24*t).
     */
    fun weave(
        canvas: Canvas,
        patch: PatchRect,
        name: String,
        layer: WeaveLayer,
        offset: Pair<Double, Double>
    ): Boolean {
        val tile = tiles.tile(name) ?: return false
        val tileW = 366f * layer.scale
        val tileH = tileW * tile.height / tile.width
        drawTile(
            canvas,
            patch,
            TileLayer(tile, tileW, tileH, BlendMode.OVERLAY, min(1f, layer.intensity)),
            offset
        )
        val gaps = ColorMatrixColorFilter(
            ColorMatrix(
                floatArrayOf(
                    1.98f, 0f, 0f, 0f, -0.09f * 255,
                    0f, 1.98f, 0f, 0f, -0.09f * 255,
                    0f, 0f, 1.98f, 0f, -0.09f * 255,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        val alpha = min(1f, layer.intensity * 0.24f)
        drawTile(
            canvas,
            patch,
            TileLayer(tile, tileW, tileH, BlendMode.MULTIPLY, alpha, gaps),
            offset
        )
        return true
    }

    /** Layer 8: 1 dp top highlight (white 0.38) and 1 dp bottom line (black 0.14) along the shape. */
    fun edges(canvas: Canvas, patch: PatchRect) {
        val outline = patch.toPath()
        val top = Path(outline).apply {
            op(Path(outline).apply { offset(0f, 1f) }, Path.Op.DIFFERENCE)
        }
        val bottom = Path(outline).apply {
            op(Path(outline).apply { offset(0f, -1f) }, Path.Op.DIFFERENCE)
        }
        canvas.drawPath(top, Paint(PAINT_FLAGS).apply { color = Color.argb(0.38f, 1f, 1f, 1f) })
        canvas.drawPath(bottom, Paint(PAINT_FLAGS).apply { color = Color.argb(0.14f, 0f, 0f, 0f) })
    }

    /** Weave tile scale (366 * w * z dp base) and intensity (t, x1.25 in Dark). */
    data class WeaveLayer(val scale: Float, val intensity: Float)

    private class TileLayer(
        val tile: Bitmap,
        val width: Float,
        val height: Float,
        val mode: BlendMode,
        val opacity: Float,
        val filter: ColorMatrixColorFilter? = null
    )

    private fun drawTile(
        canvas: Canvas,
        patch: PatchRect,
        layer: TileLayer,
        offset: Pair<Double, Double>
    ) {
        val shader = BitmapShader(
            layer.tile,
            Shader.TileMode.REPEAT,
            Shader.TileMode.REPEAT
        ).apply {
            setLocalMatrix(
                Matrix().apply {
                    setScale(layer.width / layer.tile.width, layer.height / layer.tile.height)
                    postTranslate(
                        (patch.left + offset.first).toFloat(),
                        (patch.top + offset.second).toFloat()
                    )
                }
            )
        }
        val paint = Paint(PAINT_FLAGS).apply {
            this.shader = shader
            blendMode = layer.mode
            alpha = (layer.opacity * 255).toInt()
            colorFilter = layer.filter
        }
        canvas.drawRect(patch.rectF(), paint)
    }

    /** CSS `radial-gradient(rx ry at cx cy, color, transparent stop)`, all relative to the patch. */
    @Suppress("LongParameterList")
    private fun radial(
        canvas: Canvas,
        patch: PatchRect,
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        color: Int,
        stop: Float
    ) {
        val w = patch.width.toFloat()
        val h = patch.height.toFloat()
        val gradient = RadialGradient(
            0f,
            0f,
            1f,
            intArrayOf(color, color and 0x00FFFFFF),
            floatArrayOf(0f, stop),
            Shader.TileMode.CLAMP
        )
        gradient.setLocalMatrix(
            Matrix().apply {
                setScale(rx * w, ry * h)
                postTranslate(patch.left.toFloat() + cx * w, patch.top.toFloat() + cy * h)
            }
        )
        canvas.drawRect(patch.rectF(), Paint(PAINT_FLAGS).apply { shader = gradient })
    }

    private fun blurPaint(color: Int, sigmaDp: Float, density: Float) = Paint(PAINT_FLAGS).apply {
        this.color = color
        maskFilter = BlurMaskFilter(blurRadius(sigmaDp, density), BlurMaskFilter.Blur.NORMAL)
    }
}

internal fun PatchRect.rectF() =
    RectF(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())
