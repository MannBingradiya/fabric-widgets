package com.widgets.widgetsapp.core.data.repo

import com.widgets.widgetsapp.core.data.db.FabricDatabase
import com.widgets.widgetsapp.core.data.db.FileKind
import com.widgets.widgetsapp.core.data.db.InstanceFileEntity
import com.widgets.widgetsapp.core.data.db.WidgetStatus
import com.widgets.widgetsapp.core.data.db.inMemoryDb
import com.widgets.widgetsapp.core.data.db.pending
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetRepositoryTest {
    private lateinit var db: FabricDatabase
    private lateinit var repo: WidgetRepository
    private var now = 1_000L

    @Before
    fun open() {
        db = inMemoryDb()
        repo = WidgetRepository(db, db.widgetDao(), db.pendingDao()) { now }
    }

    @After
    fun close() = db.close()

    private fun status(id: Int) = runBlocking {
        db.widgetDao().instanceWithConfig(id)?.instance?.status
    }

    @Test
    fun createFromPendingConsumesTheRowAndIsIdempotent() = runBlocking {
        repo.savePending(pending(createdAt = now, expiresAt = now + 120_000))
        val first = repo.createFromPending(7, "clock", "2x2")
        assertEquals("clock-an0", first?.instance?.definitionId)
        assertEquals("""{"material":"LINEN"}""", first?.config?.fabricJson)
        assertNull(db.pendingDao().freshForProvider("clock", now))

        repo.savePending(pending(definition = "second", createdAt = now, expiresAt = now + 120_000))
        val again = repo.createFromPending(7, "clock", "2x2")
        assertEquals(first?.instance?.instanceId, again?.instance?.instanceId)
        assertEquals("second", db.pendingDao().freshForProvider("clock", now)?.definitionId)
    }

    @Test
    fun savePendingPurgesExpiredRowsAndKeepsFreshOnes() = runBlocking {
        db.pendingDao().insert(pending(provider = "old", createdAt = 0, expiresAt = now))
        repo.savePending(pending(createdAt = now, expiresAt = now + 1))
        assertEquals(0, db.pendingDao().purgeExpired(now))
        assertNotNull(db.pendingDao().freshForProvider("clock", now))
    }

    @Test
    fun instanceReadsTheClaimedRowOrNull() = runBlocking {
        assertNull(repo.instance(5))
        repo.createFromChoice(5, "clock", "2x2", "clock-an0", "{}", "{}")
        assertEquals("clock-an0", repo.instance(5)?.instance?.definitionId)
        assertEquals("{}", repo.instance(5)?.config?.fabricJson)
    }

    @Test
    fun createFromPendingWithoutFreshRowReturnsNull() = runBlocking {
        repo.savePending(pending(createdAt = 0, expiresAt = now))
        assertNull(repo.createFromPending(7, "clock", "2x2"))
        assertNull(db.widgetDao().instanceWithConfig(7))
    }

    @Test
    fun createFromChoiceAndSaveConfig() = runBlocking {
        repo.createFromChoice(9, "clock", "2x2", "clock-an0", "{}", """{"widgetId":"clock-an0"}""")
        now = 2_000
        assertTrue(repo.saveConfig(9, """{"material":"DENIM"}""", "{}"))
        val saved = db.widgetDao().instanceWithConfig(9)?.config
        assertEquals("""{"material":"DENIM"}""", saved?.fabricJson)
        assertEquals(2_000L, saved?.updatedAt)
        assertFalse(repo.saveConfig(404, "{}", "{}"))
    }

    @Test
    fun onDeletedReturnsFilePathsAndRemovesRows() = runBlocking {
        val id = repo.createFromChoice(9, "clock", "2x2", "clock-an0", "{}", "{}")
        db.widgetDao().insertFile(
            InstanceFileEntity(
                instanceId = id,
                kind = FileKind.BAKED_BITMAP,
                path = "b.png",
                bytes = 1
            )
        )
        assertEquals(listOf("b.png"), repo.onDeleted(listOf(9)))
        assertNull(db.widgetDao().instanceWithConfig(9))
        assertNull(db.widgetDao().configFor(id))
    }

    @Test
    fun onRestoredRemapsEvenWhenIdsOverlap() = runBlocking {
        repo.createFromChoice(1, "clock", "2x2", "a", "{}", "{}")
        repo.createFromChoice(2, "clock", "2x2", "b", "{}", "{}")
        repo.onRestored(intArrayOf(1, 2), intArrayOf(2, 3))
        assertEquals("a", db.widgetDao().instanceWithConfig(2)?.instance?.definitionId)
        assertEquals("b", db.widgetDao().instanceWithConfig(3)?.instance?.definitionId)
        assertNull(db.widgetDao().instanceWithConfig(1))
        assertNotNull(db.widgetDao().instanceWithConfig(3)?.config)
    }

    @Test
    fun reconcileOrphansAndRevives() = runBlocking {
        repo.createFromChoice(1, "clock", "2x2", "a", "{}", "{}")
        repo.createFromChoice(2, "clock", "2x2", "b", "{}", "{}")
        repo.reconcile(setOf(1))
        assertEquals(WidgetStatus.ACTIVE, status(1))
        assertEquals(WidgetStatus.ORPHANED, status(2))
        repo.reconcile(setOf(1, 2))
        assertEquals(WidgetStatus.ACTIVE, status(2))
    }

    @Test
    fun reconcileKeepsTheOrphanTimeSoDailyRunsCanPurge() = runBlocking {
        repo.createFromChoice(1, "clock", "2x2", "a", "{}", "{}")
        repo.createFromChoice(2, "clock", "2x2", "b", "{}", "{}")
        repo.reconcile(setOf(2)) // 1 orphaned at 1_000
        now += DAY
        repo.reconcile(setOf(2)) // a day later: 1 must keep its first time
        assertEquals(listOf(2), repo.activeIds())
        assertTrue(repo.purgeOrphansOlderThan(2 * DAY).isEmpty())
        now += DAY
        repo.purgeOrphansOlderThan(2 * DAY - 1)
        assertNull(db.widgetDao().instanceWithConfig(1))
        assertNotNull(db.widgetDao().instanceWithConfig(2))
    }

    @Test
    fun purgeExpiredPendingKeepsFreshRows() = runBlocking {
        repo.savePending(pending(createdAt = now, expiresAt = now + 120_000))
        repo.savePending(pending(definition = "late", createdAt = now, expiresAt = now + 600_000))
        now += 300_000
        assertEquals(1, repo.purgeExpiredPending())
        assertEquals("late", db.pendingDao().freshForProvider("clock", now)?.definitionId)
    }

    @Test
    fun purgeOrphansDeletesOnlyOldOrphans() = runBlocking {
        val id = repo.createFromChoice(1, "clock", "2x2", "a", "{}", "{}")
        db.widgetDao().insertFile(
            InstanceFileEntity(instanceId = id, kind = FileKind.OTHER, path = "c.bin", bytes = 1)
        )
        repo.createFromChoice(2, "clock", "2x2", "b", "{}", "{}")
        repo.reconcile(setOf(2))
        assertTrue(repo.purgeOrphans(before = now).isEmpty())
        assertEquals(listOf("c.bin"), repo.purgeOrphans(before = now + 1))
        assertNull(db.widgetDao().instanceWithConfig(1))
        assertNotNull(db.widgetDao().instanceWithConfig(2))
    }

    private companion object {
        const val DAY = 86_400_000L
    }
}
