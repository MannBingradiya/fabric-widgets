// Numbers are the prototype's constants (`R.an`: `D[a]` dials and `HS[a]` hands), copied as they
// are so the port can be checked line by line.
@file:Suppress("MagicNumber")

package com.widgets.widgetsapp.widgets.clock

import timber.log.Timber

/** A full circle on the dial: [radius] and stroke [width] in clock box units. */
data class Ring(val radius: Double, val width: Double)

/**
 * A dial numeral centred on [angleDeg] at [radius], [size] units high. As in the prototype SVG
 * (`text-anchor="middle"`), x is the centre and the baseline sits `size * 0.36` below the point.
 */
data class Numeral(val text: String, val angleDeg: Double, val radius: Double, val size: Double)

/**
 * The analog dials (`R.an`), one per definition. Numerals are drawn in the serif font (Fraunces,
 * D11) at [NUMERAL_WEIGHT]. Every dial has the accent centre cap and no second hand (01 §5).
 */
enum class AnalogDial(
    val ticks: List<Tick>,
    val rings: List<Ring>,
    val numerals: List<Numeral>,
    val hour: Hand,
    val minute: Hand
) {
    /** `clock-an0` "Minimal Linen": dial 0, slim hands. */
    MINIMAL(ClockFace.TICKS, emptyList(), emptyList(), ClockFace.HOUR, ClockFace.MINUTE),

    /**
     * `clock-an1` "Classic Woven": dial 1, `circle r=47 w=.8`, `circle r=44.5 w=.35`, XII III VI IX
     * at radius 34, size 9, weight 600; hands `HS[1] = [23, 3.4, 37, 2.4]`.
     */
    CLASSIC(
        ticks = emptyList(),
        rings = listOf(Ring(47.0, 0.8), Ring(44.5, 0.35)),
        numerals = listOf("XII", "III", "VI", "IX").mapIndexed { i, t ->
            Numeral(t, i * 90.0, 34.0, 9.0)
        },
        hour = Hand(length = 23.0, width = 3.4, tail = 7.0),
        minute = Hand(length = 37.0, width = 2.4, tail = 7.0)
    );

    companion object {
        const val NUMERAL_WEIGHT = 600

        /** Baseline offset of a numeral below its point, as a share of its size (prototype). */
        const val BASELINE_SHIFT = 0.36

        /** The dial for a stored definition id; an unknown id gets the minimal dial. */
        fun forDefinition(definitionId: String): AnalogDial = when (definitionId) {
            ClockAnalog.DEFINITION_ID -> MINIMAL
            ClockAnalog.CLASSIC_ID -> CLASSIC
            else -> MINIMAL.also { Timber.w("no analog dial for %s: minimal used", definitionId) }
        }
    }
}
