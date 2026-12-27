package com.widgets.widgetsapp.widgets.lifecycle

import androidx.room.Room
import androidx.work.Configuration
import androidx.work.Data
import androidx.work.WorkManager
import com.widgets.widgetsapp.core.data.db.FabricDatabase
import com.widgets.widgetsapp.core.data.db.WidgetStatus
import com.widgets.widgetsapp.core.data.repo.WidgetRepository
import com.widgets.widgetsapp.core.fabric.engine.FabricEngine
import com.widgets.widgetsapp.core.fabric.engine.FabricRenderer
import com.widgets.widgetsapp.widgets.clock.ClockAnalogProvider
import com.widgets.widgetsapp.widgets.di.WidgetEntryPoint
import com.widgets.widgetsapp.widgets.pin.PinClaimer
import com.widgets.widgetsapp.widgets.provider.WidgetProviders
import java.util.concurrent.Executors
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The worker's job run directly (Robolectric has no job scheduler), and the receiver queuing it
 * through a real WorkManager (no work-testing library).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetLifecycleWorkerTest {
    private val app = RuntimeEnvironment.getApplication()
    private val db = Room.inMemoryDatabaseBuilder(app, FabricDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private val repo = WidgetRepository(db, db.widgetDao(), db.pendingDao()) { 1_000L }

    @After
    fun close() {
        WidgetEntryPoint.override = null
        db.close()
    }

    @Test
    fun workDeletesAndRestoresThroughTheRepository() = runBlocking {
        WidgetEntryPoint.override = object : WidgetEntryPoint {
            override fun repository() = repo
            override fun renderer() = FabricRenderer(FabricEngine())
            override fun pinClaimer() =
                PinClaimer(repo, { _, _ -> }) { _, _ -> WidgetProviders.ANALOG }
        }
        repo.createFromChoice(1, "p", "2x2", "clock-an0", "{}", "{}")
        repo.createFromChoice(2, "p", "2x2", "clock-an0", "{}", "{}")

        WidgetLifecycleWorker.handle(
            app,
            WidgetLifecycleWorker.restoredData(intArrayOf(1, 2), intArrayOf(11, 12))
        )
        // The test launcher has no live widgets, so both remapped rows become orphaned.
        assertEquals(WidgetStatus.ORPHANED, repo.instance(11)?.instance?.status)
        assertNull(repo.instance(1))

        WidgetLifecycleWorker.handle(app, WidgetLifecycleWorker.deletedData(intArrayOf(11)))
        assertNull(repo.instance(11))
        assertEquals(WidgetStatus.ORPHANED, repo.instance(12)?.instance?.status)

        WidgetLifecycleWorker.handle(app, Data.EMPTY)
        assertEquals(WidgetStatus.ORPHANED, repo.instance(12)?.instance?.status)
        assertTrue(WidgetLifecycleWorker.liveIds(app).isEmpty())
    }

    @Test
    fun receiverQueuesOneWorkerPerEvent() {
        val background = Executors.newSingleThreadExecutor()
        if (!WorkManager.isInitialized()) {
            WorkManager.initialize(
                app,
                Configuration.Builder().setExecutor(background).setTaskExecutor(background).build()
            )
        }
        val wm = WorkManager.getInstance(app)
        val tag = WidgetLifecycleWorker::class.java.name
        val before = wm.getWorkInfosByTag(tag).get().size
        val provider = ClockAnalogProvider()
        provider.onRestored(app, intArrayOf(1), intArrayOf(2))
        // Outside a real broadcast Glance's own goAsync() part fails; ours is queued first.
        runCatching { provider.onDeleted(app, intArrayOf(2)) }
        assertEquals(before + 2, wm.getWorkInfosByTag(tag).get().size)
    }
}
