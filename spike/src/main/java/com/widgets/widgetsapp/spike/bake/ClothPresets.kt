// Channel shifts and blend weights follow the prototype's `hex` / `mix` helpers one to one.
@file:Suppress("MagicNumber")

package com.widgets.widgetsapp.spike.bake

import kotlin.math.roundToInt
import timber.log.Timber

enum class Material { LINEN, DENIM }

/** Base, ink and accent for one appearance, as opaque ARGB ints. */
data class Swatch(val base: Int, val ink: Int, val accent: Int)

/** One prototype preset (`LP` / `DP`): light and dark swatches plus its weave tile asset. */
data class ClothPreset(
    val key: String,
    val material: Material,
    val light: Swatch,
    val dark: Swatch
) {
    /** Prototype: linen uses `wts.<key>`; denim uses `dts.wash` for washed/ecru, else `dts.raw`. */
    val weaveTile: String
        get() = when {
            material == Material.LINEN -> "wts_$key"
            key == "washed" || key == "ecru" -> "dts_wash"
            else -> "dts_raw"
        }

    /** Prototype `--thr`: denim uses the accent; linen blends the accent 30 % toward the ink. */
    fun threadColor(dark: Boolean): Int {
        val s = if (dark) this.dark else light
        return if (material == Material.DENIM) s.accent else ColorMath.mix(s.accent, s.ink, 0.3)
    }
}

/** Prototype colour helpers (`hex`, `mix`), pure Kotlin. */
object ColorMath {
    private const val CHANNEL_MAX = 255
    private const val OPAQUE = 0xFF000000.toInt()

    fun parse(hex: String): Int {
        require(hex.length == 7 && hex[0] == '#') { "expected #rrggbb, got $hex" }
        return OPAQUE or hex.substring(1).toInt(16)
    }

    fun toHex(color: Int): String = "#%06x".format(color and 0xFFFFFF)

    /** Per-channel linear blend from [a] to [b] by [t], rounded like JS `Math.round`. */
    fun mix(a: Int, b: Int, t: Double): Int {
        Timber.v("mix %s %s %.2f", toHex(a), toHex(b), t)
        val shifts = intArrayOf(16, 8, 0)
        return shifts.fold(OPAQUE) { acc, sh ->
            val x = (a shr sh) and CHANNEL_MAX
            val y = (b shr sh) and CHANNEL_MAX
            acc or ((x + (y - x) * t + 0.5).toInt().coerceIn(0, CHANNEL_MAX) shl sh)
        }
    }

    fun alpha(color: Int, opacity: Double): Int =
        ((opacity * CHANNEL_MAX).roundToInt().coerceIn(0, CHANNEL_MAX) shl 24) or
            (color and 0xFFFFFF)
}

/** Prototype presets used by spikes S2 and S6 (values copied from `LP` / `DP`). */
object ClothPresets {
    private fun p(key: String, m: Material, l: List<String>) = ClothPreset(
        key = key,
        material = m,
        light = Swatch(ColorMath.parse(l[0]), ColorMath.parse(l[1]), ColorMath.parse(l[2])),
        dark = Swatch(ColorMath.parse(l[3]), ColorMath.parse(l[4]), ColorMath.parse(l[5]))
    )

    val IVORY =
        p(
            "ivory",
            Material.LINEN,
            listOf("#f1e9d8", "#2e2b27", "#c8a96a", "#4d4a43", "#efe8d8", "#d2b57a")
        )
    val CHARCOAL =
        p(
            "char",
            Material.LINEN,
            listOf("#4b4b4a", "#f1ede4", "#bdb7aa", "#2d2d2d", "#ece8df", "#a9a399")
        )
    val INDIGO =
        p(
            "indigo",
            Material.DENIM,
            listOf("#2d4c78", "#f1e8d0", "#d6b36a", "#1b2f4f", "#eadfc4", "#d6b36a")
        )

    /** The S6 comparison set: 2 linen + 1 denim. */
    val SPIKE_SET = listOf(IVORY, CHARCOAL, INDIGO)
}
