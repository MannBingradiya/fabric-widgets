package com.widgets.widgetsapp.widgets.lifecycle

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.widgets.widgetsapp.widgets.di.WidgetEntryPoint
import com.widgets.widgetsapp.widgets.provider.WidgetProviders
import timber.log.Timber

/**
 * Runs [WidgetLifecycle] for a receiver. Glance's receiver calls `goAsync()` itself, so the
 * receiver cannot; a one-time worker also survives the process being killed.
 */
class WidgetLifecycleWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        handle(applicationContext, inputData)
        return Result.success()
    }

    companion object {
        private const val KEY_ACTION = "action"
        private const val KEY_IDS = "ids"
        private const val KEY_NEW_IDS = "newIds"
        private const val ACTION_DELETED = "deleted"
        private const val ACTION_RESTORED = "restored"

        fun enqueueDeleted(context: Context, appWidgetIds: IntArray) {
            enqueue(context, deletedData(appWidgetIds))
            Timber.d("delete work queued for %d widgets", appWidgetIds.size)
        }

        fun enqueueRestored(context: Context, oldIds: IntArray, newIds: IntArray) {
            enqueue(context, restoredData(oldIds, newIds))
            Timber.d("restore work queued for %d widgets", newIds.size)
        }

        fun deletedData(appWidgetIds: IntArray): Data =
            workDataOf(KEY_ACTION to ACTION_DELETED, KEY_IDS to appWidgetIds)

        fun restoredData(oldIds: IntArray, newIds: IntArray): Data =
            workDataOf(KEY_ACTION to ACTION_RESTORED, KEY_IDS to oldIds, KEY_NEW_IDS to newIds)

        /** The work itself; separate from [doWork] so tests run it without a scheduler. */
        suspend fun handle(context: Context, data: Data) {
            val deps = WidgetEntryPoint.get(context)
            val lifecycle = WidgetLifecycle(
                deps.repository(),
                deps.renderer(),
                listOf(context.filesDir, context.cacheDir)
            )
            val ids = data.getIntArray(KEY_IDS) ?: IntArray(0)
            when (data.getString(KEY_ACTION)) {
                ACTION_DELETED -> lifecycle.deleted(ids)
                ACTION_RESTORED -> {
                    val newIds = data.getIntArray(KEY_NEW_IDS) ?: IntArray(0)
                    lifecycle.restored(ids, newIds, liveIds(context))
                    WidgetProviders.ALL.forEach { it.widget().updateAll(context) }
                }
                else -> Timber.w(IllegalArgumentException("no action"), "lifecycle work skipped")
            }
        }

        /** Every appWidgetId the launcher has for this app's providers. */
        fun liveIds(context: Context): Set<Int> {
            val manager = AppWidgetManager.getInstance(context)
            return WidgetProviders.ALL.flatMap {
                manager.getAppWidgetIds(ComponentName(context, it.receiver)).asList()
            }.toSet()
        }

        private fun enqueue(context: Context, data: Data) {
            WorkManager.getInstance(context).enqueue(
                OneTimeWorkRequestBuilder<WidgetLifecycleWorker>().setInputData(data).build()
            )
        }
    }
}
