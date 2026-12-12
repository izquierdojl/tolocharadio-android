package com.izquierdojl.tolocharadio.data.local

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

private const val NAME = "mig-downloads"

/**
 * Migración v8 → v9 de `episode_downloads` (spec 0064): conserva las filas
 * y las atribuye al servidor activo, al predeterminado o a ninguno.
 * Al abrir con Room se valida además el esquema resultante.
 */
@RunWith(AndroidJUnit4::class)
class DownloadsMigrationTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun atribuyeLasFilasAlServidorActivo() {
        createV8(server("predeterminado", active = 0, default = 1), server("activo", active = 1, default = 0))

        val rows = migrateAndLoad()

        assertEquals(listOf(11L, 12L), rows.map { it.episodeId })
        assertEquals(listOf("activo", "activo"), rows.map { it.serverId })
        assertEquals("content://d/11", rows.first().localUri)
        assertEquals(500L, rows.first().updatedAt)
        assertNull(rows.first().title)
        assertNull(rows.first().sizeBytes)
    }

    @Test
    fun sinActivoUsaElPredeterminado() {
        createV8(server("otro", active = 0, default = 0), server("predeterminado", active = 0, default = 1))

        assertEquals(setOf("predeterminado"), migrateAndLoad().map { it.serverId }.toSet())
    }

    @Test
    fun sinServidoresDejaElServidorVacio() {
        createV8()

        assertEquals(setOf(""), migrateAndLoad().map { it.serverId }.toSet())
    }

    private fun server(
        id: String,
        active: Int,
        default: Int,
    ) = "INSERT INTO saved_servers (id, url, alias, appName, isActive, isDefault, createdAt) " +
        "VALUES ('$id', 'https://$id.example', '$id', NULL, $active, $default, 0)"

    private fun createV8(vararg servers: String) {
        context.deleteDatabase(NAME)
        val helper =
            FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration
                    .builder(context)
                    .name(NAME)
                    .callback(
                        object : SupportSQLiteOpenHelper.Callback(1) {
                            override fun onCreate(db: SupportSQLiteDatabase) {
                                db.execSQL(
                                    "CREATE TABLE stations_cache (id TEXT NOT NULL, name TEXT NOT NULL, " +
                                        "favicon TEXT, country TEXT, language TEXT, tagsCsv TEXT NOT NULL, " +
                                        "cachedAt INTEGER NOT NULL, PRIMARY KEY(id))",
                                )
                            }

                            override fun onUpgrade(
                                db: SupportSQLiteDatabase,
                                oldVersion: Int,
                                newVersion: Int,
                            ) = Unit
                        },
                    ).build(),
            )
        val db = helper.writableDatabase
        listOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
        ).forEach { it.migrate(db) }
        servers.forEach(db::execSQL)
        db.execSQL("INSERT INTO episode_downloads VALUES (11, 41, 'COMPLETE', 'content://d/11', 500)")
        db.execSQL("INSERT INTO episode_downloads VALUES (12, 42, 'RUNNING', NULL, 600)")
        db.version = 8
        helper.close()
    }

    private fun migrateAndLoad() =
        Room.databaseBuilder(context, TolochaDb::class.java, NAME)
            .addMigrations(MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11)
            .build()
            .let { db ->
                val rows = runBlocking { db.episodeDownloads().loadAll() }.sortedBy { it.episodeId }
                db.close()
                context.deleteDatabase(NAME)
                rows
            }
}
