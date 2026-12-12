package com.izquierdojl.tolocharadio.di

import android.app.DownloadManager
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.izquierdojl.tolocharadio.data.local.MIGRATION_10_11
import com.izquierdojl.tolocharadio.data.local.MIGRATION_1_2
import com.izquierdojl.tolocharadio.data.local.MIGRATION_2_3
import com.izquierdojl.tolocharadio.data.local.MIGRATION_3_4
import com.izquierdojl.tolocharadio.data.local.MIGRATION_4_5
import com.izquierdojl.tolocharadio.data.local.MIGRATION_5_6
import com.izquierdojl.tolocharadio.data.local.MIGRATION_6_7
import com.izquierdojl.tolocharadio.data.local.MIGRATION_7_8
import com.izquierdojl.tolocharadio.data.local.MIGRATION_8_9
import com.izquierdojl.tolocharadio.data.local.MIGRATION_9_10
import com.izquierdojl.tolocharadio.data.local.PodcastListsCacheDao
import com.izquierdojl.tolocharadio.data.local.TolochaDb
import com.izquierdojl.tolocharadio.data.local.servers.ServerDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private val Context.prefs by preferencesDataStore("tolocha_prefs")

/** Room + DataStore. */
@Module
@InstallIn(SingletonComponent::class)
object StorageModule {
    @Provides
    @Singleton
    fun prefs(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> = context.prefs

    @Provides
    @Singleton
    fun db(
        @ApplicationContext context: Context,
    ): TolochaDb =
        Room.databaseBuilder(context, TolochaDb::class.java, "tolocha.db")
            .addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8,
                MIGRATION_8_9,
                MIGRATION_9_10,
                MIGRATION_10_11,
            )
            .build()

    @Provides
    @Singleton
    fun serverDao(db: TolochaDb): ServerDao = db.servers()

    @Provides
    fun podcastListsCache(db: TolochaDb): PodcastListsCacheDao = db.podcastListsCache()

    @Provides
    @Singleton
    fun downloadManager(
        @ApplicationContext context: Context,
    ): DownloadManager = context.getSystemService(DownloadManager::class.java) as DownloadManager
}
