// Numbers are the prototype's constants (`R.an`, dial 0, slim hands), copied as they are so the
// port can be checked line by line.
@file:Suppress("MagicNumber")

package com.widgets.widgetsapp.widgets.clock

/** One dial tick in the prototype's 100-unit clock box (centre 0,0): from [outer] in to [inner]. */
data class Tick(
    val angleDeg: Double,
    val outer: Double,
    val inner: Double,
    val width: Double,
    val opacity: Double
)

/** One hand: a rounded bar [width] wide, from [tail] below the centre to [length] above it. */
data class Hand(val length: Double, val width: Double, val tail: Double)

/**
 * The prototype analog clock (`R.an`, dial 0) in its `viewBox="-50 -50 100 100"`. No second
 * hand: widgets show no seconds (01 §5). The accent centre cap is always drawn.
 */
object ClockFace {
    const val BOX = 100.0
    const val CENTER_CAP = 2.2

    /** The prototype SVG sits at `inset: 5%`, so it fills 90 % of the clock square. */
    const val FILL = 0.9

    private const val RIM = 47.0

    val HOUR = Hand(length = 22.0, width = 2.6, tail = 7.0)
    val MINUTE = Hand(length = 36.0, width = 1.8, tail = 7.0)

    /** Dial 0: `tk(60,1.4,.4,.55) + tk(12,4,1) + tk(4,6.5,1.8)`. */
    val TICKS: List<Tick> =
        ring(60, 1.4, 0.4, 0.55) + ring(12, 4.0, 1.0, 1.0) + ring(4, 6.5, 1.8, 1.0)

    private fun ring(count: Int, length: Double, width: Double, opacity: Double): List<Tick> =
        (0 until count).map { i -> Tick(i * 360.0 / count, RIM, RIM - length, width, opacity) }
}
