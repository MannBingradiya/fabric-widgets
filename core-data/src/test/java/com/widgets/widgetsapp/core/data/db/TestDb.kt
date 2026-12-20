package com.widgets.widgetsapp.core.data.db

import androidx.room.Room
import org.robolectric.RuntimeEnvironment

/** In-memory database for Robolectric tests. */
fun inMemoryDb(): FabricDatabase =
    Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), FabricDatabase::class.java)
        .allowMainThreadQueries()
        .build()

fun instance(appWidgetId: Int, provider: String = "clock", now: Long = 0L) = WidgetInstanceEntity(
    appWidgetId = appWidgetId,
    definitionId = "clock-an0",
    providerKey = provider,
    sizeClass = "2x2",
    createdAt = now,
    updatedAt = now
)

fun pending(
    provider: String = "clock",
    definition: String = "clock-an0",
    createdAt: Long,
    expiresAt: Long
) = PendingPlacementEntity(
    providerKey = provider,
    definitionId = definition,
    fabricJson = """{"material":"LINEN"}""",
    configJson = """{"widgetId":"$definition"}""",
    createdAt = createdAt,
    expiresAt = expiresAt
)
