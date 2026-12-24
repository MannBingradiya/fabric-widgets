package com.widgets.widgetsapp.core.fabric.engine

import android.graphics.Bitmap
import java.util.Locale

/**
 * A bake with the time of each phase in layer order (#108). A bake in [bands] > 1 (#110) lists the
 * slowest band's time per phase plus `join`, and [totalMs] is the measured wall time.
 */
class TimedBake(
    val bitmap: Bitmap,
    val phases: List<Phase>,
    val textureLayers: Int,
    val bands: Int = 1,
    private val wallMs: Double? = null
) {
    data class Phase(val name: String, val ms: Double)

    val totalMs: Double get() = wallMs ?: phases.sumOf { it.ms }

    /** For example `bitmap 1.2, shadow 3.4, ...`. */
    fun phaseText(): String =
        phases.joinToString(", ") { String.format(Locale.ROOT, "%s %.1f", it.name, it.ms) }
}

/** Splits one bake into named phases: each [mark] closes the phase since the previous one. */
internal class PhaseTimer(private val clock: () -> Long = System::nanoTime) {
    private var last = clock()
    private val list = mutableListOf<TimedBake.Phase>()

    val phases: List<TimedBake.Phase> get() = list.toList()

    fun mark(name: String) {
        val now = clock()
        list += TimedBake.Phase(name, (now - last) / NANOS_PER_MS)
        last = now
    }

    private companion object {
        const val NANOS_PER_MS = 1_000_000.0
    }
}
