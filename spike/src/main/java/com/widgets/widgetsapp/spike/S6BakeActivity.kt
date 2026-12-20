package com.widgets.widgetsapp.spike

import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.glance.appwidget.updateAll
import com.widgets.widgetsapp.spike.bake.ClothBaker
import com.widgets.widgetsapp.spike.bake.ClothPresets
import com.widgets.widgetsapp.spike.bake.ClothSpec
import com.widgets.widgetsapp.spike.bake.E1Timing
import com.widgets.widgetsapp.spike.bake.StitchStyle
import com.widgets.widgetsapp.spike.bake.TileStore
import com.widgets.widgetsapp.spike.pin.S4PinCallbackReceiver
import com.widgets.widgetsapp.spike.pin.S8SampleActivity
import com.widgets.widgetsapp.spike.pin.SpikePins
import com.widgets.widgetsapp.spike.stale.S7Worker
import com.widgets.widgetsapp.spike.stale.StalenessStats
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.system.measureNanoTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Spike S6 (debug only): bakes 3 presets x 3 stitch styles at the prototype 4x2 size (312x152 CSS px)
 * at 2x, saves PNGs to the app's external files dir (`s6/`), and shows them. Pull with
 * `adb pull /sdcard/Android/data/<pkg>/files/s6`. The button updates all S2 widgets (spike S2).
 */
class S6BakeActivity : Activity() {
    private val scope: CoroutineScope = MainScope()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Timber.i("S6BakeActivity created")
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val status = TextView(this).apply { text = getString(R.string.spike_s6_baking) }
        val update = Button(this).apply {
            text = getString(R.string.spike_s2_update_all)
            setOnClickListener { updateWidgets(status) }
        }
        val pin = Button(this).apply {
            text = getString(R.string.spike_s1_pin)
            setOnClickListener { requestPin(HostTarget.S1, status) }
        }
        val pinPending = Button(this).apply {
            text = getString(R.string.spike_s4_pin_pending)
            setOnClickListener { requestPin(HostTarget.S4, status, savePending = true) }
        }
        val pinQuick = Button(this).apply {
            text = getString(R.string.spike_s4_pin_quick)
            setOnClickListener { requestPin(HostTarget.S4, status, savePending = false) }
        }
        val s8 = Button(this).apply {
            text = getString(R.string.spike_s8_open)
            setOnClickListener {
                Timber.d("open S8 sample")
                startActivity(Intent(this@S6BakeActivity, S8SampleActivity::class.java))
            }
        }
        listOf(update, pin, pinPending, pinQuick, s8).forEach { column.addView(it) }
        s7Buttons(status).forEach { column.addView(it) }
        column.addView(status)
        setContentView(ScrollView(this).apply { addView(column) })
        if (intent.getBooleanExtra(EXTRA_E1, false)) {
            scope.launch {
                val dir = File(getExternalFilesDir(null), "e1")
                val lines = withContext(Dispatchers.Default) {
                    E1Timing.run(assets, dir, resources.displayMetrics.density)
                }
                status.text = lines.joinToString("\n")
            }
        } else {
            scope.launch { bakeAll(column, status) }
        }
    }

    /** Spike S7: start, show stats of, and stop the periodic staleness worker. */
    private fun s7Buttons(status: TextView): List<Button> {
        Timber.v("s7Buttons")
        fun button(label: Int, action: () -> Unit) = Button(this).apply {
            text = getString(label)
            setOnClickListener { action() }
        }
        return listOf(
            button(R.string.spike_s7_start) {
                S7Worker.start(this)
                status.text = getString(R.string.spike_s7_started, S7Worker.PERIOD_MIN)
            },
            button(R.string.spike_s7_stats) { status.text = s7Summary() },
            button(R.string.spike_s7_stop) {
                S7Worker.stop(this)
                status.text = getString(R.string.spike_s7_stopped)
            }
        )
    }

    private fun s7Summary(): String {
        val events = S7Worker.read(this)
        val phases = StalenessStats.phases(events, S7Worker.PERIOD_MIN.toDouble())
        val text = phases.joinToString("\n") {
            "saver=${it.powerSave} runs=${it.runs} median=%.1f max=%.1f min late=${it.lateGaps} charging=${it.chargingRuns}"
                .format(it.medianGapMin, it.maxGapMin)
        }.ifEmpty { getString(R.string.spike_s7_no_runs) }
        Timber.i("S7 summary (%d events): %s", events.size, text)
        return text
    }

    /**
     * Asks the launcher to pin one [target] widget (`requestPinAppWidget`): the launcher shows its own
     * confirm prompt. Skips the launcher's widget picker. S4: [savePending] saves a pending placement
     * first (claim path); the success callback logs the new appWidgetId.
     */
    private fun requestPin(target: HostTarget, status: TextView, savePending: Boolean = false) {
        Timber.v("requestPin %s savePending=%s", target, savePending)
        val manager = AppWidgetManager.getInstance(this)
        if (!manager.isRequestPinAppWidgetSupported) {
            Timber.w(
                UnsupportedOperationException("pin not supported"),
                "pin: launcher refuses pinning"
            )
            status.text = getString(R.string.spike_pin_unsupported)
            return
        }
        if (savePending) SpikePins.pending.save(SpikePins.PROVIDER_KEY, "ivory")
        val callback = PendingIntent.getBroadcast(
            this,
            target.ordinal,
            Intent(this, S4PinCallbackReceiver::class.java)
                .putExtra(S4PinCallbackReceiver.EXTRA_TARGET, target.name),
            // Mutable: the system adds EXTRA_APPWIDGET_ID to the callback.
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        val accepted = manager.requestPinAppWidget(
            ComponentName(this, target.receiver),
            null,
            callback
        )
        Timber.i("pin %s: request accepted by system=%s", target, accepted)
        status.text = getString(R.string.spike_pin_requested, target.name, accepted.toString())
    }

    override fun onDestroy() {
        Timber.v("S6BakeActivity destroyed")
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun bakeAll(column: LinearLayout, status: TextView) {
        Timber.v("bakeAll")
        val baker = ClothBaker(TileStore(assets))
        val dir = File(getExternalFilesDir(null), "s6").apply { mkdirs() }
        val lines = mutableListOf<String>()
        for (preset in ClothPresets.SPIKE_SET) {
            for (style in StitchStyle.entries) {
                val spec = ClothSpec(preset, style)
                var bitmap: Bitmap? = null
                val ms = withContext(Dispatchers.Default) {
                    measureNanoTime { bitmap = baker.bake(spec, CELL_W, CELL_H, SCALE) } /
                        NANOS_PER_MS
                }
                val name = "${preset.key}_${style.name.lowercase()}"
                val baked = bitmap ?: continue
                withContext(Dispatchers.IO) { save(baked, File(dir, "$name.png")) }
                lines += "$name ${baked.width}x${baked.height} ${"%.1f".format(ms)} ms"
                Timber.d("S6 bake %s %dx%d %.1f ms", name, baked.width, baked.height, ms)
                column.addView(ImageView(this).apply { setImageBitmap(baked) })
            }
        }
        status.text = lines.joinToString("\n")
        Timber.i("S6 done: %d cells in %s", lines.size, dir)
    }

    private fun save(bitmap: Bitmap, file: File) {
        Timber.v("save %s", file.name)
        try {
            FileOutputStream(file).use {
                bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it)
            }
        } catch (e: IOException) {
            Timber.e(e, "S6 save failed: %s", file.name)
        }
    }

    private fun updateWidgets(status: TextView) {
        Timber.v("updateWidgets")
        scope.launch {
            val ms = measureNanoTime { S2BakeWidget().updateAll(applicationContext) } / NANOS_PER_MS
            Timber.i("S2 updateAll took %.1f ms", ms)
            status.text = getString(R.string.spike_s2_updated, ms)
        }
    }

    private companion object {
        const val EXTRA_E1 = "e1"
        const val CELL_W = 312f
        const val CELL_H = 152f
        const val SCALE = 2f
        const val PNG_QUALITY = 100
        const val NANOS_PER_MS = 1_000_000.0
    }
}
