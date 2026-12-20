package com.widgets.widgetsapp.widgets.lifecycle

import androidx.room.Room
import com.widgets.widgetsapp.core.data.db.FabricDatabase
import com.widgets.widgetsapp.core.data.db.FileKind
import com.widgets.widgetsapp.core.data.db.InstanceFileEntity
import com.widgets.widgetsapp.core.data.db.WidgetStatus
import com.widgets.widgetsapp.core.data.repo.WidgetRepository
import com.widgets.widgetsapp.core.fabric.color.Appearance
import com.widgets.widgetsapp.core.fabric.color.ColorRequest
import com.widgets.widgetsapp.core.fabric.color.FabricPresets
import com.widgets.widgetsapp.core.fabric.engine.FabricEngine
import com.widgets.widgetsapp.core.fabric.engine.FabricRenderer
import com.widgets.widgetsapp.core.fabric.engine.FabricSpec
import java.io.File
import kotlinx.coroutines.Dispatchers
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
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetLifecycleTest {
    private val app = RuntimeEnvironment.getApplication()
    private lateinit var db: FabricDatabase
    private lateinit var repo: WidgetRepository
    private val renderer = FabricRenderer(FabricEngine(), 8_000_000, Dispatchers.Unconfined)
    private lateinit var lifecycle: WidgetLifecycle

    @Before
    fun open() {
        db = Room.inMemoryDatabaseBuilder(app, FabricDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = WidgetRepository(db, db.widgetDao(), db.pendingDao()) { 1_000L }
        lifecycle = WidgetLifecycle(repo, renderer, listOf(app.filesDir))
    }

    @After
    fun close() = db.close()

    private fun spec(key: String) =
        FabricSpec(ColorRequest(FabricPresets.ALL.first(), Appearance.LIGHT), 80, 80, 1f, key)

    @Test
    fun deleteRemovesRowsFilesInsideAppFoldersAndCachedBakes() = runBlocking {
        val instanceId = repo.createFromChoice(7, "p", "2x2", "clock-an0", "{}", "{}")
        val inside = File(app.filesDir, "w7.png").apply { writeText("x") }
        val outside = File.createTempFile("outside", ".png").apply { deleteOnExit() }
        val gone = File(app.filesDir, "missing.png")
        val escape = File(app.filesDir, "../escape.png").apply { writeText("x") }
        listOf(inside, outside, gone, escape).forEach {
            db.widgetDao().insertFile(
                InstanceFileEntity(
                    instanceId = instanceId,
                    kind = FileKind.BAKED_BITMAP,
                    path = it.path,
                    bytes = 1
                )
            )
        }
        renderer.bake(spec(instanceId.toString()))
        renderer.bake(spec("other"))

        lifecycle.deleted(intArrayOf(7, 404))

        assertNull(repo.instance(7))
        assertFalse(inside.exists())
        assertTrue(outside.exists())
        assertTrue(escape.exists())
        assertNull(renderer.cached(spec(instanceId.toString())))
        assertNotNull(renderer.cached(spec("other")))
    }

    @Test
    fun restoreRemapsIdsAndOrphansWidgetsTheLauncherLost() = runBlocking {
        repo.createFromChoice(1, "p", "2x2", "clock-an0", "{}", "{}")
        repo.createFromChoice(2, "p", "2x2", "clock-an0", "{}", "{}")
        lifecycle.restored(intArrayOf(1, 2), intArrayOf(11, 12), liveIds = setOf(11))
        assertEquals(WidgetStatus.ACTIVE, repo.instance(11)?.instance?.status)
        assertEquals(WidgetStatus.ORPHANED, repo.instance(12)?.instance?.status)
        assertNull(repo.instance(1))
    }
}
