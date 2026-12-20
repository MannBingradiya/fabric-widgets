package com.widgets.widgetsapp.spike.stale

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import timber.log.Timber

/**
 * Spike S7 (debug only): a 15-min periodic worker with a network constraint, like the weather worker
 * (01 §9). Each run appends one line to `files/s7_runs.csv` (app-private): time, battery saver, Doze
 * idle, standby bucket, charging, attempt. A file, because logcat on the test phone keeps ~90 s.
 */
class S7Worker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val event = snapshot(applicationContext, KIND_RUN, runAttemptCount)
        Timber.i("S7 worker run %s", event.toCsv())
        return try {
            append(applicationContext, event)
            Result.success()
        } catch (e: IOException) {
            Timber.e(e, "S7 worker could not write the run file")
            Result.failure()
        }
    }

    companion object {
        const val KIND_RUN = "run"
        const val KIND_START = "start"
        const val PERIOD_MIN = 15L
        private const val WORK_NAME = "spike-s7"
        private const val FILE = "s7_runs.csv"

        fun file(context: Context) = File(context.filesDir, FILE)

        /** Schedules the worker (KEEP: a running schedule is not reset) and writes a `start` marker. */
        fun start(context: Context) {
            val request = PeriodicWorkRequestBuilder<S7Worker>(PERIOD_MIN, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                )
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
            append(context, snapshot(context, KIND_START, 0))
            Timber.i("S7 worker scheduled every %d min", PERIOD_MIN)
        }

        fun stop(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
            Timber.i("S7 worker cancelled")
        }

        fun read(context: Context): List<S7Event> {
            val f = file(context)
            val events = if (f.exists()) f.readLines().mapNotNull(S7Event::parse) else emptyList()
            Timber.d("S7 read %d events", events.size)
            return events
        }

        private fun append(context: Context, event: S7Event) {
            val f = file(context)
            if (!f.exists()) f.writeText(S7Event.HEADER + "\n")
            f.appendText(event.toCsv() + "\n")
            Timber.v("S7 append %s", event.kind)
        }

        private fun snapshot(context: Context, kind: String, attempt: Int): S7Event {
            val power = context.getSystemService(PowerManager::class.java)
            val usage = context.getSystemService(UsageStatsManager::class.java)
            val battery = context.registerReceiver(
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            )
            val plugged = (battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
            Timber.v("S7 snapshot %s", kind)
            return S7Event(
                kind = kind,
                atMs = System.currentTimeMillis(),
                powerSave = power.isPowerSaveMode,
                deviceIdle = power.isDeviceIdleMode,
                standbyBucket = usage.appStandbyBucket,
                charging = plugged,
                runAttempt = attempt
            )
        }
    }
}
