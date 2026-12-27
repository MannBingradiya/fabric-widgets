package com.widgets.widgetsapp.core.fabric.color

import timber.log.Timber

/** What a colour is used for, with its guard minimum (02 §6; audit thresholds 4.5 / 4.5 / 3.0). */
@Suppress("MagicNumber") // The guard minimums are the spec values themselves.
enum class ContrastRole(val minimum: Double) {
    PRIMARY_TEXT(5.0),
    SECONDARY_TEXT(4.7),
    ACCENT_GRAPHIC(3.2)
}

/** Guard outcome: the colour to use, its contrast, and whether the minimum was reached. */
data class GuardResult(
    val color: Int,
    val ratio: Double,
    val adjusted: Boolean,
    val reached: Boolean
)

/**
 * `ensureContrast` (02 §6 steps 2 and 3): if [color] is under the role's minimum against
 * [background], move its OKLCH lightness only (hue and chroma kept, gamut clipped) toward black
 * or white, whichever reaches the minimum with the smaller change. When lightness alone cannot
 * reach it (#143: a tinted ink tops out just under the minimum on light dark-mode cloth), the
 * chroma goes too and the neutral grey of the same lightness is moved instead.
 */
object ContrastGuard {
    private const val STEPS = 24

    /** True if some lightness of [color] reaches [role]'s minimum on [background]. No logging. */
    fun canReach(color: Int, background: Int, role: ContrastRole): Boolean =
        listOf(color, neutral(color)).any { c ->
            listOf(0.0, 1.0).any {
                ColorMath.contrast(ColorMath.withLightness(c, it), background) >= role.minimum
            }
        }

    fun ensure(color: Int, background: Int, role: ContrastRole): GuardResult {
        val ratio = ColorMath.contrast(color, background)
        if (ratio >=
            role.minimum
        ) {
            return GuardResult(color, ratio, adjusted = false, reached = true)
        }
        val start = ColorMath.toOklch(color).l
        val best = closest(color, background, role.minimum, start)
            ?: closest(neutral(color), background, role.minimum, start)
        val result = if (best != null) {
            val c = best.first
            GuardResult(c, ColorMath.contrast(c, background), adjusted = true, reached = true)
        } else {
            val extremes = listOf(0.0, 1.0).map { ColorMath.withLightness(color, it) }
            val c = extremes.maxBy { ColorMath.contrast(it, background) }
            GuardResult(c, ColorMath.contrast(c, background), adjusted = true, reached = false)
        }
        if (!result.reached) {
            Timber.w(
                IllegalStateException("contrast ${result.ratio} < ${role.minimum}"),
                "guard cannot reach %s for %s on %s",
                role,
                ColorMath.toHex(color),
                ColorMath.toHex(background)
            )
        } else {
            Timber.d(
                "guard %s: %s -> %s (%.2f)",
                role,
                ColorMath.toHex(color),
                ColorMath.toHex(result.color),
                result.ratio
            )
        }
        return result
    }

    /** The smaller of the moves toward black and toward white that reach [minimum]; or null. */
    private fun closest(color: Int, background: Int, minimum: Double, start: Double) =
        listOf(0.0, 1.0).mapNotNull { end -> search(color, background, minimum, start, end) }
            .minByOrNull { it.second }

    /** [color] with its chroma dropped: the grey of the same OKLCH lightness. */
    private fun neutral(color: Int): Int =
        ColorMath.fromOklch(ColorMath.toOklch(color).copy(c = 0.0))

    /** Smallest lightness move from [start] toward [end] reaching [minimum]; null if none. */
    private fun search(
        color: Int,
        background: Int,
        minimum: Double,
        start: Double,
        end: Double
    ): Pair<Int, Double>? {
        val atEnd = ColorMath.withLightness(color, end)
        if (ColorMath.contrast(atEnd, background) < minimum) return null
        var lo = 0.0
        var hi = 1.0
        repeat(STEPS) {
            val mid = (lo + hi) / 2
            val c = ColorMath.withLightness(color, start + (end - start) * mid)
            if (ColorMath.contrast(c, background) >= minimum) hi = mid else lo = mid
        }
        val l = start + (end - start) * hi
        return ColorMath.withLightness(color, l) to kotlin.math.abs(l - start)
    }
}
