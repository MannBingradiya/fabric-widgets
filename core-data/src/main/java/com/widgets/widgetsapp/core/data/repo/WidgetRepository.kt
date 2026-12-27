package com.widgets.widgetsapp.core.data.repo

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.widgets.widgetsapp.core.data.config.WidgetConfig
import com.widgets.widgetsapp.core.data.db.FabricDatabase
import com.widgets.widgetsapp.core.data.db.InstanceWithConfig
import com.widgets.widgetsapp.core.data.db.PendingDao
import com.widgets.widgetsapp.core.data.db.PendingPlacementEntity
import com.widgets.widgetsapp.core.data.db.WidgetConfigEntity
import com.widgets.widgetsapp.core.data.db.WidgetDao
import com.widgets.widgetsapp.core.data.db.WidgetInstanceEntity
import com.widgets.widgetsapp.core.data.db.WidgetStatus
import javax.inject.Inject
import timber.log.Timber

/** Wall-clock source, injectable so tests control time. */
fun interface TimeSource {
    fun now(): Long

    companion object {
        val SYSTEM = TimeSource { System.currentTimeMillis() }
    }
}

/**
 * Transactional widget storage (DATABASE_DESIGN §3.5). Every multi-step write runs in one
 * immediate transaction (Room 2.8 `useWriterConnection`).
 */
@Suppress("TooManyFunctions") // DATABASE_DESIGN §3.5 keeps every widget write in this one class.
class WidgetRepository @Inject constructor(
    private val db: FabricDatabase,
    private val widgetDao: WidgetDao,
    private val pendingDao: PendingDao,
    private val time: TimeSource
) {
    private suspend fun <T> transaction(block: suspend () -> T): T =
        db.useWriterConnection { connection -> connection.immediateTransaction { block() } }

    /** Pin flow step 2. Expired rows are deleted first, so the table stays small. */
    suspend fun savePending(p: PendingPlacementEntity): Long {
        val purged = pendingDao.purgeExpired(time.now())
        val id = pendingDao.insert(p)
        Timber.d("pending saved id=%d provider=%s, %d expired purged", id, p.providerKey, purged)
        return id
    }

    /**
     * Pin flow claim (01 §5 step 4/5), from `ConfigureActivity` or the pin success callback.
     * Idempotent: a second call for the same widget returns the existing instance and does not
     * consume another row. Returns null when no fresh pending row exists (quick-pick path).
     */
    suspend fun createFromPending(
        appWidgetId: Int,
        providerKey: String,
        sizeClass: String
    ): InstanceWithConfig? = transaction {
        val existing = widgetDao.instanceWithConfig(appWidgetId)
        val now = time.now()
        val pending = if (existing ==
            null
        ) {
            pendingDao.freshForProvider(providerKey, now)
        } else {
            null
        }
        when {
            existing != null -> {
                Timber.d("claim appWidgetId=%d: already created", appWidgetId)
                existing
            }
            pending == null -> {
                Timber.i(
                    "claim appWidgetId=%d provider=%s: no fresh pending",
                    appWidgetId,
                    providerKey
                )
                null
            }
            else -> {
                insert(
                    appWidgetId,
                    providerKey,
                    sizeClass,
                    pending.definitionId,
                    pending.fabricJson,
                    pending.configJson
                )
                pendingDao.delete(pending.id)
                Timber.i(
                    "claim appWidgetId=%d: pending id=%d consumed",
                    appWidgetId,
                    pending.id
                )
                widgetDao.instanceWithConfig(appWidgetId)
            }
        }
    }

    /** Quick-pick path (widget added from the system picker). */
    @Suppress("LongParameterList") // Mirrors the stored columns one to one.
    suspend fun createFromChoice(
        appWidgetId: Int,
        providerKey: String,
        sizeClass: String,
        definitionId: String,
        fabricJson: String,
        configJson: String
    ): Long = transaction {
        val id = insert(appWidgetId, providerKey, sizeClass, definitionId, fabricJson, configJson)
        Timber.i("quick-pick appWidgetId=%d definition=%s", appWidgetId, definitionId)
        id
    }

    /** The widget's instance and config, or null before it is claimed. Read-only. */
    suspend fun instance(appWidgetId: Int): InstanceWithConfig? =
        widgetDao.instanceWithConfig(appWidgetId).also {
            Timber.v("instance appWidgetId=%d found=%s", appWidgetId, it != null)
        }

    /** Returns false when the widget has no instance row. */
    suspend fun saveConfig(appWidgetId: Int, fabricJson: String, configJson: String): Boolean =
        transaction {
            val instance = widgetDao.instanceWithConfig(appWidgetId)?.instance
            if (instance != null) {
                widgetDao.upsertConfig(
                    WidgetConfigEntity(
                        instance.instanceId,
                        WidgetConfig.CURRENT_CONFIG_VERSION,
                        fabricJson,
                        configJson,
                        time.now()
                    )
                )
            }
            Timber.d("saveConfig appWidgetId=%d found=%s", appWidgetId, instance != null)
            instance != null
        }

    /** `AppWidgetProvider.onDeleted`. Returns file paths the caller deletes from disk. */
    suspend fun onDeleted(ids: List<Int>): List<String> = transaction {
        val paths = widgetDao.filePathsForAppWidgetIds(ids)
        widgetDao.deleteByAppWidgetIds(ids) // cascades config and file rows
        Timber.i("deleted %d widgets, %d files to remove", ids.size, paths.size)
        paths
    }

    /**
     * `onRestored(old, new)`. Remaps in two passes through temporary negative ids, so an old id
     * that equals another widget's new id does not hit the unique index.
     */
    suspend fun onRestored(oldIds: IntArray, newIds: IntArray) = transaction {
        require(oldIds.size == newIds.size) { "old and new id lists differ in size" }
        val now = time.now()
        oldIds.forEachIndexed { i, old -> widgetDao.remapAppWidgetId(old, -(i + 1), now) }
        newIds.forEachIndexed { i, new -> widgetDao.remapAppWidgetId(-(i + 1), new, now) }
        Timber.i("restored %d widget ids", oldIds.size)
    }

    /**
     * After a restore and in the daily worker: ACTIVE rows for widgets the launcher no longer has
     * become ORPHANED; ORPHANED rows that are live again become ACTIVE (a launcher glitch, 01 §5).
     * Rows already ORPHANED keep their time (#148), so [purgeOrphans] can see how long they have
     * been orphaned.
     */
    suspend fun reconcile(liveIds: Set<Int>) = transaction {
        val all = widgetDao.allAppWidgetIds()
        val stale = widgetDao.idsWithStatusBefore(WidgetStatus.ACTIVE, Long.MAX_VALUE)
            .filterNot { it in liveIds }
        val live = all.filter { it in liveIds }
        val now = time.now()
        if (stale.isNotEmpty()) widgetDao.setStatus(stale, WidgetStatus.ORPHANED, now)
        val revived = widgetDao.idsWithStatusBefore(WidgetStatus.ORPHANED, Long.MAX_VALUE).filter {
            it in
                live
        }
        if (revived.isNotEmpty()) widgetDao.setStatus(revived, WidgetStatus.ACTIVE, now)
        Timber.i("reconcile: %d orphaned, %d revived", stale.size, revived.size)
    }

    /** Daily worker: ids of ACTIVE rows (the worker skips reconcile when the launcher has none). */
    suspend fun activeIds(): List<Int> =
        widgetDao.idsWithStatusBefore(WidgetStatus.ACTIVE, Long.MAX_VALUE)

    /** Daily worker: deletes expired pending placements. Returns how many. */
    suspend fun purgeExpiredPending(): Int {
        val purged = pendingDao.purgeExpired(time.now())
        Timber.d("expired pending purged: %d", purged)
        return purged
    }

    /** Daily worker: [purgeOrphans] for rows ORPHANED longer than [ageMillis]. */
    suspend fun purgeOrphansOlderThan(ageMillis: Long): List<String> =
        purgeOrphans(before = time.now() - ageMillis)

    /**
     * Later pass (DATABASE_DESIGN §3.5): deletes rows still ORPHANED since before [before].
     * Returns file paths the caller deletes from disk.
     */
    suspend fun purgeOrphans(before: Long): List<String> = transaction {
        val ids = widgetDao.idsWithStatusBefore(WidgetStatus.ORPHANED, before)
        val paths = if (ids.isEmpty()) emptyList() else widgetDao.filePathsForAppWidgetIds(ids)
        if (ids.isNotEmpty()) widgetDao.deleteByAppWidgetIds(ids)
        Timber.i("purged %d orphaned widgets", ids.size)
        paths
    }

    @Suppress("LongParameterList") // Mirrors the stored columns one to one.
    private suspend fun insert(
        appWidgetId: Int,
        providerKey: String,
        sizeClass: String,
        definitionId: String,
        fabricJson: String,
        configJson: String
    ): Long {
        val now = time.now()
        val id = widgetDao.insertInstance(
            WidgetInstanceEntity(
                appWidgetId = appWidgetId,
                definitionId = definitionId,
                providerKey = providerKey,
                sizeClass = sizeClass,
                createdAt = now,
                updatedAt = now
            )
        )
        widgetDao.upsertConfig(
            WidgetConfigEntity(id, WidgetConfig.CURRENT_CONFIG_VERSION, fabricJson, configJson, now)
        )
        Timber.v("insert instance %d for appWidgetId=%d", id, appWidgetId)
        return id
    }
}
