package com.widgets.widgetsapp.widgets.lifecycle

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.widgets.widgetsapp.widgets.di.WidgetEntryPoint
import com.widgets.widgetsapp.widgets.weather.WeatherEntryPoint
import java.util.concurrent.TimeUnit
import timber.log.Timber

/**
 * The daily maintenance worker (K1, #148; DATABASE_DESIGN §3.5): expired pending rows, reconcile,
 * and rows orphaned longer than the grace period. Scheduled at app start; a queued one is kept.
 * It also drops weather snapshots older than 7 days (#154).
 */
object MaintenanceWork {
    const val UNIQUE_NAME = "daily-maintenance"
    const val PERIOD_HOURS = 24L

    fun request(): PeriodicWorkRequest =
        PeriodicWorkRequestBuilder<MaintenanceWorker>(PERIOD_HOURS, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .addTag(MaintenanceWorker::class.java.name)
            .build()

    fun schedule(context: Context) {
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(UNIQUE_NAME, ExistingPeriodicWorkPolicy.KEEP, request())
        Timber.d("maintenance worker scheduled every %d h", PERIOD_HOURS)
    }

    /** The work itself; separate from [MaintenanceWorker.doWork] so tests run it directly. */
    suspend fun run(context: Context): MaintenanceResult {
        val deps = WidgetEntryPoint.get(context)
        val lifecycle = WidgetLifecycle(
            deps.repository(),
            deps.renderer(),
            listOf(context.filesDir, context.cacheDir)
        )
        val result = lifecycle.maintain(WidgetLifecycleWorker.liveIds(context))
        WeatherEntryPoint.get(context).weather().purgeOld()
        return result
    }
}

/** Runs [MaintenanceWork.run] once a day. */
class MaintenanceWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        MaintenanceWork.run(applicationContext)
        return Result.success()
    }
}
