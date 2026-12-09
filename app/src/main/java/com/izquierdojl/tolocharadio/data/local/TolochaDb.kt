package com.izquierdojl.tolocharadio.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.izquierdojl.tolocharadio.data.local.podcasts.DownloadStatusConverter
import com.izquierdojl.tolocharadio.data.local.podcasts.EpisodeDownloadDao
import com.izquierdojl.tolocharadio.data.local.podcasts.EpisodeDownloadEntity
import com.izquierdojl.tolocharadio.data.local.servers.SavedServerEntity
import com.izquierdojl.tolocharadio.data.local.servers.ServerDao

/** BD local: solo caché de lectura (el servidor es la verdad). */
@Database(
    entities = [
        CachedStation::class,
        CachedFavorite::class,
        CachedHistoryEntry::class,
        CachedCustomStation::class,
        SavedServerEntity::class,
        EpisodeDownloadEntity::class,
        CachedPodcastList::class,
    ],
    version = 10,
    exportSchema = false,
)
@TypeConverters(DownloadStatusConverter::class)
abstract class TolochaDb : RoomDatabase() {
    abstract fun stationsCache(): StationsCacheDao

    abstract fun favoritesCache(): FavoritesCacheDao

    abstract fun historyCache(): HistoryCacheDao

    abstract fun customStationsCache(): CustomStationsCacheDao

    abstract fun servers(): ServerDao

    abstract fun episodeDownloads(): EpisodeDownloadDao

    abstract fun podcastListsCache(): PodcastListsCacheDao
}

/** Migración v5 → v6: isActive (servidor activo) y userEmail (FR-005). */
val MIGRATION_5_6 =
    object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE saved_servers ADD COLUMN userEmail TEXT")
            db.execSQL("ALTER TABLE saved_servers ADD COLUMN isActive INTEGER NOT NULL DEFAULT 0")
        }
    }

/** Migración v7 → v8: tabla `episode_downloads` (mapeo episodio→descarga, spec 0046). */
val MIGRATION_7_8 =
    object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS episode_downloads (
                    episodeId INTEGER NOT NULL PRIMARY KEY,
                    downloadManagerId INTEGER NOT NULL,
                    status TEXT NOT NULL,
                    localUri TEXT,
                    updatedAt INTEGER NOT NULL
                )
                """.trimIndent(),
            )
        }
    }

/**
 * Migración v8 → v9 (spec 0064): `episode_downloads` pasa a identificarse
 * por servidor y episodio, y guarda los datos para mostrarse sin conexión.
 * Las filas existentes se atribuyen al servidor activo, si no al
 * predeterminado y, sin servidores, a ninguno.
 */
val MIGRATION_8_9 =
    object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS episode_downloads_new (
                    serverId TEXT NOT NULL,
                    episodeId INTEGER NOT NULL,
                    downloadManagerId INTEGER NOT NULL,
                    status TEXT NOT NULL,
                    localUri TEXT,
                    updatedAt INTEGER NOT NULL,
                    podcastId INTEGER,
                    title TEXT,
                    podcastTitle TEXT,
                    imageUrl TEXT,
                    durationSec INTEGER,
                    sizeBytes INTEGER,
                    PRIMARY KEY(serverId, episodeId)
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO episode_downloads_new
                    (serverId, episodeId, downloadManagerId, status, localUri, updatedAt)
                SELECT
                    COALESCE(
                        (SELECT id FROM saved_servers WHERE isActive = 1 LIMIT 1),
                        (SELECT id FROM saved_servers WHERE isDefault = 1 LIMIT 1),
                        ''
                    ),
                    episodeId, downloadManagerId, status, localUri, updatedAt
                FROM episode_downloads
                """.trimIndent(),
            )
            db.execSQL("DROP TABLE episode_downloads")
            db.execSQL("ALTER TABLE episode_downloads_new RENAME TO episode_downloads")
        }
    }

/**
 * Migración v6 → v7: elimina `userEmail`. La app ya no guarda
 * credenciales de usuario (FR-009); se conservan las filas y los índices.
 */
val MIGRATION_6_7 =
    object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS saved_servers_new (
                    id TEXT NOT NULL PRIMARY KEY,
                    url TEXT NOT NULL,
                    alias TEXT NOT NULL,
                    appName TEXT,
                    isActive INTEGER NOT NULL DEFAULT 0,
                    isDefault INTEGER NOT NULL DEFAULT 0,
                    createdAt INTEGER NOT NULL DEFAULT 0
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO saved_servers_new (id, url, alias, appName, isActive, isDefault, createdAt)
                SELECT id, url, alias, appName, isActive, isDefault, createdAt FROM saved_servers
                """.trimIndent(),
            )
            db.execSQL("DROP TABLE saved_servers")
            db.execSQL("ALTER TABLE saved_servers_new RENAME TO saved_servers")
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS index_saved_servers_url_alias ON saved_servers (url, alias)",
            )
        }
    }

/** Migración v4 → v5: añade tabla saved_servers. */
val MIGRATION_4_5 =
    object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS saved_servers (
                    id TEXT NOT NULL PRIMARY KEY,
                    url TEXT NOT NULL,
                    alias TEXT NOT NULL,
                    appName TEXT,
                    isDefault INTEGER NOT NULL DEFAULT 0,
                    createdAt INTEGER NOT NULL DEFAULT 0
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS index_saved_servers_url_alias ON saved_servers (url, alias)",
            )
        }
    }
