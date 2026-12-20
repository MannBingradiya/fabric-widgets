package com.widgets.widgetsapp.spike.stale

import timber.log.Timber

/** One line of the S7 run file: a worker run (`run`) or a schedule marker (`start`). */
data class S7Event(
    val kind: String,
    val atMs: Long,
    val powerSave: Boolean,
    val deviceIdle: Boolean,
    val standbyBucket: Int,
    val charging: Boolean,
    val runAttempt: Int
) {
    fun toCsv(): String = listOf(
        kind,
        atMs,
        powerSave,
        deviceIdle,
        standbyBucket,
        charging,
        runAttempt
    ).joinToString(",")

    companion object {
        const val HEADER = "kind,atMs,powerSave,deviceIdle,standbyBucket,charging,runAttempt"
        private const val FIELDS = 7

        /** Parses one CSV line; null for the header or a broken line (logged, not thrown). */
        fun parse(line: String): S7Event? {
            val f = line.trim().split(",")
            val event = if (f.size == FIELDS && f[0] != "kind") {
                runCatching {
                    S7Event(
                        f[0],
                        f[1].toLong(),
                        f[2].toBooleanStrict(),
                        f[3].toBooleanStrict(),
                        f[4].toInt(),
                        f[5].toBooleanStrict(),
                        f[6].toInt()
                    )
                }.onFailure { Timber.w(it, "S7 bad line") }.getOrNull()
            } else {
                null
            }
            return event
        }
    }
}

/** Gaps between consecutive worker runs in one battery-saver phase. */
data class PhaseStats(
    val powerSave: Boolean,
    val runs: Int,
    val gapsMin: List<Double>,
    val medianGapMin: Double,
    val maxGapMin: Double,
    val lateGaps: Int,
    val chargingRuns: Int
)

/**
 * Spike S7: how late a periodic worker runs. A gap is the time between two consecutive runs with the
 * same battery-saver state (gaps across a phase switch are dropped). A gap is late when it is more than
 * [LATE_FACTOR] times the requested period.
 */
object StalenessStats {
    const val LATE_FACTOR = 2.0
    private const val MS_PER_MIN = 60_000.0

    fun phases(events: List<S7Event>, periodMin: Double): List<PhaseStats> {
        val runs = events.filter { it.kind == S7Worker.KIND_RUN }.sortedBy { it.atMs }
        val result = listOf(false, true).mapNotNull { saver ->
            val inPhase = runs.filter { it.powerSave == saver }
            if (inPhase.isEmpty()) return@mapNotNull null
            val gaps = runs.zipWithNext()
                .filter { (a, b) -> a.powerSave == saver && b.powerSave == saver }
                .map { (a, b) -> (b.atMs - a.atMs) / MS_PER_MIN }
            PhaseStats(
                powerSave = saver,
                runs = inPhase.size,
                gapsMin = gaps,
                medianGapMin = median(gaps),
                maxGapMin = gaps.maxOrNull() ?: 0.0,
                lateGaps = gaps.count { it > LATE_FACTOR * periodMin },
                chargingRuns = inPhase.count { it.charging }
            )
        }
        Timber.d("S7 stats: %d runs, phases=%s", runs.size, result.map { it.powerSave to it.runs })
        return result
    }

    fun median(values: List<Double>): Double {
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return when {
            sorted.isEmpty() -> 0.0
            sorted.size % 2 == 1 -> sorted[mid]
            else -> (sorted[mid - 1] + sorted[mid]) / 2
        }
    }
}
