// Numbers are the prototype's constants, copied as they are so the port can be checked line by line.
@file:Suppress("MagicNumber")

package com.widgets.widgetsapp.core.fabric.engine

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Size-dependent stitch dimensions, in dp. */
data class StitchParams(
    val thickness: Double,
    val length: Double,
    val gap: Double,
    val twisted: Boolean,
    val baseInset: Double,
    val rowGap: Double,
    val rows: List<Int>
)

/** One stitch in patch coordinates (dp). [length] is quantised to 0.5 dp (glyph cache key). */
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

/** One stitch row: its inset outline and its stitches. */
data class StitchRow(
    val inset: Double,
    val width: Double,
    val height: Double,
    val topRadius: Double,
    val bottomRadius: Double,
    val count: Int,
    val step: Double,
    val segments: List<StitchSegment>
)

data class StitchLayout(val style: StitchStyle, val params: StitchParams, val rows: List<StitchRow>)

/**
 * Port of the prototype stitch geometry (`rrAt`, `rnd`, `stitchSVG` loop) from
 * docs/knowledge/Prototype, checked against the prototype in spike S6. Extended to different
 * top and bottom radii for the arch shape; with equal radii it is the prototype's `rrAt`.
 * Pure Kotlin; called once per bake, so it logs nothing (the bake logs).
 */
object StitchGeometry {
    private const val SMALL_SIDE = 90.0
    private const val TWO_ROW_SIDE = 56.0
    private const val MIN_ROW_SIDE = 12.0
    private const val MIN_STITCHES = 8
    private const val MIN_RADIUS = 2.0

    /** Prototype hash noise in [0, 1). */
    fun rnd(i: Double): Double {
        val x = sin(i * 127.1 + 311.7) * 43758.5453
        return x - floor(x)
    }

    /** JS `Math.round`: halves round up. */
    fun jsRound(x: Double): Double = floor(x + 0.5)

    /** Prototype `rrAt`: point at arc length [s] on a rounded rectangle, clockwise from the top. */
    fun rrAt(w: Double, h: Double, r: Double, s: Double): Pair<Double, Double> =
        outlineAt(w, h, r, r, s)

    /** [rrAt] with top corners of radius [rt] and bottom corners of radius [rb]. */
    @Suppress("ReturnCount")
    fun outlineAt(w: Double, h: Double, rt: Double, rb: Double, s: Double): Pair<Double, Double> {
        val top = w - 2 * rt
        val bottom = w - 2 * rb
        val side = h - rt - rb
        val qt = PI * rt / 2
        val qb = PI * rb / 2
        var t = s
        if (t < top) return (rt + t) to 0.0
        t -= top
        if (t < qt) return (w - rt + rt * sin(t / rt)) to (rt - rt * cos(t / rt))
        t -= qt
        if (t < side) return w to (rt + t)
        t -= side
        if (t < qb) return (w - rb + rb * cos(t / rb)) to (h - rb + rb * sin(t / rb))
        t -= qb
        if (t < bottom) return (w - rb - t) to h
        t -= bottom
        if (t < qb) return (rb - rb * sin(t / rb)) to (h - rb + rb * cos(t / rb))
        t -= qb
        if (t < side) return 0.0 to (h - rb - t)
        t -= side
        return (rt - rt * cos(t / rt)) to (rt - rt * sin(t / rt))
    }

    fun perimeter(w: Double, h: Double, rt: Double, rb: Double): Double =
        (w - 2 * rt) + (w - 2 * rb) + 2 * (h - rt - rb) + PI * rt + PI * rb

    fun params(style: StitchStyle, width: Double, height: Double): StitchParams {
        require(style != StitchStyle.NONE) { "style None has no stitches" }
        val small = min(width, height) < SMALL_SIDE
        // thickness, length, gap, base inset (small / large)
        val (dims, inset) = when (style) {
            StitchStyle.TOPSTITCH -> pick(small, listOf(1.7, 4.6, 1.4), listOf(2.2, 6.2, 1.8)) to
                pick(small, 5.0, 7.0)
            StitchStyle.BLANKET -> pick(small, listOf(1.8, 6.0, 4.2), listOf(2.4, 9.0, 6.2)) to 3.5
            else -> pick(small, listOf(2.4, 8.0, 4.8), listOf(3.4, 12.0, 7.2)) to
                pick(small, 6.0, 8.0)
        }
        val top = style == StitchStyle.TOPSTITCH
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

    /** Layout for a patch [width] x [height] dp; with one radius for every corner. */
    fun layout(
        width: Double,
        height: Double,
        cornerRadius: Double,
        style: StitchStyle
    ): StitchLayout = layout(width, height, cornerRadius, cornerRadius, style)

    fun layout(
        width: Double,
        height: Double,
        topRadius: Double,
        bottomRadius: Double,
        style: StitchStyle
    ): StitchLayout {
        val p = params(style, width, height)
        val rows = p.rows.mapNotNull { rw ->
            row(rw, p, Outline(width, height, topRadius, bottomRadius), style)
        }
        return StitchLayout(style, p, rows)
    }

    private data class Outline(val w: Double, val h: Double, val rt: Double, val rb: Double)

    private fun row(rw: Int, p: StitchParams, outer: Outline, style: StitchStyle): StitchRow? {
        val ins = p.baseInset + rw * p.rowGap
        val w = outer.w - 2 * ins
        val h = outer.h - 2 * ins
        if (w < MIN_ROW_SIDE || h < MIN_ROW_SIDE) return null
        val o = Outline(
            w,
            h,
            max(MIN_RADIUS, min(outer.rt - ins, min(w, h) / 2)),
            max(MIN_RADIUS, min(outer.rb - ins, min(w, h) / 2))
        )
        val n = max(MIN_STITCHES, jsRound(perimeter(w, h, o.rt, o.rb) / (p.length + p.gap)).toInt())
        val step = perimeter(w, h, o.rt, o.rb) / n
        val segments = (0 until n).map { i -> segment(i, rw, step, ins, o, p, style) }
        return StitchRow(ins, w, h, o.rt, o.rb, n, step, segments)
    }

    @Suppress("LongParameterList")
    private fun segment(
        i: Int,
        rw: Int,
        step: Double,
        ins: Double,
        o: Outline,
        p: StitchParams,
        style: StitchStyle
    ): StitchSegment {
        val j = rnd((i + rw * 91).toDouble())
        val hand = style == StitchStyle.RUNNING
        val s0 = i * step + step * 0.1 + if (hand) (j - 0.5) * step * 0.14 else 0.0
        val lj = if (hand) p.length * (0.9 + 0.2 * rnd((i * 3 + 1).toDouble())) else p.length
        val p0 = outlineAt(o.w, o.h, o.rt, o.rb, s0)
        val p1 = outlineAt(o.w, o.h, o.rt, o.rb, s0 + lj)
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
