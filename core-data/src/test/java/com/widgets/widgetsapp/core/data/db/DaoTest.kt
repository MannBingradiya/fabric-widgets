package com.widgets.widgetsapp.core.data.db

import android.database.sqlite.SQLiteConstraintException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DaoTest {
    private lateinit var db: FabricDatabase
    private val widgets get() = db.widgetDao()
    private val pendings get() = db.pendingDao()

    @Before
    fun open() {
        db = inMemoryDb()
    }

    @After
    fun close() = db.close()

    @Test
    fun appWidgetIdIsUnique() = runBlocking {
        widgets.insertInstance(instance(7))
        assertThrows(SQLiteConstraintException::class.java) {
            runBlocking { widgets.insertInstance(instance(7)) }
        }
        Unit
    }

    @Test
    fun deletingInstanceCascadesToConfigAndFiles() = runBlocking {
        val id = widgets.insertInstance(instance(7))
        widgets.upsertConfig(WidgetConfigEntity(id, 1, "{}", "{}", 0))
        widgets.insertFile(
            InstanceFileEntity(
                instanceId = id,
                kind = FileKind.BAKED_BITMAP,
                path = "a.png",
                bytes = 10
            )
        )
        assertEquals(listOf("a.png"), widgets.filePathsForAppWidgetIds(listOf(7)))
        widgets.deleteByAppWidgetIds(listOf(7))
        assertNull(widgets.configFor(id))
        assertTrue(widgets.filesFor(id).isEmpty())
    }

    @Test
    fun remapKeepsConfig() = runBlocking {
        val id = widgets.insertInstance(instance(7))
        widgets.upsertConfig(WidgetConfigEntity(id, 1, "{}", """{"widgetId":"x"}""", 0))
        assertEquals(1, widgets.remapAppWidgetId(7, 70, 5))
        val moved = widgets.instanceWithConfig(70)
        assertEquals("""{"widgetId":"x"}""", moved?.config?.configJson)
        assertEquals(5L, moved?.instance?.updatedAt)
        assertNull(widgets.instanceWithConfig(7))
    }

    @Test
    fun observeAndCountForProvider() = runBlocking {
        widgets.insertInstance(instance(1, provider = "clock"))
        widgets.insertInstance(instance(2, provider = "weather"))
        assertEquals(1, widgets.countForProvider("clock"))
        assertEquals("weather", widgets.observeInstanceWithConfig(2).first()?.instance?.providerKey)
        assertEquals(setOf(1, 2), widgets.allAppWidgetIds().toSet())
    }

    @Test
    fun expiredPendingIsIgnored() = runBlocking {
        pendings.insert(pending(createdAt = 0, expiresAt = 100))
        assertNull(pendings.freshForProvider("clock", now = 100))
        assertEquals("clock-an0", pendings.freshForProvider("clock", now = 99)?.definitionId)
    }

    @Test
    fun newestFreshPendingWinsAndOtherProvidersAreIgnored() = runBlocking {
        pendings.insert(pending(definition = "old", createdAt = 1, expiresAt = 1000))
        pendings.insert(pending(definition = "new", createdAt = 2, expiresAt = 1000))
        pendings.insert(
            pending(provider = "weather", definition = "wx", createdAt = 3, expiresAt = 1000)
        )
        assertEquals("new", pendings.freshForProvider("clock", now = 10)?.definitionId)
    }

    @Test
    fun purgeExpiredRemovesOnlyExpired() = runBlocking {
        pendings.insert(pending(createdAt = 0, expiresAt = 100))
        val keep = pendings.insert(pending(createdAt = 0, expiresAt = 200))
        assertEquals(1, pendings.purgeExpired(now = 100))
        assertEquals(keep, pendings.freshForProvider("clock", now = 150)?.id)
        pendings.delete(keep)
        assertNull(pendings.freshForProvider("clock", now = 150))
    }

    @Test
    fun favoriteIsUniquePerTypeAndTarget() = runBlocking {
        val favorites = db.favoriteDao()
        assertTrue(
            favorites.add(
                FavoriteEntity(type = FavoriteType.WIDGET, targetId = "clock-an0", createdAt = 1)
            ) >
                0
        )
        assertEquals(
            -1L,
            favorites.add(
                FavoriteEntity(type = FavoriteType.WIDGET, targetId = "clock-an0", createdAt = 2)
            )
        )
        assertEquals(1, favorites.observe(FavoriteType.WIDGET).first().size)
        favorites.remove(FavoriteType.WIDGET, "clock-an0")
        assertTrue(favorites.observe(FavoriteType.WIDGET).first().isEmpty())
    }

    @Test
    fun presetsInsertListDelete() = runBlocking {
        val presets = db.presetDao()
        val id = presets.insert(
            UserPresetEntity(name = "Mine", material = "LINEN", fabricJson = "{}", createdAt = 1)
        )
        assertEquals("Mine", presets.observeAll().first().single().name)
        assertEquals("Mine", presets.byId(id)?.name)
        presets.delete(id)
        assertTrue(presets.observeAll().first().isEmpty())
        assertNull(presets.byId(id))
    }

    @Test
    fun weatherUpsertAndPurge() = runBlocking {
        val weather = db.weatherDao()
        weather.upsert(WeatherSnapshotEntity("51.5,-0.1", "{}", fetchedAt = 10, ttlSeconds = 1200))
        weather.upsert(
            WeatherSnapshotEntity("51.5,-0.1", """{"t":1}""", fetchedAt = 20, ttlSeconds = 1200)
        )
        assertEquals("""{"t":1}""", weather.get("51.5,-0.1")?.json)
        assertEquals(0, weather.purgeOlderThan(20))
        assertEquals(1, weather.purgeOlderThan(21))
        assertNull(weather.get("51.5,-0.1"))
    }
}
