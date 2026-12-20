// Thread constants are the prototype's `thr` / `stitchSVG` values, kept as written there.
@file:Suppress("MagicNumber")

package com.widgets.widgetsapp.core.fabric.engine

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.ceil
import kotlin.math.max

/**
 * Layer 9: stitches (02 §5), ported from the S6 spike. Thread bodies and their cast shadows are
 * drawn once per (kind, length, thickness, twist, colour, density) into a glyph cache; stitch
 * lengths are already quantised to 0.5 dp, so a row needs only a few glyphs.
 */
internal class StitchPainter(private val glyphs: GlyphCache = GlyphCache()) {
    fun draw(canvas: Canvas, patch: PatchRect, style: StitchStyle, thread: Int, density: Float) {
        val layout = StitchGeometry.layout(
            patch.width,
            patch.height,
            patch.topRadius,
            patch.bottomRadius,
            style
        )
        val p = layout.params
        val th = p.thickness.toFloat()
        canvas.save()
        canvas.translate(patch.left.toFloat(), patch.top.toFloat())
        layout.rows.forEach { row -> channel(canvas, row, th) }
        if (style == StitchStyle.BLANKET) blanketEdge(canvas, layout, th, thread, density)
        val segments = layout.rows.flatMap { it.segments }
        segments.forEach { s ->
            val len = max(s.length.toFloat(), 3f)
            val glyph = glyphs.get(GlyphKey(GlyphKind.SHADOW, len, th, false, 0, density)) {
                shadowGlyph(len, th, density)
            }
            place(canvas, s.x0 + 0.7 + s.jitterX, s.y0 + 1.6 + s.jitterY, s.angle, false) {
                drawGlyph(canvas, glyph, len, th, density)
            }
        }
        val holes = holePaint()
        val sc = th / 3f
        segments.forEach { s ->
            listOf(s.x0 to s.y0, s.x1 to s.y1).forEach { (x, y) ->
                place(canvas, x + s.jitterX, y + s.jitterY, s.angle, false) {
                    canvas.scale(sc * 2.7f, sc * 1.9f)
                    canvas.drawCircle(0f, 0f, 1f, holes)
                }
            }
        }
        segments.forEach { s ->
            val len = max(s.length.toFloat(), 3f)
            val glyph = glyphs.get(
                GlyphKey(GlyphKind.THREAD, len, th, p.twisted, thread, density)
            ) {
                threadGlyph(len, th, p.twisted, thread, density)
            }
            place(canvas, s.x0 + s.jitterX, s.y0 + s.jitterY, s.angle, s.flip) {
                drawGlyph(canvas, glyph, len, th, density)
            }
        }
        canvas.restore()
    }

    /** Per-row channel (`ch`): a faint pressed line under the stitches. */
    private fun channel(canvas: Canvas, row: StitchRow, th: Float) {
        val stroke = Paint(PAINT_FLAGS).apply {
            style = Paint.Style.STROKE
            strokeWidth = th * 2.4f
            color = Color.argb(0.07f, 0f, 0f, 0f)
        }
        canvas.drawPath(row.outline().toPath(), stroke)
    }

    private fun blanketEdge(
        canvas: Canvas,
        layout: StitchLayout,
        th: Float,
        thread: Int,
        density: Float
    ) {
        val row = layout.rows.firstOrNull() ?: return
        val path = row.outline().toPath()
        fun stroke(width: Float, color: Int, dx: Float, dy: Float, blur: Boolean) {
            val paint = Paint(PAINT_FLAGS).apply {
                style = Paint.Style.STROKE
                strokeWidth = width
                this.color = color
                if (blur) {
                    maskFilter =
                        BlurMaskFilter(blurRadius(0.9f, density), BlurMaskFilter.Blur.NORMAL)
                }
            }
            canvas.save()
            canvas.translate(dx, dy)
            canvas.drawPath(path, paint)
            canvas.restore()
        }
        stroke(th * 1.2f, Color.argb(0.4f, 0f, 0f, 0f), 0.5f, 1.2f, blur = true)
        stroke(th * 1.1f, thread, 0f, 0f, blur = false)
        stroke(th * 0.5f, Color.argb(0.3f, 0f, 0f, 0f), 0.2f, 0.45f, blur = false)
        stroke(th * 0.35f, Color.argb(0.38f, 1f, 1f, 1f), -0.25f, -0.4f, blur = false)
    }

    private fun holePaint() = Paint(PAINT_FLAGS).apply {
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

    /** Glyph bitmaps cover (-pad .. len + pad) x (-h - pad .. h + pad) dp in thread space. */
    private fun drawGlyph(canvas: Canvas, glyph: Bitmap, len: Float, th: Float, density: Float) {
        val pad = glyphPad(th, density)
        val h = th / 2
        canvas.drawBitmap(glyph, null, RectF(-pad, -h - pad, len + pad, h + pad), GLYPH_PAINT)
    }

    private fun glyphCanvas(len: Float, th: Float, density: Float): Pair<Bitmap, Canvas> {
        val pad = glyphPad(th, density)
        val w = ceil((len + 2 * pad) * density).toInt().coerceAtLeast(1)
        val h = ceil((th + 2 * pad) * density).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap).apply {
            scale(w / (len + 2 * pad), h / (th + 2 * pad))
            translate(pad, th / 2 + pad)
        }
        return bitmap to canvas
    }

    private fun shadowGlyph(len: Float, th: Float, density: Float): Bitmap {
        val (bitmap, canvas) = glyphCanvas(len, th, density)
        val paint = Paint(PAINT_FLAGS).apply {
            color = Color.argb(0.5f, 0f, 0f, 0f)
            maskFilter = BlurMaskFilter(blurRadius(0.9f, density), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawRoundRect(RectF(0f, -th / 2, len, th / 2), th / 2, th / 2, paint)
        return bitmap
    }

    /** Prototype `thr`: pill body, twist stripes, cylinder shading, darkened ends. */
    private fun threadGlyph(
        len: Float,
        th: Float,
        twisted: Boolean,
        color: Int,
        density: Float
    ): Bitmap {
        val (bitmap, canvas) = glyphCanvas(len, th, density)
        val h = th / 2
        val body = RectF(0f, -h, len, h)
        canvas.drawRoundRect(
            body,
            h,
            h,
            Paint(PAINT_FLAGS).apply {
                this.color =
                    color or (0xFF shl 24)
            }
        )
        if (twisted) {
            canvas.drawRoundRect(
                body,
                h,
                h,
                Paint(PAINT_FLAGS).apply {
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
        canvas.drawRoundRect(body, h, h, Paint(PAINT_FLAGS).apply { shader = cylinder })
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
        canvas.drawRoundRect(body, h, h, Paint(PAINT_FLAGS).apply { shader = ends })
        return bitmap
    }

    private inline fun place(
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

    private fun StitchRow.outline() =
        PatchRect(inset, inset, width, height, topRadius, bottomRadius)

    /** Room for the blur around a glyph, in dp. */
    private fun glyphPad(th: Float, density: Float): Float = th / 2 + 3 * blurRadius(0.9f, density)

    private companion object {
        val GLYPH_PAINT = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    }
}

internal enum class GlyphKind { THREAD, SHADOW }

internal data class GlyphKey(
    val kind: GlyphKind,
    val length: Float,
    val thickness: Float,
    val twisted: Boolean,
    val color: Int,
    val density: Float
)

/** Small LRU of glyph bitmaps, shared by bakes on different threads. */
internal class GlyphCache(private val maxEntries: Int = DEFAULT_ENTRIES) {
    private val map = object : LinkedHashMap<GlyphKey, Bitmap>(INITIAL, LOAD, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<GlyphKey, Bitmap>?) =
            size > maxEntries
    }

    @Synchronized
    fun get(key: GlyphKey, make: () -> Bitmap): Bitmap = map.getOrPut(key, make)

    @get:Synchronized
    val size: Int get() = map.size

    private companion object {
        const val DEFAULT_ENTRIES = 256
        const val INITIAL = 32
        const val LOAD = 0.75f
    }
}

/** SVG patterns `twL` / `twS`: dark and light stripes, ply twist 62 degrees. */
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
