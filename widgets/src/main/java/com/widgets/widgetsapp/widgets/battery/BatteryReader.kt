package com.widgets.widgetsapp.widgets.battery

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import kotlin.math.roundToInt
import timber.log.Timber

/** The battery level in percent (0 to 100) and whether the phone is charging. */
data class BatteryState(val percent: Int, val charging: Boolean) {
    companion object {
        private const val FULL = 100

        /** Reads an `ACTION_BATTERY_CHANGED` intent; a missing or broken one reads as 0%. */
        fun from(intent: Intent?): BatteryState {
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val percent = if (level < 0 || scale <= 0) {
                Timber.w("battery level unknown (level=%d scale=%d)", level, scale)
                0
            } else {
                (level * FULL.toFloat() / scale).roundToInt().coerceIn(0, FULL)
            }
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            return BatteryState(percent, charging)
        }
    }
}

/** Platform adapter for the battery (01 §3). */
fun interface BatteryReader {
    fun read(context: Context): BatteryState
}

/** [BatteryReader] from the sticky `ACTION_BATTERY_CHANGED` broadcast; needs no permission. */
object SystemBatteryReader : BatteryReader {
    override fun read(context: Context): BatteryState {
        val sticky = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        return BatteryState.from(sticky).also {
            Timber.v("battery read %d%% charging=%s", it.percent, it.charging)
        }
    }
}
