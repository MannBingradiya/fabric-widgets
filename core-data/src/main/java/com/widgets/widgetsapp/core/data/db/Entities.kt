package com.widgets.widgetsapp.core.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/** Room v1 entities (DATABASE_DESIGN §2.1, §3.1). Time columns are UTC epoch milliseconds. */

/** `widget_instance.status` values. */
object WidgetStatus {
    const val ACTIVE = "ACTIVE"
    const val ORPHANED = "ORPHANED"
}

/** `instance_file.kind` values. */
object FileKind {
    const val BAKED_BITMAP = "BAKED_BITMAP"
    const val PHOTO = "PHOTO"
    const val OTHER = "OTHER"
}

/** `favorite.type` values. */
object FavoriteType {
    const val WIDGET = "WIDGET"
    const val WALLPAPER = "WALLPAPER"
    const val QUOTE = "QUOTE"
}

@Entity(
    tableName = "widget_instance",
    indices = [Index(value = ["appWidgetId"], unique = true), Index("definitionId")]
)
data class WidgetInstanceEntity(
    @PrimaryKey(autoGenerate = true) val instanceId: Long = 0,
    val appWidgetId: Int,
    val definitionId: String,
    val providerKey: String,
    val sizeClass: String,
    val status: String = WidgetStatus.ACTIVE,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "widget_config",
    foreignKeys = [
        ForeignKey(
            entity = WidgetInstanceEntity::class,
            parentColumns = ["instanceId"],
            childColumns = ["instanceId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class WidgetConfigEntity(
    @PrimaryKey val instanceId: Long,
    val schemaVersion: Int,
    val fabricJson: String,
    val configJson: String,
    val updatedAt: Long
)

@Entity(tableName = "pending_placement", indices = [Index("providerKey", "expiresAt")])
data class PendingPlacementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val providerKey: String,
    val definitionId: String,
    val fabricJson: String,
    val configJson: String,
    val createdAt: Long,
    val expiresAt: Long
)

@Entity(
    tableName = "instance_file",
    foreignKeys = [
        ForeignKey(
            entity = WidgetInstanceEntity::class,
            parentColumns = ["instanceId"],
            childColumns = ["instanceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("instanceId")]
)
data class InstanceFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val instanceId: Long,
    val kind: String,
    val path: String,
    val bytes: Long
)

@Entity(tableName = "user_preset")
data class UserPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val material: String,
    val fabricJson: String,
    val createdAt: Long
)

@Entity(tableName = "favorite", indices = [Index(value = ["type", "targetId"], unique = true)])
data class FavoriteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val targetId: String,
    val createdAt: Long
)

@Entity(tableName = "weather_snapshot")
data class WeatherSnapshotEntity(
    @PrimaryKey val locationKey: String,
    val json: String,
    val fetchedAt: Long,
    val ttlSeconds: Long
)

data class InstanceWithConfig(
    @Embedded val instance: WidgetInstanceEntity,
    @Relation(parentColumn = "instanceId", entityColumn = "instanceId")
    val config: WidgetConfigEntity?
)
