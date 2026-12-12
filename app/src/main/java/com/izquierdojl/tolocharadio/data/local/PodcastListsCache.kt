package com.izquierdojl.tolocharadio.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Lista de episodios guardada para lectura sin conexión (spec 0065). La
 * verdad es el servidor; `itemsJson` son los episodios de la lista (JSON
 * de `PodcastEpisode`) o `null` si todavía no se han abierto.
 */
@Entity(tableName = "podcast_lists_cache")
data class CachedPodcastList(
    @PrimaryKey val id: Long,
    val name: String,
    val description: String?,
    val revision: Int,
    val episodeCount: Int,
    val position: Int,
    val itemsJson: String?,
    val cachedAt: Long,
    /** `manual` (defecto, filas anteriores a v11) o `smart` (spec 0067). */
    val kind: String = "manual",
    /** JSON de `SmartListRules`; solo en listas inteligentes. */
    val rulesJson: String? = null,
)

@Dao
abstract class PodcastListsCacheDao {
    @Query("SELECT * FROM podcast_lists_cache ORDER BY position ASC")
    abstract suspend fun loadAll(): List<CachedPodcastList>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertAll(items: List<CachedPodcastList>)

    @Query("UPDATE podcast_lists_cache SET itemsJson = :itemsJson, cachedAt = :cachedAt WHERE id = :id")
    abstract suspend fun updateItems(
        id: Long,
        itemsJson: String?,
        cachedAt: Long,
    )

    @Query("DELETE FROM podcast_lists_cache WHERE id = :id")
    abstract suspend fun deleteById(id: Long)

    @Query("DELETE FROM podcast_lists_cache")
    abstract suspend fun clear()

    /** Sustitución atómica tras un `GET` correcto. */
    @Transaction
    open suspend fun replaceAll(items: List<CachedPodcastList>) {
        clear()
        upsertAll(items)
    }
}

/** Migración v10 → v11 (spec 0067): añade `kind`/`rulesJson`; lo existente queda manual. */
val MIGRATION_10_11 =
    object : Migration(10, 11) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE podcast_lists_cache ADD COLUMN kind TEXT NOT NULL DEFAULT 'manual'")
            db.execSQL("ALTER TABLE podcast_lists_cache ADD COLUMN rulesJson TEXT")
        }
    }

/** Migración v9 → v10 (spec 0065): crea `podcast_lists_cache` (caché de lectura, sin datos previos). */
val MIGRATION_9_10 =
    object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS podcast_lists_cache (
                    id INTEGER NOT NULL,
                    name TEXT NOT NULL,
                    description TEXT,
                    revision INTEGER NOT NULL,
                    episodeCount INTEGER NOT NULL,
                    position INTEGER NOT NULL,
                    itemsJson TEXT,
                    cachedAt INTEGER NOT NULL,
                    PRIMARY KEY(id)
                )
                """.trimIndent(),
            )
        }
    }
