package com.widgets.widgetsapp.spike.bake

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.max
import kotlin.math.min
import timber.log.Timber

/** What to bake. Sizes are CSS px (dp); [scale] is pixels per CSS px. */
data class ClothSpec(
    val preset: ClothPreset,
    val stitch: StitchStyle?,
    val dark: Boolean = false,
    val weave: Float = 0.7f,
    val texture: Float = 0.9f,
    val cornerRadius: Float = 20f
)

/**
 * Native port of the prototype `.w` cloth stack (docs/knowledge/Prototype, CSS `.w`, `.w::before`,
 * `.w::after`, `stitchSVG`). Spike S2/S6 only; simplified: no thread fuzz strokes, no hole rim arc.
 */
@Suppress("TooManyFunctions") // one function per prototype layer; throwaway spike code
class ClothBaker(private val tiles: TileStore) {
    private val antiAlias = Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG

    @Suppress("MagicNumber")
    fun bake(spec: ClothSpec, cssWidth: Float, cssHeight: Float, scale: Float): Bitmap {
        Timber.v(
            "bake %s %s %.0fx%.0f @%.2f",
            spec.preset.key,
            spec.stitch,
            cssWidth,
            cssHeight,
            scale
        )
        val bitmap = Bitmap.createBitmap(
            max(1, (cssWidth * scale).toInt()),
            max(1, (cssHeight * scale).toInt()),
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(bitmap)
        canvas.scale(scale, scale)
        val clip = Path().apply {
            addRoundRect(
                RectF(0f, 0f, cssWidth, cssHeight),
                spec.cornerRadius,
                spec.cornerRadius,
                Path.Direction.CW
            )
        }
        canvas.clipPath(clip)
        val swatch = if (spec.dark) spec.preset.dark else spec.preset.light
        drawBackground(canvas, spec, swatch, cssWidth, cssHeight, scale)
        drawWeave(canvas, spec, cssWidth, cssHeight, scale)
        spec.stitch?.let { drawStitches(canvas, spec, it, cssWidth, cssHeight, scale) }
        return bitmap
    }

    /** Element background: base, `sk` and `lm` tiles in soft light, then shade and highlight gradients. */
    @Suppress("MagicNumber", "LongParameterList")
    private fun drawBackground(
        canvas: Canvas,
        spec: ClothSpec,
        swatch: Swatch,
        w: Float,
        h: Float,
        scale: Float
    ) {
        Timber.v("background %s", spec.preset.key)
        canvas.drawColor(swatch.base)
        tiles.tile("sk")?.let { tile ->
            val tileW = spec.weave * 366f
            drawTile(canvas, tile, tileW, tileW / 2, w, h, scale, BlendMode.SOFT_LIGHT, 1f)
        }
        tiles.tile("lm")?.let { tile ->
            drawTile(canvas, tile, 700f, 700f, w, h, scale, BlendMode.SOFT_LIGHT, 1f)
        }
        // CSS lists the highlight first (topmost), so the shade is drawn before it.
        val shade = Color.argb(0.17f, 0f, 0f, 0f)
        val light = Color.argb(0.34f, 1f, 1f, 1f)
        drawRadial(canvas, RectF(0.9f * w, 1.15f * h, 1.1f * w, 0.9f * h), shade, 0.6f, w, h)
        drawRadial(canvas, RectF(0.22f * w, 0f, 1.3f * w, 0.8f * h), light, 0.58f, w, h)
    }

    /** `.w::before` (overlay, opacity tx) and `.w::after` (multiply, contrast 1.1, brightness 1.8, opacity tx*0.24). */
    @Suppress("MagicNumber")
    private fun drawWeave(canvas: Canvas, spec: ClothSpec, w: Float, h: Float, scale: Float) {
        val tile = tiles.tile(spec.preset.weaveTile) ?: return
        val tx = spec.texture * if (spec.dark) 1.25f else 1f
        val tileW = spec.weave * 366f
        val tileH = tileW * tile.height / tile.width
        Timber.v("weave %s tx=%.2f tile=%.1f", spec.preset.weaveTile, tx, tileW)
        drawTile(canvas, tile, tileW, tileH, w, h, scale, BlendMode.OVERLAY, min(1f, tx))
        val c = 1.1f
        val b = 1.8f
        val offset = (0.5f - 0.5f * c) * b * 255f
        val filter = ColorMatrixColorFilter(
            ColorMatrix(
                floatArrayOf(
                    c * b, 0f, 0f, 0f, offset,
                    0f, c * b, 0f, 0f, offset,
                    0f, 0f, c * b, 0f, offset,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        drawTile(
            canvas, tile, tileW, tileH, w, h, scale, BlendMode.MULTIPLY,
            min(
                1f,
                tx * 0.24f
            ),
            filter
        )
    }

    @Suppress("LongParameterList")
    private fun drawTile(
        canvas: Canvas,
        tile: Bitmap,
        tileW: Float,
        tileH: Float,
        w: Float,
        h: Float,
        scale: Float,
        mode: BlendMode,
        opacity: Float,
        filter: ColorMatrixColorFilter? = null
    ) {
        Timber.v("tile layer %s %.2f", mode, opacity)
        // The canvas is already scaled by `scale`; the shader maps tile pixels to CSS px.
        val shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
            setLocalMatrix(Matrix().apply { setScale(tileW / tile.width, tileH / tile.height) })
        }
        val paint = Paint(antiAlias).apply {
            this.shader = shader
            blendMode = mode
            alpha = (opacity * 255).toInt()
            colorFilter = filter
        }
        Timber.v("tile density %.2f", scale)
        canvas.drawRect(0f, 0f, w, h, paint)
    }

    /**
     * CSS `radial-gradient(rx ry at cx cy, color, transparent stop)` as a scaled unit gradient.
     * [ellipse] holds centre (left, top) and radii (right, bottom).
     */
    @Suppress("LongParameterList")
    private fun drawRadial(
        canvas: Canvas,
        ellipse: RectF,
        color: Int,
        stop: Float,
        w: Float,
        h: Float
    ) {
        Timber.v("radial %s stop=%.2f", ColorMath.toHex(color), stop)
        val clear = color and 0x00FFFFFF
        val gradient = RadialGradient(
            0f,
            0f,
            1f,
            intArrayOf(color, clear),
            floatArrayOf(0f, stop),
            Shader.TileMode.CLAMP
        )
        gradient.setLocalMatrix(
            Matrix().apply {
                setScale(ellipse.right, ellipse.bottom)
                postTranslate(ellipse.left, ellipse.top)
            }
        )
        canvas.drawRect(0f, 0f, w, h, Paint(antiAlias).apply { shader = gradient })
    }

    @Suppress("LongParameterList", "MagicNumber")
    private fun drawStitches(
        canvas: Canvas,
        spec: ClothSpec,
        style: StitchStyle,
        w: Float,
        h: Float,
        scale: Float
    ) {
        val layout = StitchGeometry.layout(
            w.toDouble(),
            h.toDouble(),
            spec.cornerRadius.toDouble(),
            style
        )
        val p = layout.params
        val th = p.thickness.toFloat()
        val thread = spec.preset.threadColor(spec.dark)
        Timber.v("stitches %s thread=%s", style, ColorMath.toHex(thread))
        // 1. Per-row channel (`ch`).
        layout.rows.forEach { row ->
            val stroke = Paint(antiAlias).apply {
                this.style = Paint.Style.STROKE
                strokeWidth = th * 2.4f
                color = Color.argb(0.07f, 0f, 0f, 0f)
            }
            canvas.drawRoundRect(rowRect(row), row.radius.toFloat(), row.radius.toFloat(), stroke)
        }
        if (style == StitchStyle.BLANKET) drawBlanketEdge(canvas, layout, th, thread, scale)
        val segments = layout.rows.flatMap { it.segments }
        // 2. Cast shadows (blurred), 3. holes, 4. threads.
        val shadow = Paint(antiAlias).apply {
            color = Color.argb(0.5f, 0f, 0f, 0f)
            maskFilter = BlurMaskFilter(blurRadius(0.9f, scale), BlurMaskFilter.Blur.NORMAL)
        }
        segments.forEach { s ->
            withThread(canvas, s.x0 + 0.7 + s.jitterX, s.y0 + 1.6 + s.jitterY, s.angle, false) {
                val len = max(s.length.toFloat(), 3f)
                canvas.drawRoundRect(RectF(0f, -th / 2, len, th / 2), th / 2, th / 2, shadow)
            }
        }
        val holePaint = Paint(antiAlias).apply {
            shader = RadialGradient(
                0f,
                0f,
                1f,
                intArrayOf(
                    Color.argb(0.9f, 0f, 0f, 0f),
                    Color.argb(0.5f, 0f, 0f, 0f),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val sc = th / 3f
        segments.forEach { s ->
            listOf(s.x0 to s.y0, s.x1 to s.y1).forEach { (x, y) ->
                withThread(canvas, x + s.jitterX, y + s.jitterY, s.angle, false) {
                    canvas.scale(sc * 2.7f, sc * 1.9f)
                    canvas.drawCircle(0f, 0f, 1f, holePaint)
                }
            }
        }
        segments.forEach { s ->
            withThread(canvas, s.x0 + s.jitterX, s.y0 + s.jitterY, s.angle, s.flip) {
                drawThread(canvas, max(s.length.toFloat(), 3f), th, p.twisted, thread)
            }
        }
    }

    @Suppress("MagicNumber")
    private fun drawBlanketEdge(
        canvas: Canvas,
        layout: StitchLayout,
        th: Float,
        thread: Int,
        scale: Float
    ) {
        Timber.v("blanket edge")
        val row = layout.rows.firstOrNull() ?: return
        val rect = rowRect(row)
        val r = row.radius.toFloat()
        fun stroke(width: Float, color: Int, dx: Float, dy: Float, blur: Boolean) {
            val paint = Paint(antiAlias).apply {
                style = Paint.Style.STROKE
                strokeWidth = width
                this.color = color
                if (blur) {
                    maskFilter =
                        BlurMaskFilter(blurRadius(0.9f, scale), BlurMaskFilter.Blur.NORMAL)
                }
            }
            canvas.save()
            canvas.translate(dx, dy)
            canvas.drawRoundRect(rect, r, r, paint)
            canvas.restore()
        }
        stroke(th * 1.2f, Color.argb(0.4f, 0f, 0f, 0f), 0.5f, 1.2f, blur = true)
        stroke(th * 1.1f, thread, 0f, 0f, blur = false)
        stroke(th * 0.5f, Color.argb(0.3f, 0f, 0f, 0f), 0.2f, 0.45f, blur = false)
        stroke(th * 0.35f, Color.argb(0.38f, 1f, 1f, 1f), -0.25f, -0.4f, blur = false)
    }

    /** Prototype `thr`: pill body, twist stripes, cylinder shading, darkened ends. */
    @Suppress("MagicNumber")
    private fun drawThread(canvas: Canvas, len: Float, th: Float, twisted: Boolean, color: Int) {
        val h = th / 2
        val body = RectF(0f, -h, len, h)
        canvas.drawRoundRect(body, h, h, Paint(antiAlias).apply { this.color = color })
        if (twisted) {
            canvas.drawRoundRect(
                body,
                h,
                h,
                Paint(antiAlias).apply {
                    shader =
                        twistShader(th > 2.6f)
                }
            )
        }
        val cylinder = LinearGradient(
            0f,
            -h,
            0f,
            h,
            intArrayOf(
                Color.argb(0.5f, 0f, 0f, 0f),
                Color.TRANSPARENT,
                Color.argb(0.62f, 1f, 1f, 1f),
                Color.argb(0f, 1f, 1f, 1f),
                Color.argb(0.55f, 0f, 0f, 0f)
            ),
            floatArrayOf(0f, 0.24f, 0.36f, 0.56f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(body, h, h, Paint(antiAlias).apply { shader = cylinder })
        val endShade = Color.argb(0.62f, 0f, 0f, 0f)
        val ends = LinearGradient(
            0f,
            0f,
            len,
            0f,
            intArrayOf(endShade, Color.TRANSPARENT, Color.TRANSPARENT, endShade),
            floatArrayOf(0f, 0.13f, 0.87f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(body, h, h, Paint(antiAlias).apply { shader = ends })
    }

    /** SVG patterns `twL` / `twS`: dark and light stripes, rotated 62 degrees. */
    @Suppress("MagicNumber")
    private fun twistShader(large: Boolean): Shader {
        val period = if (large) 3.3f else 2.4f
        val dark = if (large) 1.2f else 0.9f
        val light = if (large) 0.6f else 0.45f
        val res = 10f
        val bmp = Bitmap.createBitmap((period * res).toInt(), 1, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawRect(0f, 0f, dark * res, 1f, Paint().apply { color = Color.argb(0.42f, 0f, 0f, 0f) })
        c.drawRect(
            dark * res,
            0f,
            (dark + light) * res,
            1f,
            Paint().apply {
                color =
                    Color.argb(0.22f, 1f, 1f, 1f)
            }
        )
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
            setLocalMatrix(
                Matrix().apply {
                    setScale(1f / res, 1f)
                    postRotate(62f)
                }
            )
        }
    }

    @Suppress("LongParameterList")
    private inline fun withThread(
        canvas: Canvas,
        x: Double,
        y: Double,
        angle: Double,
        flip: Boolean,
        draw: () -> Unit
    ) {
        canvas.save()
        canvas.translate(x.toFloat(), y.toFloat())
        canvas.rotate(Math.toDegrees(angle).toFloat())
        if (flip) canvas.scale(1f, -1f)
        draw()
        canvas.restore()
    }

    private fun rowRect(row: StitchRow): RectF {
        val i = row.inset.toFloat()
        return RectF(i, i, i + row.width.toFloat(), i + row.height.toFloat())
    }

    /** SVG `feGaussianBlur stdDeviation` (CSS px) to an Android blur radius in pixels. */
    @Suppress("MagicNumber")
    private fun blurRadius(sigmaCss: Float, scale: Float): Float =
        max(0.5f, (sigmaCss * scale - 0.5f) / 0.57735f) / scale
}
