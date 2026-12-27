package com.widgets.widgetsapp.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** DAOs (DATABASE_DESIGN §3.2). Multi-step writes go through `WidgetRepository` transactions. */
@Suppress("TooManyFunctions") // One DAO per table group, as in DATABASE_DESIGN §3.2.
@Dao
interface WidgetDao {
    @Insert
    suspend fun insertInstance(e: WidgetInstanceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfig(e: WidgetConfigEntity)

    @Transaction
    @Query("SELECT * FROM widget_instance WHERE appWidgetId = :appWidgetId")
    suspend fun instanceWithConfig(appWidgetId: Int): InstanceWithConfig?

    @Transaction
    @Query("SELECT * FROM widget_instance WHERE appWidgetId = :appWidgetId")
    fun observeInstanceWithConfig(appWidgetId: Int): Flow<InstanceWithConfig?>

    @Query("SELECT appWidgetId FROM widget_instance")
    suspend fun allAppWidgetIds(): List<Int>

    @Query("SELECT COUNT(*) FROM widget_instance WHERE providerKey = :providerKey")
    suspend fun countForProvider(providerKey: String): Int

    @Query(
        "SELECT path FROM instance_file WHERE instanceId IN " +
            "(SELECT instanceId FROM widget_instance WHERE appWidgetId IN (:ids))"
    )
    suspend fun filePathsForAppWidgetIds(ids: List<Int>): List<String>

    @Query("DELETE FROM widget_instance WHERE appWidgetId IN (:ids)")
    suspend fun deleteByAppWidgetIds(ids: List<Int>)

    @Query(
        "UPDATE widget_instance SET appWidgetId = :newId, updatedAt = :now WHERE appWidgetId = :oldId"
    )
    suspend fun remapAppWidgetId(oldId: Int, newId: Int, now: Long): Int

    @Query(
        "UPDATE widget_instance SET status = :status, updatedAt = :now WHERE appWidgetId IN (:ids)"
    )
    suspend fun setStatus(ids: List<Int>, status: String, now: Long)

    @Query("SELECT appWidgetId FROM widget_instance WHERE status = :status AND updatedAt < :before")
    suspend fun idsWithStatusBefore(status: String, before: Long): List<Int>

    @Insert
    suspend fun insertFile(e: InstanceFileEntity): Long

    @Query("SELECT * FROM instance_file WHERE instanceId = :instanceId")
    suspend fun filesFor(instanceId: Long): List<InstanceFileEntity>

    @Query("SELECT * FROM widget_config WHERE instanceId = :instanceId")
    suspend fun configFor(instanceId: Long): WidgetConfigEntity?
}

@Dao
interface PendingDao {
    @Insert
    suspend fun insert(e: PendingPlacementEntity): Long

    /** Newest fresh row for the provider (01 §5 step 4); ties broken by the later insert. */
    @Query(
        "SELECT * FROM pending_placement WHERE providerKey = :providerKey AND expiresAt > :now " +
            "ORDER BY createdAt DESC, id DESC LIMIT 1"
    )
    suspend fun freshForProvider(providerKey: String, now: Long): PendingPlacementEntity?

    @Query("DELETE FROM pending_placement WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM pending_placement WHERE expiresAt <= :now")
    suspend fun purgeExpired(now: Long): Int
}

@Dao
interface FavoriteDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(e: FavoriteEntity): Long

    @Query("DELETE FROM favorite WHERE type = :type AND targetId = :targetId")
    suspend fun remove(type: String, targetId: String)

    @Query("SELECT * FROM favorite WHERE type = :type ORDER BY createdAt DESC")
    fun observe(type: String): Flow<List<FavoriteEntity>>
}

@Dao
interface PresetDao {
    @Insert
    suspend fun insert(e: UserPresetEntity): Long

    @Query("SELECT * FROM user_preset ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<UserPresetEntity>>

    @Query("SELECT * FROM user_preset WHERE id = :id")
    suspend fun byId(id: Long): UserPresetEntity?

    @Query("DELETE FROM user_preset WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface WeatherDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(e: WeatherSnapshotEntity)

    @Query("SELECT * FROM weather_snapshot WHERE locationKey = :key")
    suspend fun get(key: String): WeatherSnapshotEntity?

    @Query("DELETE FROM weather_snapshot WHERE fetchedAt < :olderThan")
    suspend fun purgeOlderThan(olderThan: Long): Int
}
