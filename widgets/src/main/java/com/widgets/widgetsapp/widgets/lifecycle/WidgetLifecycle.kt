package com.widgets.widgetsapp.widgets.lifecycle

import com.widgets.widgetsapp.core.data.repo.WidgetRepository
import com.widgets.widgetsapp.core.fabric.engine.FabricRenderer
import java.io.File
import timber.log.Timber

/** What one daily maintenance pass did (counts only; logged, and read by tests). */
data class MaintenanceResult(
    val pendingPurged: Int,
    val reconciled: Boolean,
    val orphanFiles: Int,
    val filesRemoved: Int
)

/**
 * Widget removal, restore and daily maintenance (01 §5 Cleanup, DATABASE_DESIGN §3.5). [roots] are the only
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

    /**
     * The daily pass (#148): expired pending rows, then reconcile against [liveIds], then rows
     * ORPHANED longer than [ORPHAN_GRACE_MILLIS] and their files. Reconcile is skipped when the
     * launcher lists none of our widgets while ACTIVE rows exist: a real removal already deleted
     * the row, so that pattern is most likely a launcher glitch.
     */
    suspend fun maintain(liveIds: Set<Int>): MaintenanceResult {
        val pending = repository.purgeExpiredPending()
        val glitch = liveIds.isEmpty() && repository.activeIds().isNotEmpty()
        if (glitch) {
            Timber.w("launcher lists no widgets but active rows exist: reconcile skipped")
        } else {
            repository.reconcile(liveIds)
        }
        val paths = repository.purgeOrphansOlderThan(ORPHAN_GRACE_MILLIS)
        val removed = paths.count(::deleteInsideRoots)
        val result = MaintenanceResult(pending, !glitch, paths.size, removed)
        Timber.i(
            "maintenance: %d pending purged, reconciled %s, %d orphan files of which %d removed",
            pending,
            !glitch,
            paths.size,
            removed
        )
        return result
    }

    private fun deleteInsideRoots(path: String): Boolean {
        // Normalised, so "files/../other" cannot leave the app folders.
        val file = File(path).absoluteFile.normalize()
        val inside = roots.any { root -> file.startsWith(root.absoluteFile.normalize()) }
        if (!inside) Timber.w(SecurityException("outside app folders"), "widget file kept")
        return inside && (!file.exists() || file.delete())
    }

    companion object {
        /** How long a row stays ORPHANED before the daily pass deletes it (user default, #148). */
        const val ORPHAN_GRACE_MILLIS = 7L * 24 * 60 * 60 * 1000
    }
}
