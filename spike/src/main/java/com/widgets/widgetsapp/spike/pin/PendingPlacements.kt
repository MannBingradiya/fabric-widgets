package com.widgets.widgetsapp.spike.pin

import timber.log.Timber

/** One saved placement, as in the `pending_placement` table (01 §5, DATABASE_DESIGN), minus the JSON. */
data class PendingPlacement(
    val id: Long,
    val providerKey: String,
    val definitionId: String,
    val createdAt: Long,
    val expiresAt: Long
)

/**
 * Spike S4 stand-in for the Room `pending_placement` table: in memory, so a process death between the
 * pin request and `ConfigureActivity` loses the row (the real table does not). Same rules as
 * `PendingDao`: fresh means `expiresAt > now`; the claim returns the newest fresh row for the provider
 * and consumes it, so a second claim gets nothing (quick-pick path).
 */
class PendingPlacements(private val clock: () -> Long, private val ttlMs: Long = TTL_MS) {
    private val rows = mutableListOf<PendingPlacement>()
    private var nextId = 1L

    @Synchronized
    fun save(providerKey: String, definitionId: String): PendingPlacement {
        val now = clock()
        val row = PendingPlacement(nextId++, providerKey, definitionId, now, now + ttlMs)
        rows += row
        Timber.d("pending save id=%d provider=%s definition=%s", row.id, providerKey, definitionId)
        return row
    }

    @Synchronized
    fun claim(providerKey: String): PendingPlacement? {
        val now = clock()
        val row = rows
            .filter { it.providerKey == providerKey && it.expiresAt > now }
            .maxWithOrNull(compareBy<PendingPlacement> { it.createdAt }.thenBy { it.id })
        if (row == null) {
            Timber.d("pending claim provider=%s: none fresh (quick-pick)", providerKey)
            return null
        }
        rows.remove(row)
        Timber.d("pending claim provider=%s: id=%d", providerKey, row.id)
        return row
    }

    /** Daily-maintenance equivalent: drops expired rows, returns how many. */
    @Synchronized
    fun purgeExpired(): Int {
        val now = clock()
        val before = rows.size
        rows.removeAll { it.expiresAt <= now }
        val purged = before - rows.size
        Timber.d("pending purge: %d removed", purged)
        return purged
    }

    companion object {
        /** 2 minutes (01 §5 step 2). */
        const val TTL_MS = 120_000L
    }
}
