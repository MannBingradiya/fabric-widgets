// Numbers are the prototype's constants, copied as they are so the port can be checked line by line.
@file:Suppress("MagicNumber")

package com.widgets.widgetsapp.spike.bake

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import timber.log.Timber

/** Stitch styles of the prototype (`stitchSVG`: run, top, blanket). */
enum class StitchStyle { RUN, TOP, BLANKET }

/** Size-dependent stitch dimensions, in CSS px (dp). */
data class StitchParams(
    val thickness: Double,
    val length: Double,
    val gap: Double,
    val twisted: Boolean,
    val baseInset: Double,
    val rowGap: Double,
    val rows: List<Int>
)

/** One stitch: start, end, angle and display length, in widget coordinates (CSS px). */
data class StitchSegment(
    val x0: Double,
    val y0: Double,
    val x1: Double,
    val y1: Double,
    val angle: Double,
    val length: Double,
    val flip: Boolean,
    val jitterX: Double,
    val jitterY: Double
)

/** One stitch row: its inset rounded rectangle and its stitches. */
data class StitchRow(
    val inset: Double,
    val width: Double,
    val height: Double,
    val radius: Double,
    val count: Int,
    val step: Double,
    val segments: List<StitchSegment>
)

data class StitchLayout(val style: StitchStyle, val params: StitchParams, val rows: List<StitchRow>)

/**
 * Pure-Kotlin port of the prototype stitch geometry (`rrAt`, `rnd`, `stitchSVG` loop) from
 * docs/knowledge/Prototype. Spike S6 only; the real engine is E1 in v0.5.
 */
object StitchGeometry {
    private const val SMALL_SIDE = 90.0
    private const val TWO_ROW_SIDE = 56.0
    private const val MIN_ROW_SIDE = 12.0
    private const val MIN_STITCHES = 8

    /** Prototype hash noise in [0, 1). */
    fun rnd(i: Double): Double {
        val x = sin(i * 127.1 + 311.7) * 43758.5453
        return x - floor(x)
    }

    /** JS `Math.round`: halves round up. */
    fun jsRound(x: Double): Double = floor(x + 0.5)

    /**
     * Point at arc length [s] along a rounded rectangle [w] x [h] with corner radius [r],
     * clockwise from the top edge.
     */
    @Suppress("ReturnCount")
    fun rrAt(w: Double, h: Double, r: Double, s: Double): Pair<Double, Double> {
        val a = w - 2 * r
        val b = h - 2 * r
        val q = PI * r / 2
        var t = s
        if (t < a) return (r + t) to 0.0
        t -= a
        if (t < q) return (w - r + r * sin(t / r)) to (r - r * cos(t / r))
        t -= q
        if (t < b) return w to (r + t)
        t -= b
        if (t < q) return (w - r + r * cos(t / r)) to (h - r + r * sin(t / r))
        t -= q
        if (t < a) return (w - r - t) to h
        t -= a
        if (t < q) return (r - r * sin(t / r)) to (h - r + r * cos(t / r))
        t -= q
        if (t < b) return 0.0 to (h - r - t)
        t -= b
        return (r - r * cos(t / r)) to (r - r * sin(t / r))
    }

    fun params(style: StitchStyle, width: Double, height: Double): StitchParams {
        Timber.v("params %s %.1fx%.1f", style, width, height)
        val small = min(width, height) < SMALL_SIDE
        // thickness, length, gap, base inset (small / large)
        val (dims, inset) = when (style) {
            StitchStyle.TOP -> pick(small, listOf(1.7, 4.6, 1.4), listOf(2.2, 6.2, 1.8)) to
                pick(small, 5.0, 7.0)
            StitchStyle.BLANKET -> pick(small, listOf(1.8, 6.0, 4.2), listOf(2.4, 9.0, 6.2)) to 3.5
            StitchStyle.RUN -> pick(small, listOf(2.4, 8.0, 4.8), listOf(3.4, 12.0, 7.2)) to
                pick(small, 6.0, 8.0)
        }
        val top = style == StitchStyle.TOP
        return StitchParams(
            thickness = dims[0],
            length = dims[1],
            gap = dims[2],
            twisted = !top,
            baseInset = inset,
            rowGap = pick(small, 3.4, 4.6),
            rows = if (top && min(width, height) >= TWO_ROW_SIDE) listOf(0, 1) else listOf(0)
        )
    }

    fun layout(
        width: Double,
        height: Double,
        cornerRadius: Double,
        style: StitchStyle
    ): StitchLayout {
        Timber.v("layout %.1fx%.1f r=%.1f %s", width, height, cornerRadius, style)
        val p = params(style, width, height)
        val rows = p.rows.mapNotNull { rw -> row(rw, p, width, height, cornerRadius, style) }
        Timber.d("layout %s: %d rows, %d stitches", style, rows.size, rows.sumOf { it.count })
        return StitchLayout(style, p, rows)
    }

    @Suppress("LongParameterList")
    private fun row(
        rw: Int,
        p: StitchParams,
        width: Double,
        height: Double,
        rad: Double,
        style: StitchStyle
    ): StitchRow? {
        val ins = p.baseInset + rw * p.rowGap
        val w = width - 2 * ins
        val h = height - 2 * ins
        if (w < MIN_ROW_SIDE || h < MIN_ROW_SIDE) {
            Timber.d("row %d skipped: inner %.1fx%.1f too small", rw, w, h)
            return null
        }
        val r = max(2.0, min(rad - ins, min(w, h) / 2))
        val perimeter = 2 * (w - 2 * r) + 2 * (h - 2 * r) + 2 * PI * r
        val n = max(MIN_STITCHES, jsRound(perimeter / (p.length + p.gap)).toInt())
        val step = perimeter / n
        val segments = (0 until n).map { i -> segment(i, rw, step, ins, w, h, r, p, style) }
        return StitchRow(ins, w, h, r, n, step, segments)
    }

    @Suppress("LongParameterList")
    private fun segment(
        i: Int,
        rw: Int,
        step: Double,
        ins: Double,
        w: Double,
        h: Double,
        r: Double,
        p: StitchParams,
        style: StitchStyle
    ): StitchSegment {
        val j = rnd((i + rw * 91).toDouble())
        val hand = style == StitchStyle.RUN
        val s0 = i * step + step * 0.1 + if (hand) (j - 0.5) * step * 0.14 else 0.0
        val lj = if (hand) p.length * (0.9 + 0.2 * rnd((i * 3 + 1).toDouble())) else p.length
        val p0 = rrAt(w, h, r, s0)
        val p1 = rrAt(w, h, r, s0 + lj)
        val x0 = p0.first + ins
        val y0 = p0.second + ins
        var x1 = p1.first + ins
        var y1 = p1.second + ins
        if (style == StitchStyle.BLANKET) {
            val dx = x1 - x0
            val dy = y1 - y0
            val d = hypot(dx, dy).takeIf { it != 0.0 } ?: 1.0
            x1 = x0 - dy / d * p.length
            y1 = y0 + dx / d * p.length
        }
        val angle = atan2(y1 - y0, x1 - x0)
        return StitchSegment(
            x0 = x0,
            y0 = y0,
            x1 = x1,
            y1 = y1,
            angle = angle,
            length = jsRound(hypot(x1 - x0, y1 - y0) * 2) / 2,
            // Light from (-0.45, -0.89): flip threads whose lit side would face away.
            flip = sin(angle) * -0.45 + -cos(angle) * -0.89 < 0,
            jitterX = if (hand) (j - 0.5) * 0.5 else 0.0,
            jitterY = if (hand) (rnd((i + 7).toDouble()) - 0.5) * 0.5 else 0.0
        )
    }

    private fun <T> pick(small: Boolean, smallValue: T, largeValue: T): T =
        if (small) smallValue else largeValue
}
