package com.widgets.widgetsapp.core.data.library

import com.widgets.widgetsapp.core.data.db.FabricDatabase
import com.widgets.widgetsapp.core.data.db.UserPresetEntity
import com.widgets.widgetsapp.core.data.db.inMemoryDb
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomLibraryRepositoryTest {
    private val db: FabricDatabase = inMemoryDb()
    private var now = 1L
    private val library = RoomLibraryRepository(db.favoriteDao(), db.presetDao()) { now }

    @After
    fun close() = db.close()

    private fun row(name: String, material: String, createdAt: Long) =
        UserPresetEntity(name = name, material = material, fabricJson = "{}", createdAt = createdAt)

    @Test
    fun favouritesToggleNewestFirst(): Unit = runBlocking {
        library.setFavourite("clock-an0", true)
        now = 2
        library.setFavourite("bat-bat0", true)
        library.setFavourite("clock-an0", true) // already there: kept, not moved
        assertEquals(listOf("bat-bat0", "clock-an0"), library.favouriteWidgets.first())
        library.setFavourite("bat-bat0", false)
        assertEquals(listOf("clock-an0"), library.favouriteWidgets.first())
    }

    @Test
    fun presetsListReadAndDelete(): Unit = runBlocking {
        val presets = db.presetDao()
        val old = presets.insert(row("Old", "LINEN", createdAt = 1))
        val new = presets.insert(row("New", "DENIM", createdAt = 2))
        assertEquals(listOf(new, old), library.presets.first().map { it.id })
        val read = checkNotNull(library.preset(new))
        assertEquals(SavedPreset(new, "New", "DENIM", "{}", 2), read)
        library.deletePreset(new)
        assertNull(library.preset(new))
        library.deletePreset(old)
        assertTrue(library.presets.first().isEmpty())
    }

    @Test
    fun savePresetStoresTheLookWithTheTime(): Unit = runBlocking {
        now = 5
        val json = """{"preset":"pearl"}"""
        val id = library.savePreset("My Pearl", "LINEN", json)
        assertEquals(SavedPreset(id, "My Pearl", "LINEN", json, 5), library.preset(id))
    }
}
