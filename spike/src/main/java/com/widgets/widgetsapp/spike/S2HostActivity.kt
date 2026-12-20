package com.widgets.widgetsapp.spike

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle
import android.util.SizeF
import android.util.TypedValue
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.glance.appwidget.updateAll
import com.widgets.widgetsapp.spike.bake.BakeStats
import kotlin.system.measureNanoTime
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Spike S2 (debug only): hosts spike widgets in this activity through its own [AppWidgetHost], so the
 * test runs over adb without placing widgets by hand. Grant first:
 * `adb shell appwidget grantbind --package com.widgets.widgetsapp`. Then
 * `adb shell am start -n com.widgets.widgetsapp/com.widgets.widgetsapp.spike.S2HostActivity --ei rounds 5`.
 * `--es widget s1 --ei count 2` hosts the S1 clock instead (see [HostTarget]).
 * Same binder path (app -> system_server -> host) as a launcher; launcher lag is not measured here.
 */
class S2HostActivity : Activity() {
    private val scope = MainScope()
    private lateinit var host: AppWidgetHost
    private lateinit var target: HostTarget
    private var count = WIDGETS

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Timber.i("S2HostActivity created")
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val status = TextView(this)
        column.addView(status)
        setContentView(ScrollView(this).apply { addView(column) })
        target = HostTarget.from(intent.getStringExtra(EXTRA_WIDGET))
        count = intent.getIntExtra(EXTRA_COUNT, WIDGETS)
        host = AppWidgetHost(this, HOST_ID)
        host.startListening()
        val bound = bindWidgets(column)
        status.text = getString(R.string.spike_s2_host_bound, bound, count)
        if (bound == 0) return
        val rounds = intent.getIntExtra(EXTRA_ROUNDS, DEFAULT_ROUNDS)
        scope.launch { runRounds(rounds, status) }
    }

    override fun onDestroy() {
        Timber.v("S2HostActivity destroyed")
        scope.cancel()
        host.stopListening()
        super.onDestroy()
    }

    /** Clears ids from earlier runs, then binds [count] fresh [target] widgets at 4x2. Returns how many bound. */
    private fun bindWidgets(column: LinearLayout): Int {
        Timber.v("bindWidgets %s x%d", target, count)
        host.appWidgetIds.forEach { host.deleteAppWidgetId(it) }
        val manager = AppWidgetManager.getInstance(this)
        val provider = ComponentName(this, target.receiver)
        val info = manager.installedProviders.firstOrNull { it.provider == provider }
        if (info == null) {
            Timber.e(IllegalStateException("provider missing"), "S2 host: provider not installed")
            return 0
        }
        var bound = 0
        while (bound < count) {
            val id = host.allocateAppWidgetId()
            if (!manager.bindAppWidgetIdIfAllowed(id, provider)) {
                Timber.w(
                    SecurityException("bind not allowed"),
                    "S2 host: bind refused, run appwidget grantbind"
                )
                host.deleteAppWidgetId(id)
                break
            }
            val view = host.createView(applicationContext, id, info)
            view.updateAppWidgetSize(Bundle(), listOf(SizeF(CELL_W_DP, CELL_H_DP)))
            column.addView(view, LinearLayout.LayoutParams(dp(CELL_W_DP), dp(CELL_H_DP)))
            bound++
            Timber.d("S2 host: bound %s widget %d (%d/%d)", target, id, bound, count)
        }
        return bound
    }

    private suspend fun runRounds(rounds: Int, status: TextView) {
        Timber.v("runRounds %d", rounds)
        delay(SETTLE_MS)
        val times = mutableListOf<Double>()
        repeat(rounds) { round ->
            val ms =
                measureNanoTime { target.widget().updateAll(applicationContext) } / NANOS_PER_MS
            times += ms
            Timber.i("S2 host round %d/%d updateAll %.1f ms", round + 1, rounds, ms)
            delay(SETTLE_MS)
        }
        val summary = BakeStats.of(times)?.format() ?: "no rounds"
        Timber.i("S2 host done: updateAll %s", summary)
        status.text = summary
    }

    private fun dp(value: Float): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        resources.displayMetrics
    ).toInt()

    private companion object {
        const val HOST_ID = 0x5302
        const val WIDGETS = 6
        const val CELL_W_DP = 312f
        const val CELL_H_DP = 152f
        const val EXTRA_ROUNDS = "rounds"
        const val EXTRA_WIDGET = "widget"
        const val EXTRA_COUNT = "count"
        const val DEFAULT_ROUNDS = 3
        const val SETTLE_MS = 1500L
        const val NANOS_PER_MS = 1_000_000.0
    }
}
