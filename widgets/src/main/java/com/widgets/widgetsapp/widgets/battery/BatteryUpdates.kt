package com.widgets.widgetsapp.widgets.battery

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.widgets.widgetsapp.widgets.provider.WidgetProviders
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import timber.log.Timber

/** Redraws and the periodic worker for the battery widgets (01 §6: power events, 15 min). */
object BatteryWork {
    const val UNIQUE_NAME = "battery-redraw"
    const val PERIOD_MINUTES = 15L

    /** The battery providers. */
    val PROVIDERS get() = listOf(WidgetProviders.BATTERY_RING, WidgetProviders.BATTERY_DOTS)

    /** Redraws every battery widget; each reads the battery when it renders. */
    suspend fun redraw(context: Context) {
        PROVIDERS.forEach { it.widget().updateAll(context) }
        Timber.d("battery widgets redrawn")
    }

    /** How many battery widgets the launcher has. */
    fun liveCount(context: Context): Int {
        val manager = AppWidgetManager.getInstance(context)
        return PROVIDERS.sumOf { manager.getAppWidgetIds(ComponentName(context, it.receiver)).size }
    }

    /** Starts the periodic redraw; a running one is kept. */
    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<BatteryWorker>(PERIOD_MINUTES, TimeUnit.MINUTES)
            .addTag(BatteryWorker::class.java.name)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(UNIQUE_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        Timber.i("battery worker scheduled every %d min", PERIOD_MINUTES)
    }

    /** Stops the periodic redraw once no battery widget is left. */
    fun cancelIfUnused(context: Context) {
        val live = liveCount(context)
        if (live == 0) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_NAME)
            Timber.i("battery worker cancelled: no battery widgets")
        } else {
            Timber.d("battery worker kept: %d battery widgets", live)
        }
    }
}

/** The 15-minute redraw of the battery widgets. */
class BatteryWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        BatteryWork.redraw(applicationContext)
        return Result.success()
    }
}

/**
 * Redraws the battery widgets on `ACTION_POWER_CONNECTED/DISCONNECTED` and
 * `ACTION_BATTERY_LOW/OKAY` (protected system broadcasts that manifest receivers may get).
 */
class BatteryUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in ACTIONS) {
            Timber.w("battery receiver ignored %s", intent.action)
            return
        }
        Timber.i("battery event %s", intent.action)
        val pending = goAsync()
        val app = context.applicationContext
        scope.launch {
            try {
                BatteryWork.redraw(app)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        val ACTIONS = setOf(
            Intent.ACTION_POWER_CONNECTED,
            Intent.ACTION_POWER_DISCONNECTED,
            Intent.ACTION_BATTERY_LOW,
            Intent.ACTION_BATTERY_OKAY
        )
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
