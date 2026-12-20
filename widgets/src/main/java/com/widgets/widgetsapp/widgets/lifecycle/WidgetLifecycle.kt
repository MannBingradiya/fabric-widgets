package com.widgets.widgetsapp.widgets.lifecycle

import com.widgets.widgetsapp.core.data.repo.WidgetRepository
import com.widgets.widgetsapp.core.fabric.engine.FabricRenderer
import java.io.File
import timber.log.Timber

/**
 * Widget removal and restore (01 §5 Cleanup, DATABASE_DESIGN §3.5). [roots] are the only
 * folders files may be deleted from (the app's files and cache folders): a stored path outside
 * them is logged and left alone.
 */
class WidgetLifecycle(
    private val repository: WidgetRepository,
    private val renderer: FabricRenderer,
    private val roots: List<File>
) {
    /** `onDeleted`: rows (cascade), the instance files, then the cached bakes. */
    suspend fun deleted(appWidgetIds: IntArray) {
        val instanceIds = appWidgetIds.toList().mapNotNull {
            repository.instance(it)?.instance?.instanceId
        }
        val paths = repository.onDeleted(appWidgetIds.toList())
        val removed = paths.count(::deleteInsideRoots)
        val evicted = instanceIds.sumOf { renderer.evict(it.toString()) }
        Timber.i(
            "widgets deleted: %d ids, %d of %d files removed, %d bakes evicted",
            appWidgetIds.size,
            removed,
            paths.size,
            evicted
        )
    }

    /** `onRestored`: remap the ids, then mark rows the launcher no longer has as orphaned. */
    suspend fun restored(oldIds: IntArray, newIds: IntArray, liveIds: Set<Int>) {
        repository.onRestored(oldIds, newIds)
        repository.reconcile(liveIds)
        Timber.i("widgets restored: %d ids, %d live", newIds.size, liveIds.size)
    }

    private fun deleteInsideRoots(path: String): Boolean {
        // Normalised, so "files/../other" cannot leave the app folders.
        val file = File(path).absoluteFile.normalize()
        val inside = roots.any { root -> file.startsWith(root.absoluteFile.normalize()) }
        if (!inside) Timber.w(SecurityException("outside app folders"), "widget file kept")
        return inside && (!file.exists() || file.delete())
    }
}
