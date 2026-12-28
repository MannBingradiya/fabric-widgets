package com.widgets.widgetsapp.widgets.lifecycle

import androidx.room.Room
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.widgets.widgetsapp.core.data.db.FabricDatabase
import com.widgets.widgetsapp.core.data.db.FileKind
import com.widgets.widgetsapp.core.data.db.InstanceFileEntity
import com.widgets.widgetsapp.core.data.db.PendingPlacementEntity
import com.widgets.widgetsapp.core.data.db.WeatherSnapshotEntity
import com.widgets.widgetsapp.core.data.db.WidgetStatus
import com.widgets.widgetsapp.core.data.repo.WeatherRepository
import com.widgets.widgetsapp.core.data.repo.WidgetRepository
import com.widgets.widgetsapp.core.fabric.engine.FabricEngine
import com.widgets.widgetsapp.core.fabric.engine.FabricRenderer
import com.widgets.widgetsapp.widgets.di.WidgetEntryPoint
import com.widgets.widgetsapp.widgets.pin.PinClaimer
import com.widgets.widgetsapp.widgets.provider.WidgetProviders
import com.widgets.widgetsapp.widgets.weather.FakeWeatherDeps
import com.widgets.widgetsapp.widgets.weather.WeatherEntryPoint
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** K1 daily maintenance (#148): the pass itself, the glitch guard, and the scheduling. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MaintenanceTest {
    private val app = RuntimeEnvironment.getApplication()
    private val db = Room.inMemoryDatabaseBuilder(app, FabricDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private var now = 1_000L
    private val repo = WidgetRepository(db, db.widgetDao(), db.pendingDao()) { now }
    private val lifecycle =
        WidgetLifecycle(repo, FabricRenderer(FabricEngine()), listOf(app.filesDir))

    @After
    fun close() {
        WidgetEntryPoint.override = null
        WeatherEntryPoint.override = null
        db.close()
    }

    private suspend fun pending(expiresAt: Long) = db.pendingDao().insert(
        PendingPlacementEntity(
            providerKey = "p",
            definitionId = "clock-an0",
            fabricJson = "{}",
            configJson = "{}",
            createdAt = now,
            expiresAt = expiresAt
        )
    )

    private suspend fun file(instanceId: Long, file: File) = db.widgetDao().insertFile(
        InstanceFileEntity(
            instanceId = instanceId,
            kind = FileKind.OTHER,
            path = file.path,
            bytes = 1
        )
    )

    @Test
    fun aLostWidgetIsOrphanedThenDeletedAfterTheGracePeriod() = runBlocking {
        pending(expiresAt = now + 1)
        pending(expiresAt = now + WidgetLifecycle.ORPHAN_GRACE_MILLIS * 2)
        val lost = repo.createFromChoice(1, "p", "2x2", "clock-an0", "{}", "{}")
        repo.createFromChoice(2, "p", "2x2", "clock-an0", "{}", "{}")
        val inside = File(app.filesDir, "lost.bin").apply { writeText("x") }
        val outside = File.createTempFile("outside", ".bin").apply { deleteOnExit() }
        file(lost, inside)
        file(lost, outside)

        now += 10
        val first = lifecycle.maintain(liveIds = setOf(2))
        assertEquals(1, first.pendingPurged)
        assertTrue(first.reconciled)
        assertEquals(0, first.orphanFiles)
        assertEquals(WidgetStatus.ORPHANED, repo.instance(1)?.instance?.status)

        now += WidgetLifecycle.ORPHAN_GRACE_MILLIS / 2
        assertEquals(0, lifecycle.maintain(setOf(2)).orphanFiles) // still in grace
        assertNotNull(repo.instance(1))

        now += WidgetLifecycle.ORPHAN_GRACE_MILLIS
        val last = lifecycle.maintain(setOf(2))
        assertEquals(2, last.orphanFiles)
        assertEquals(1, last.filesRemoved)
        assertNull(repo.instance(1))
        assertFalse(inside.exists())
        assertTrue(outside.exists())
        assertEquals(WidgetStatus.ACTIVE, repo.instance(2)?.instance?.status)
    }

    @Test
    fun aWidgetSeenAgainIsRevivedAndKept() = runBlocking {
        repo.createFromChoice(1, "p", "2x2", "clock-an0", "{}", "{}")
        repo.createFromChoice(2, "p", "2x2", "clock-an0", "{}", "{}")
        lifecycle.maintain(setOf(2))
        now += WidgetLifecycle.ORPHAN_GRACE_MILLIS / 2
        lifecycle.maintain(setOf(1, 2))
        now += WidgetLifecycle.ORPHAN_GRACE_MILLIS * 2
        lifecycle.maintain(setOf(1, 2))
        assertEquals(WidgetStatus.ACTIVE, repo.instance(1)?.instance?.status)
    }

    @Test
    fun anEmptyLauncherListWithActiveRowsSkipsReconcile() = runBlocking {
        repo.createFromChoice(1, "p", "2x2", "clock-an0", "{}", "{}")
        val result = lifecycle.maintain(emptySet())
        assertFalse(result.reconciled)
        assertEquals(WidgetStatus.ACTIVE, repo.instance(1)?.instance?.status)
    }

    @Test
    fun anEmptyDatabaseReconcilesNormally() = runBlocking {
        assertTrue(lifecycle.maintain(emptySet()).reconciled)
    }

    @Test
    fun theWorkRunsThroughTheEntryPoint() = runBlocking {
        WidgetEntryPoint.override = object : WidgetEntryPoint {
            override fun repository() = repo
            override fun renderer() = FabricRenderer(FabricEngine())
            override fun pinClaimer() =
                PinClaimer(repo, { _, _ -> }) { _, _ -> WidgetProviders.ANALOG }
        }
        WeatherEntryPoint.override = FakeWeatherDeps(db, now = now)
        val old = WeatherSnapshotEntity("0.0,0.0", "{}", now, 60)
        db.weatherDao().upsert(old)
        now += WeatherRepository.MAX_AGE_MILLIS + 1
        (WeatherEntryPoint.override as FakeWeatherDeps).now = now
        repo.createFromChoice(1, "p", "2x2", "clock-an0", "{}", "{}")
        // The test launcher has no widgets: the glitch guard keeps the row active.
        assertFalse(MaintenanceWork.run(app).reconciled)
        assertEquals(WidgetStatus.ACTIVE, repo.instance(1)?.instance?.status)
        assertNull(db.weatherDao().get("0.0,0.0")) // weather older than 7 days is purged (#154)
    }

    @Test
    fun theDailyWorkIsQueuedOnceWithItsConstraint() {
        val request = MaintenanceWork.request()
        assertEquals(TimeUnit.HOURS.toMillis(24), request.workSpec.intervalDuration)
        assertTrue(request.workSpec.constraints.requiresBatteryNotLow())
        val background = Executors.newSingleThreadExecutor()
        if (!WorkManager.isInitialized()) {
            WorkManager.initialize(
                app,
                Configuration.Builder().setExecutor(background).setTaskExecutor(background).build()
            )
        }
        MaintenanceWork.schedule(app)
        MaintenanceWork.schedule(app)
        val infos = WorkManager.getInstance(app)
            .getWorkInfosForUniqueWork(MaintenanceWork.UNIQUE_NAME)
            .get()
        assertEquals(1, infos.count { it.state == WorkInfo.State.ENQUEUED })
    }
}
