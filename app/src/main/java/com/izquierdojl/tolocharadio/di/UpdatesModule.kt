package com.izquierdojl.tolocharadio.di

import com.izquierdojl.tolocharadio.data.updates.GithubReleasesSource
import com.izquierdojl.tolocharadio.data.updates.GithubReleasesSourceImpl
import com.izquierdojl.tolocharadio.data.updates.UpdateDownloader
import com.izquierdojl.tolocharadio.data.updates.UpdateDownloaderImpl
import com.izquierdojl.tolocharadio.data.updates.UpdateInstaller
import com.izquierdojl.tolocharadio.data.updates.UpdateInstallerImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Bindings de las interfaces de actualización (spec 0066, research D2/D4):
 * la fuente de GitHub sin autenticar, el descargador streaming y el
 * instalador del sistema. Patrón de `ShortcutsModule`.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class UpdatesModule {
    @Binds
    abstract fun bindGithubReleasesSource(impl: GithubReleasesSourceImpl): GithubReleasesSource

    @Binds
    abstract fun bindUpdateDownloader(impl: UpdateDownloaderImpl): UpdateDownloader

    @Binds
    abstract fun bindUpdateInstaller(impl: UpdateInstallerImpl): UpdateInstaller
}
