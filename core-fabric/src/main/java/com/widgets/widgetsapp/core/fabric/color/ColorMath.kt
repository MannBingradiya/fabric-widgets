package com.widgets.widgetsapp.core.fabric.color

import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Opaque sRGB colour math on `0xRRGGBB` ints. Pure Kotlin, so it runs in JVM unit tests.
 * Hot path (called per guard step): no logging here (docs/logging.md §2).
 */
// Colour-space constants from WCAG 2.x and OKLab (Björn Ottosson); one small helper per
// conversion step, so the function count is over the default.
@Suppress("MagicNumber", "TooManyFunctions")
object ColorMath {
    fun parse(hex: String): Int {
        require(hex.length == 7 && hex[0] == '#') { "colour must be #rrggbb: $hex" }
        return hex.substring(1).toInt(16)
    }

    fun toHex(rgb: Int): String = "#%06x".format(rgb and 0xFFFFFF)

    fun red(rgb: Int) = rgb shr 16 and 0xFF
    fun green(rgb: Int) = rgb shr 8 and 0xFF
    fun blue(rgb: Int) = rgb and 0xFF

    fun rgb(r: Int, g: Int, b: Int): Int =
        (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

    /** Channel blend in gamma sRGB, rounded like the prototype's `mix(a, b, t)`. */
    fun mix(a: Int, b: Int, t: Double): Int = rgb(
        (red(a) + (red(b) - red(a)) * t).roundToInt(),
        (green(a) + (green(b) - green(a)) * t).roundToInt(),
        (blue(a) + (blue(b) - blue(a)) * t).roundToInt()
    )

    private fun linear(channel: Int): Double {
        val c = channel / 255.0
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private fun gamma(linear: Double): Int {
        val c = linear.coerceIn(0.0, 1.0)
        val v = if (c <= 0.0031308) c * 12.92 else 1.055 * c.pow(1 / 2.4) - 0.055
        return (v * 255).roundToInt()
    }

    /** WCAG 2.x relative luminance. */
    fun luminance(rgb: Int): Double =
        0.2126 * linear(red(rgb)) + 0.7152 * linear(green(rgb)) + 0.0722 * linear(blue(rgb))

    /** WCAG 2.x contrast ratio, 1.0 to 21.0. */
    fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    /** OKLCH: lightness 0..1, chroma, hue in radians. */
    data class Oklch(val l: Double, val c: Double, val h: Double)

    fun toOklch(rgb: Int): Oklch {
        val r = linear(red(rgb))
        val g = linear(green(rgb))
        val b = linear(blue(rgb))
        val l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
        val m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
        val s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
        val okL = 0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s
        val okA = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s
        val okB = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
        return Oklch(okL, sqrt(okA * okA + okB * okB), atan2(okB, okA))
    }

    /** Back to sRGB; out-of-gamut channels are clipped. */
    fun fromOklch(c: Oklch): Int {
        val a = c.c * cos(c.h)
        val b = c.c * sin(c.h)
        val l = (c.l + 0.3963377774 * a + 0.2158037573 * b).pow(3)
        val m = (c.l - 0.1055613458 * a - 0.0638541728 * b).pow(3)
        val s = (c.l - 0.0894841775 * a - 1.2914855480 * b).pow(3)
        return rgb(
            gamma(4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s),
            gamma(-1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s),
            gamma(-0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s)
        )
    }

    /** Same hue and chroma, new OKLCH lightness. */
    fun withLightness(rgb: Int, lightness: Double): Int =
        fromOklch(toOklch(rgb).copy(l = lightness.coerceIn(0.0, 1.0)))
}
