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
 * or white, whichever reaches the minimum with the smaller change.
 */
object ContrastGuard {
    private const val STEPS = 24

    /** True if some lightness of [color] reaches [role]'s minimum on [background]. No logging. */
    fun canReach(color: Int, background: Int, role: ContrastRole): Boolean = listOf(0.0, 1.0).any {
        ColorMath.contrast(ColorMath.withLightness(color, it), background) >= role.minimum
    }

    fun ensure(color: Int, background: Int, role: ContrastRole): GuardResult {
        val ratio = ColorMath.contrast(color, background)
        if (ratio >=
            role.minimum
        ) {
            return GuardResult(color, ratio, adjusted = false, reached = true)
        }
        val start = ColorMath.toOklch(color).l
        val candidates = listOf(0.0, 1.0).mapNotNull { end ->
            search(color, background, role.minimum, start, end)
        }
        val best = candidates.minByOrNull { it.second }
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
