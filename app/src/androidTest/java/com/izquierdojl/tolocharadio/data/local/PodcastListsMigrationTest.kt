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

private const val NAME = "mig-podcast-lists"

/**
 * Migración v9 → v10 (spec 0065): crea `podcast_lists_cache` sin tocar
 * las tablas existentes. Al abrir con Room se valida el esquema resultante.
 */
@RunWith(AndroidJUnit4::class)
class PodcastListsMigrationTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun creaLaTablaSinPerderLosDatosExistentes() {
        createV9()

        val db = open()
        val downloads = runBlocking { db.episodeDownloads().loadAll() }
        val lists = runBlocking { db.podcastListsCache().loadAll() }
        db.close()
        context.deleteDatabase(NAME)

        assertEquals(listOf(11L), downloads.map { it.episodeId })
        assertEquals(emptyList<CachedPodcastList>(), lists)
    }

    @Test
    fun laTablaGuardaTodasLasColumnas() {
        createV9()
        val db = open()

        val row =
            CachedPodcastList(
                id = 3,
                name = "Para el coche",
                description = null,
                revision = 4,
                episodeCount = 2,
                position = 0,
                itemsJson = null,
                cachedAt = 99,
            )
        val loaded =
            runBlocking {
                db.podcastListsCache().replaceAll(listOf(row))
                db.podcastListsCache().updateItems(3, "[]", 100)
                db.podcastListsCache().loadAll()
            }
        db.close()
        context.deleteDatabase(NAME)

        assertEquals("Para el coche", loaded.single().name)
        assertNull(loaded.single().description)
        assertEquals("[]", loaded.single().itemsJson)
        assertEquals(100L, loaded.single().cachedAt)
    }

    private fun open() =
        Room.databaseBuilder(context, TolochaDb::class.java, NAME)
            .addMigrations(MIGRATION_9_10, MIGRATION_10_11)
            .build()

    private fun createV9() {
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
            MIGRATION_8_9,
        ).forEach { it.migrate(db) }
        db.execSQL(
            "INSERT INTO episode_downloads (serverId, episodeId, downloadManagerId, status, localUri, updatedAt) " +
                "VALUES ('s1', 11, 41, 'COMPLETE', 'content://d/11', 500)",
        )
        db.version = 9
        helper.close()
    }
}
