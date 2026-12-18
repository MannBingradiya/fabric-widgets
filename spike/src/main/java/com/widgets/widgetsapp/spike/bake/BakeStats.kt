package com.widgets.widgetsapp.spike.bake

import kotlin.math.ceil
import timber.log.Timber

/** Summary of timing samples in ms (spike S2: bake and updateAll times). */
data class BakeStats(
    val count: Int,
    val min: Double,
    val median: Double,
    val p95: Double,
    val max: Double
) {
    fun format(): String =
        "n=%d min=%.1f median=%.1f p95=%.1f max=%.1f ms".format(count, min, median, p95, max)

    companion object {
        private const val P95 = 0.95

        /** Nearest-rank percentiles; null when there are no samples. */
        fun of(samples: List<Double>): BakeStats? {
            Timber.v("BakeStats.of %d samples", samples.size)
            if (samples.isEmpty()) {
                Timber.w("BakeStats.of: no samples")
                return null
            }
            val s = samples.sorted()
            val mid = s.size / 2
            val median = if (s.size % 2 == 1) s[mid] else (s[mid - 1] + s[mid]) / 2
            val p95 = s[(ceil(P95 * s.size).toInt() - 1).coerceIn(0, s.lastIndex)]
            return BakeStats(s.size, s.first(), median, p95, s.last())
        }
    }
}
