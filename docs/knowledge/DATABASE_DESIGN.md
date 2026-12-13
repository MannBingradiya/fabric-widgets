# Fabric Widgets — Final Database Design and Implementation (v1.0)

Companion to `01_FINAL_SYSTEM_DESIGN.md` v1.2 (authoritative). Covers the on-device database (Room + DataStore) and the backend database (PostgreSQL or any JDBC database, via Flyway).

Labels: **[Proposal]** = my design choice, not taken from a file I could see. **[Verify]** = confirm against current docs. Library versions are not stated because I cannot verify current releases; pick them at project creation for API 36.

Scope rule: schema v1 contains only tables that v0.9/v1.0 actually use. Tier 2 tables arrive by migration 1 to 2 (§6). 01 v1.0 §7.2 column lists for `note/task/counter/countdown` were not visible to me, so their columns below are **[Proposal]** and must be diffed with that file.

---

## 1. Storage map

| Data | Store | Why |
|---|---|---|
| Widget instances and configs, pending placements, instance files | Room | Relational, transactional |
| User presets, favourites | Room | Queried, unique constraints |
| Weather snapshots | Room | Widgets read cache only |
| Theme/material/appearance, zoom, wallpaper adjustments, units, installId, entitlement cache, onboarding flag | DataStore (Preferences) | Small key-value |
| Baked bitmaps, fold/weave tiles | App cache directory (files) | Large, rebuildable |
| Purchase verifications | Backend database | Server-side only |

Widget definitions are bundled immutable JSON assets (03), not DB rows.

## 2. On-device schema (Room v1)

### 2.1 Tables

| Table | Columns | Keys / indexes |
|---|---|---|
| `widget_instance` | instanceId INTEGER PK autoincrement, appWidgetId INTEGER NOT NULL, definitionId TEXT NOT NULL, providerKey TEXT NOT NULL, sizeClass TEXT NOT NULL, status TEXT NOT NULL, createdAt INTEGER, updatedAt INTEGER | UNIQUE(appWidgetId); INDEX(definitionId) |
| `widget_config` | instanceId INTEGER PK, schemaVersion INTEGER, fabricJson TEXT, configJson TEXT, updatedAt INTEGER | FK instanceId to widget_instance ON DELETE CASCADE |
| `pending_placement` | id INTEGER PK autoincrement, providerKey TEXT, definitionId TEXT, fabricJson TEXT, configJson TEXT, createdAt INTEGER, expiresAt INTEGER | INDEX(providerKey, expiresAt) |
| `instance_file` | id INTEGER PK autoincrement, instanceId INTEGER, kind TEXT, path TEXT, bytes INTEGER | FK instanceId CASCADE; INDEX(instanceId) |
| `user_preset` | id INTEGER PK autoincrement, name TEXT, material TEXT, fabricJson TEXT, createdAt INTEGER | Pro feature |
| `favorite` | id INTEGER PK autoincrement, type TEXT, targetId TEXT, createdAt INTEGER | UNIQUE(type, targetId) |
| `weather_snapshot` | locationKey TEXT PK, json TEXT, fetchedAt INTEGER, ttlSeconds INTEGER | |

Time columns are UTC epoch milliseconds. `status` values: `ACTIVE`, `ORPHANED`. `favorite.type`: `WIDGET`, `WALLPAPER`, `QUOTE`. `instance_file.kind`: `BAKED_BITMAP`, `PHOTO`, `OTHER`.

JSON columns always contain a `schemaVersion` field; the row's `schemaVersion` column mirrors it for fast migration queries.

### 2.2 Entity relationship

```mermaid
erDiagram
  WIDGET_INSTANCE ||--|| WIDGET_CONFIG : has
  WIDGET_INSTANCE ||--o{ INSTANCE_FILE : owns
  PENDING_PLACEMENT {
    long id PK
    string providerKey
    string definitionId
    long expiresAt
  }
  WIDGET_INSTANCE {
    long instanceId PK
    int appWidgetId UK
    string definitionId
    string providerKey
    string sizeClass
    string status
  }
  WIDGET_CONFIG {
    long instanceId PK
    int schemaVersion
    string fabricJson
    string configJson
  }
  INSTANCE_FILE { long id PK long instanceId FK string kind string path }
  USER_PRESET { long id PK string name string material string fabricJson }
  FAVORITE { long id PK string type string targetId }
  WEATHER_SNAPSHOT { string locationKey PK string json long fetchedAt }
```

## 3. Implementation (Kotlin)

### 3.1 Entities

```kotlin
// core-data/src/main/kotlin/.../db/Entities.kt
import androidx.room.*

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
    val status: String = "ACTIVE",
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "widget_config",
    foreignKeys = [ForeignKey(
        entity = WidgetInstanceEntity::class,
        parentColumns = ["instanceId"], childColumns = ["instanceId"],
        onDelete = ForeignKey.CASCADE
    )]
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
    foreignKeys = [ForeignKey(
        entity = WidgetInstanceEntity::class,
        parentColumns = ["instanceId"], childColumns = ["instanceId"],
        onDelete = ForeignKey.CASCADE
    )],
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
```

### 3.2 DAOs

```kotlin
@Dao
interface WidgetDao {
    @Insert suspend fun insertInstance(e: WidgetInstanceEntity): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertConfig(e: WidgetConfigEntity)

    @Transaction
    @Query("SELECT * FROM widget_instance WHERE appWidgetId = :appWidgetId")
    suspend fun instanceWithConfig(appWidgetId: Int): InstanceWithConfig?

    @Transaction
    @Query("SELECT * FROM widget_instance WHERE appWidgetId = :appWidgetId")
    fun observeInstanceWithConfig(appWidgetId: Int): kotlinx.coroutines.flow.Flow<InstanceWithConfig?>

    @Query("SELECT appWidgetId FROM widget_instance") suspend fun allAppWidgetIds(): List<Int>
    @Query("SELECT COUNT(*) FROM widget_instance WHERE providerKey = :providerKey")
    suspend fun countForProvider(providerKey: String): Int

    @Query("SELECT path FROM instance_file WHERE instanceId IN (SELECT instanceId FROM widget_instance WHERE appWidgetId IN (:ids))")
    suspend fun filePathsForAppWidgetIds(ids: List<Int>): List<String>

    @Query("DELETE FROM widget_instance WHERE appWidgetId IN (:ids)")
    suspend fun deleteByAppWidgetIds(ids: List<Int>)

    @Query("UPDATE widget_instance SET appWidgetId = :newId, updatedAt = :now WHERE appWidgetId = :oldId")
    suspend fun remapAppWidgetId(oldId: Int, newId: Int, now: Long): Int

    @Query("UPDATE widget_instance SET status = :status, updatedAt = :now WHERE appWidgetId IN (:ids)")
    suspend fun setStatus(ids: List<Int>, status: String, now: Long)

    @Insert suspend fun insertFile(e: InstanceFileEntity): Long
}

@Dao
interface PendingDao {
    @Insert suspend fun insert(e: PendingPlacementEntity): Long

    @Query("""SELECT * FROM pending_placement
              WHERE providerKey = :providerKey AND expiresAt > :now
              ORDER BY createdAt DESC LIMIT 1""")
    suspend fun freshForProvider(providerKey: String, now: Long): PendingPlacementEntity?

    @Query("DELETE FROM pending_placement WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM pending_placement WHERE expiresAt <= :now") suspend fun purgeExpired(now: Long): Int
}

@Dao
interface FavoriteDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun add(e: FavoriteEntity): Long
    @Query("DELETE FROM favorite WHERE type = :type AND targetId = :targetId")
    suspend fun remove(type: String, targetId: String)
    @Query("SELECT * FROM favorite WHERE type = :type ORDER BY createdAt DESC")
    fun observe(type: String): kotlinx.coroutines.flow.Flow<List<FavoriteEntity>>
}

@Dao
interface PresetDao {
    @Insert suspend fun insert(e: UserPresetEntity): Long
    @Query("SELECT * FROM user_preset ORDER BY createdAt DESC")
    fun observeAll(): kotlinx.coroutines.flow.Flow<List<UserPresetEntity>>
    @Query("DELETE FROM user_preset WHERE id = :id") suspend fun delete(id: Long)
}

@Dao
interface WeatherDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(e: WeatherSnapshotEntity)
    @Query("SELECT * FROM weather_snapshot WHERE locationKey = :key")
    suspend fun get(key: String): WeatherSnapshotEntity?
    @Query("DELETE FROM weather_snapshot WHERE fetchedAt < :olderThan")
    suspend fun purgeOlderThan(olderThan: Long): Int
}
```

### 3.3 Database class and Hilt module

```kotlin
@Database(
    entities = [
        WidgetInstanceEntity::class, WidgetConfigEntity::class, PendingPlacementEntity::class,
        InstanceFileEntity::class, UserPresetEntity::class, FavoriteEntity::class,
        WeatherSnapshotEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class FabricDatabase : RoomDatabase() {
    abstract fun widgetDao(): WidgetDao
    abstract fun pendingDao(): PendingDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun presetDao(): PresetDao
    abstract fun weatherDao(): WeatherDao
}

@Module @InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton
    fun db(@ApplicationContext c: Context): FabricDatabase =
        Room.databaseBuilder(c, FabricDatabase::class.java, "fabric.db")
            // NO fallbackToDestructiveMigration(): migrations are explicit.
            .build()

    @Provides fun widgetDao(db: FabricDatabase) = db.widgetDao()
    @Provides fun pendingDao(db: FabricDatabase) = db.pendingDao()
    @Provides fun favoriteDao(db: FabricDatabase) = db.favoriteDao()
    @Provides fun presetDao(db: FabricDatabase) = db.presetDao()
    @Provides fun weatherDao(db: FabricDatabase) = db.weatherDao()
}
```

Set the KSP option `room.schemaLocation` and commit the exported schema JSON files to git; migration tests need them.

### 3.4 Config models and migrator

```kotlin
@Serializable
data class WidgetConfig(
    val schemaVersion: Int = CURRENT_CONFIG_VERSION,
    val widgetId: String,
    val fabric: FabricSpecJson,      // defined in core-fabric (02)
    val options: JsonObject = JsonObject(emptyMap())   // per-family options, validated by family validator
) { companion object { const val CURRENT_CONFIG_VERSION = 1 } }

class ConfigMigrator @Inject constructor(private val json: Json) {
    /** Upgrade at read time. Unknown keys ignored; invalid values clamped by the validator. */
    fun upgrade(raw: String, storedVersion: Int): WidgetConfig {
        var obj = json.parseToJsonElement(raw).jsonObject
        var v = storedVersion
        while (v < WidgetConfig.CURRENT_CONFIG_VERSION) {
            obj = when (v) {
                // 1 -> 2: add a migration here when the schema changes
                else -> error("No config migration from $v")
            }
            v++
        }
        return json.decodeFromJsonElement(obj)
    }
}
```

`Json` is configured with `ignoreUnknownKeys = true` and `coerceInputValues = true`. A family validator clamps ranges (texture intensity 0 to 1, weave scale 0.4 to 1.4, zoom 0.5 to 2.4).

### 3.5 Repository (the transactional parts)

```kotlin
class WidgetRepository @Inject constructor(
    private val db: FabricDatabase,
    private val widgetDao: WidgetDao,
    private val pendingDao: PendingDao,
    private val clock: () -> Long = System::currentTimeMillis
) {
    suspend fun savePending(p: PendingPlacementEntity) = pendingDao.insert(p)

    /** Pin flow step 5: one transaction. Returns null if no fresh pending exists (quick-pick path). */
    suspend fun createFromPending(appWidgetId: Int, providerKey: String, sizeClass: String): InstanceWithConfig? =
        db.withTransaction {
            val now = clock()
            val pending = pendingDao.freshForProvider(providerKey, now) ?: return@withTransaction null
            widgetDao.instanceWithConfig(appWidgetId)?.let { return@withTransaction it } // idempotent
            val id = widgetDao.insertInstance(
                WidgetInstanceEntity(
                    appWidgetId = appWidgetId, definitionId = pending.definitionId,
                    providerKey = providerKey, sizeClass = sizeClass,
                    createdAt = now, updatedAt = now
                )
            )
            widgetDao.upsertConfig(
                WidgetConfigEntity(id, WidgetConfig.CURRENT_CONFIG_VERSION,
                    pending.fabricJson, pending.configJson, now)
            )
            pendingDao.delete(pending.id)
            widgetDao.instanceWithConfig(appWidgetId)
        }

    /** Quick-pick path (widget added from the system picker). */
    suspend fun createFromChoice(appWidgetId: Int, providerKey: String, sizeClass: String,
                                 definitionId: String, fabricJson: String, configJson: String) =
        db.withTransaction {
            val now = clock()
            val id = widgetDao.insertInstance(
                WidgetInstanceEntity(appWidgetId = appWidgetId, definitionId = definitionId,
                    providerKey = providerKey, sizeClass = sizeClass, createdAt = now, updatedAt = now))
            widgetDao.upsertConfig(WidgetConfigEntity(id, WidgetConfig.CURRENT_CONFIG_VERSION,
                fabricJson, configJson, now))
        }

    suspend fun saveConfig(appWidgetId: Int, fabricJson: String, configJson: String) =
        db.withTransaction {
            val inst = widgetDao.instanceWithConfig(appWidgetId)?.instance ?: return@withTransaction
            widgetDao.upsertConfig(WidgetConfigEntity(inst.instanceId, WidgetConfig.CURRENT_CONFIG_VERSION,
                fabricJson, configJson, clock()))
        }

    /** Called from AppWidgetProvider.onDeleted. Returns file paths the caller must delete from disk. */
    suspend fun onDeleted(ids: List<Int>): List<String> = db.withTransaction {
        val paths = widgetDao.filePathsForAppWidgetIds(ids)
        widgetDao.deleteByAppWidgetIds(ids)     // cascades config + file rows
        paths
    }

    /** onRestored(old[], new[]) */
    suspend fun onRestored(oldIds: IntArray, newIds: IntArray) = db.withTransaction {
        oldIds.zip(newIds).forEach { (o, n) -> widgetDao.remapAppWidgetId(o, n, clock()) }
    }

    /** Run at app start and from a daily worker. Removes DB rows for widgets the launcher no longer has. */
    suspend fun reconcile(liveIds: Set<Int>) = db.withTransaction {
        val stale = widgetDao.allAppWidgetIds().filterNot { it in liveIds }
        if (stale.isNotEmpty()) widgetDao.setStatus(stale, "ORPHANED", clock())
    }
}
```

Rules:
- Provider `onUpdate` and `onDeleted` use `goAsync()` and a coroutine; never block the main thread on Room.
- After `onDeleted` returns paths, delete the files and evict bitmap-cache entries for the instance, then cancel the family's worker if `countForProvider` for that family is 0.
- `reconcile` marks rows `ORPHANED`; a later pass (next day) deletes rows still orphaned. This avoids deleting data during a launcher's temporary glitch **[Proposal]**.
- `purgeExpired` and `weather purgeOlderThan(now minus 7 days)` run in a daily worker.

### 3.6 DataStore

```kotlin
object Prefs {
    val MATERIAL = stringPreferencesKey("material")                 // LINEN | DENIM, default LINEN
    val APPEARANCE = stringPreferencesKey("appearance")             // SYSTEM | LIGHT | DARK, default SYSTEM
    val FABRIC_ZOOM = floatPreferencesKey("fabricZoom")             // 0.5..2.4, default 1.0
    val WALLPAPER_ID = stringPreferencesKey("wallpaperId")
    val WP_BLUR = intPreferencesKey("wpBlur")                       // default 7
    val WP_BRIGHTNESS = intPreferencesKey("wpBrightness")           // default 100
    val WP_SATURATION = intPreferencesKey("wpSaturation")           // default 100
    val WP_DIMMING = intPreferencesKey("wpDimming")                 // default 0
    val WP_VIGNETTE = intPreferencesKey("wpVignette")               // default 30
    val WP_CROP_X = intPreferencesKey("wpCropX")                    // default 50
    val WP_CROP_Y = intPreferencesKey("wpCropY")                    // default 50
    val WEATHER_UNIT = stringPreferencesKey("weatherUnit")          // C | F, default C
    val DEFAULT_LOCATION = stringPreferencesKey("defaultWeatherLocation")
    val INSTALL_ID = stringPreferencesKey("installId")              // random UUID, created on first run
    val ENTITLEMENT = stringPreferencesKey("entitlement")           // signed token cache
    val ONBOARDING_DONE = booleanPreferencesKey("onboardingDone")
}
```

`installId` is a random UUID, not derived from device identifiers, and is excluded from backup so a restored device gets a new one **[Proposal]**.

## 4. Migrations and tests

- `exportSchema = true`; every schema change bumps `version` and adds either an `@AutoMigration` (simple column adds) or an explicit `Migration` object.
- Never use destructive fallback. A failed migration must surface as a handled error and not erase data.
- Tests (instrumented, `MigrationTestHelper`): create DB at v1 with sample rows, migrate to latest, assert rows and FKs survive.
- DAO tests (in-memory DB): unique `appWidgetId`; cascade delete removes config and file rows; `createFromPending` is idempotent and consumes the pending row; expired pending is ignored; `remapAppWidgetId` keeps config.
- Config tests: `ConfigMigrator` with unknown keys, out-of-range values, missing optional fields.

## 5. Backup and restore

Auto Backup includes Room and DataStore but excludes: the entitlement key, `installId`, and cache directories (`backup_rules.xml` / `data_extraction_rules.xml`). On restore, `onRestored` remaps IDs; any config whose `appWidgetId` is never claimed is reconciled to `ORPHANED` and cleaned up.

## 6. Migration 1 to 2 (arrives with v1.0.1) — Tier 2 tables [Proposal]

Columns below are my proposal; align with 01 v1.0 §7.2 before use.

```sql
CREATE TABLE note (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, body TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL);
CREATE TABLE task (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, completed INTEGER NOT NULL DEFAULT 0, dueAt INTEGER, createdAt INTEGER NOT NULL);
CREATE TABLE counter (id INTEGER PRIMARY KEY AUTOINCREMENT, label TEXT NOT NULL, value INTEGER NOT NULL DEFAULT 0, updatedAt INTEGER NOT NULL);
CREATE TABLE countdown (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, targetTime INTEGER NOT NULL, createdAt INTEGER NOT NULL);
```

Saved clips (replacing clipboard history) can reuse `note` with a `kind` column; decide when that widget is specified.

## 7. Backend database

Engine: not yet chosen (hosting undecided). The DDL below is standard SQL and runs on PostgreSQL; adjust types for another engine. Managed by Flyway.

The weather proxy has no table: its cache is in memory (e.g. Caffeine) with single-flight loading, which is fine because it is rebuildable.

`V1__purchase_verification.sql` **[Proposal; the original 05 §6 table was not visible to me, reconcile column names with it]**:

```sql
CREATE TABLE purchase_verification (
    id               BIGSERIAL PRIMARY KEY,
    token_hash       CHAR(64)     NOT NULL,          -- SHA-256 hex of the purchase token
    product_id       VARCHAR(100) NOT NULL,
    order_id         VARCHAR(100),
    install_id       UUID         NOT NULL,
    purchase_state   VARCHAR(20)  NOT NULL,          -- PURCHASED | PENDING | CANCELED | REFUNDED
    acknowledged     BOOLEAN      NOT NULL DEFAULT FALSE,
    verified_at      TIMESTAMPTZ,
    last_checked_at  TIMESTAMPTZ,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_purchase_token_hash UNIQUE (token_hash)
);
CREATE INDEX ix_purchase_install ON purchase_verification (install_id);
```

JPA entity (Spring Boot):

```java
@Entity @Table(name = "purchase_verification")
public class PurchaseVerification {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "token_hash", nullable = false, length = 64, unique = true) private String tokenHash;
    @Column(name = "product_id", nullable = false) private String productId;
    @Column(name = "order_id") private String orderId;
    @Column(name = "install_id", nullable = false) private UUID installId;
    @Column(name = "purchase_state", nullable = false) private String purchaseState;
    @Column(nullable = false) private boolean acknowledged;
    @Column(name = "verified_at") private Instant verifiedAt;
    @Column(name = "last_checked_at") private Instant lastCheckedAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt = Instant.now();
    // getters/setters omitted
}
```

Verify logic (idempotent): find by `token_hash`; if absent, call Google's purchase API with the token from the request; require state PURCHASED; acknowledge if not acknowledged; upsert row; return the signed entitlement token. Concurrent duplicate requests are safe because of the unique constraint (catch the violation and re-read).

Design choice to confirm: the raw purchase token is **not** stored (only its hash), which is better for privacy but means the server cannot re-check a refund on its own; the app re-sends the token on its daily verify. If you want server-side refund detection, store the token encrypted at rest. **[Proposal, needs your decision]**

Retention: keep rows while the purchase is valid; delete or anonymise on refund after a retention window you set in the privacy policy.

## 8. Implementation checklist

1. Add Room, KSP, Hilt, kotlinx.serialization; enable schema export.
2. Create entities, DAOs, database, module (§3).
3. Write `WidgetRepository` and the DAO tests (§3.5, §4).
4. Wire `onUpdate`, `onDeleted`, `onRestored` and `ConfigureActivity` to the repository.
5. Add DataStore `Prefs` and backup rules (§3.6, §5).
6. Add the daily maintenance worker (purge expired pending, purge old weather, reconcile).
7. Backend: Flyway V1, entity, repository, verify service, unique-violation handling.
8. Run migration tests whenever the schema changes.
