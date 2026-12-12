package com.izquierdojl.tolocharadio.data.local

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

private const val NAME = "mig-lists-smart"

private val CREATE_V10 =
    """
    CREATE TABLE podcast_lists_cache (
        id INTEGER NOT NULL, name TEXT NOT NULL, description TEXT, revision INTEGER NOT NULL,
        episodeCount INTEGER NOT NULL, position INTEGER NOT NULL, itemsJson TEXT,
        cachedAt INTEGER NOT NULL, PRIMARY KEY(id))
    """.trimIndent()

/**
 * Migración v10 → v11 (spec 0067): añade `kind`/`rulesJson` a la caché de listas
 * conservando las filas como manuales. Se aplica el SQL de la migración sobre una
 * base v10 mínima (solo la tabla afectada) y se comprueban columnas y datos.
 */
@RunWith(AndroidJUnit4::class)
class PodcastListsSmartMigrationTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun laFilaV10QuedaComoManualSinReglas() {
        context.deleteDatabase(NAME)
        var helper: SupportSQLiteOpenHelper? = null
        try {
            helper =
                FrameworkSQLiteOpenHelperFactory().create(
                    SupportSQLiteOpenHelper.Configuration
                        .builder(context)
                        .name(NAME)
                        .callback(
                            object : SupportSQLiteOpenHelper.Callback(10) {
                                override fun onCreate(db: SupportSQLiteDatabase) = db.execSQL(CREATE_V10)

                                override fun onUpgrade(
                                    db: SupportSQLiteDatabase,
                                    oldVersion: Int,
                                    newVersion: Int,
                                ) = Unit
                            },
                        ).build(),
                )
            helper.writableDatabase.execSQL(
                "INSERT INTO podcast_lists_cache (id,name,description,revision,episodeCount,position," +
                    "itemsJson,cachedAt) VALUES (3,'Coche',NULL,4,2,0,'[]',42)",
            )

            MIGRATION_10_11.migrate(helper.writableDatabase)

            helper.writableDatabase
                .query("SELECT id, name, kind, rulesJson FROM podcast_lists_cache")
                .use { cursor ->
                    assertEquals(1, cursor.count)
                    assertEquals(true, cursor.moveToFirst())
                    assertEquals(3L, cursor.getLong(0))
                    assertEquals("Coche", cursor.getString(1))
                    assertEquals("manual", cursor.getString(2))
                    assertNull(cursor.getString(3))
                }
        } finally {
            helper?.close()
            context.deleteDatabase(NAME)
        }
    }
}
