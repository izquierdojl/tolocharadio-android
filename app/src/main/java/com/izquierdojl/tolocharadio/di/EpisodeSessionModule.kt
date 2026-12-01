package com.izquierdojl.tolocharadio.di

import com.izquierdojl.tolocharadio.domain.podcasts.EpisodeSessionCoordinator
import com.izquierdojl.tolocharadio.domain.podcasts.RadioOccupancy
import com.izquierdojl.tolocharadio.domain.servers.ActiveAccountListener
import com.izquierdojl.tolocharadio.feature.player.ActiveStationHolder
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Puertos del episodio cargado (spec 0063). */
@Module
@InstallIn(SingletonComponent::class)
abstract class EpisodeSessionModule {
    @Binds
    abstract fun radioOccupancy(impl: ActiveStationHolder): RadioOccupancy

    @Binds
    abstract fun activeAccountListener(impl: EpisodeSessionCoordinator): ActiveAccountListener
}
