@file:Suppress("MagicNumber") // prototype container units, named in the KDoc

package com.widgets.widgetsapp.widgets.shortcut

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.text.TextPaint
import android.text.TextUtils
import com.widgets.widgetsapp.widgets.render.PatchPixels
import kotlin.math.min
import kotlin.math.roundToInt

/** Colours of the shortcut face. */
data class ShortcutInk(val ink: Int, val accent: Int)

/** What the tile shows: an app's icon, or the placeholder (no app chosen, or app missing). */
sealed interface ShortcutTile {
    val label: String

    data class Icon(override val label: String, val icon: Drawable) : ShortcutTile

    data class Placeholder(override val label: String, val missing: Boolean) : ShortcutTile
}

/**
 * The `app_shortcut` face from prototype `R.app`, style "round", baked as one bitmap the size of
 * the patch: the icon at min(70% of height, 56% of width) in a square with 28% corners, then 0.25 em
 * below it the label in bold at min(13.5% of height, 9% of width), in the guarded ink, shortened
 * with an ellipsis to the patch width.
 */
object AppShortcutPainter {
    private const val CORNER = 0.28f
    private const val PLACEHOLDER_ALPHA = 41 // 0.16 of 255
    private const val MISSING_ALPHA = 110 // the glyph dimmed for a missing app
    private const val RGB = 0xFFFFFF
    private const val OPAQUE = -0x1000000

    /** Side of the icon square in px. */
    fun iconSide(patch: PatchPixels): Float = min(0.70f * patch.height, 0.56f * patch.width)

    fun labelSize(patch: PatchPixels): Float = min(0.135f * patch.height, 0.09f * patch.width)

    fun paint(patch: PatchPixels, sans: Typeface, tile: ShortcutTile, ink: ShortcutInk): Bitmap {
        val bitmap = Bitmap.createBitmap(patch.width, patch.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap).apply { density = Bitmap.DENSITY_NONE }
        val side = iconSide(patch)
        val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = sans
            textSize = labelSize(patch)
            color = ink.ink or OPAQUE
            textAlign = Paint.Align.CENTER
            fontVariationSettings = "'wght' 700"
        }
        val m = text.fontMetrics
        val gap = 0.25f * patch.em
        val total = side + gap + (m.descent - m.ascent)
        val left = (patch.width - side) / 2f
        val top = (patch.height - total) / 2f
        val square = RectF(left, top, left + side, top + side)
        when (tile) {
            is ShortcutTile.Icon -> drawIcon(canvas, tile.icon, square)
            is ShortcutTile.Placeholder -> drawPlaceholder(canvas, square, ink, tile.missing)
        }
        val label = TextUtils.ellipsize(
            tile.label,
            text,
            patch.width * 0.94f,
            TextUtils.TruncateAt.END
        ).toString()
        canvas.drawText(label, patch.width / 2f, square.bottom + gap - m.ascent, text)
        return bitmap
    }

    /**
     * Adaptive icons: both layers (a third larger than the visible part on every side) clipped to
     * the rounded square. Other icons are drawn as they are, in the square.
     */
    private fun drawIcon(canvas: Canvas, icon: Drawable, square: RectF) {
        val bounds = Rect()
        if (icon is AdaptiveIconDrawable) {
            val extra = square.width() * 0.25f
            RectF(square).apply { inset(-extra, -extra) }.round(bounds)
            canvas.save()
            canvas.clipPath(rounded(square))
            listOfNotNull(icon.background, icon.foreground).forEach {
                it.bounds = bounds
                it.draw(canvas)
            }
            canvas.restore()
        } else {
            square.round(bounds)
            icon.bounds = bounds
            icon.draw(canvas)
        }
    }

    /** A rounded square in ink at 16% with a 2x2 grid of accent squares (dimmed when missing). */
    private fun drawPlaceholder(canvas: Canvas, square: RectF, ink: ShortcutInk, missing: Boolean) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = (PLACEHOLDER_ALPHA shl 24) or (ink.ink and RGB)
        }
        canvas.drawPath(rounded(square), fill)
        val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink.accent or OPAQUE
            if (missing) alpha = MISSING_ALPHA
        }
        val cell = square.width() * 0.18f
        val gap = square.width() * 0.08f
        val start = square.centerX() - cell - gap / 2f
        val top = square.centerY() - cell - gap / 2f
        for (row in 0..1) {
            for (col in 0..1) {
                val x = start + col * (cell + gap)
                val y = top + row * (cell + gap)
                val r = (cell * 0.3f).roundToInt().toFloat()
                canvas.drawRoundRect(RectF(x, y, x + cell, y + cell), r, r, glyph)
            }
        }
    }

    private fun rounded(square: RectF): Path {
        val r = square.width() * CORNER
        return Path().apply { addRoundRect(square, r, r, Path.Direction.CW) }
    }
}
