package com.izquierdojl.tolocharadio.cast

import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.data.remote.dto.StationDto
import com.izquierdojl.tolocharadio.data.repo.PlaybackRepo
import com.izquierdojl.tolocharadio.di.ApplicationScope
import com.izquierdojl.tolocharadio.domain.playback.PlaybackStatusReason
import com.izquierdojl.tolocharadio.domain.playback.ResolvePlaybackSourceUseCase
import com.izquierdojl.tolocharadio.feature.player.ActiveStationHolder
import com.izquierdojl.tolocharadio.feature.player.PlaybackEngine
import com.izquierdojl.tolocharadio.feature.player.PlaybackRecoveryManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pasa al receptor la radio que sonaba en el móvil al conectar (spec 011
 * FR-004, bug 0073). Vive en el ámbito de la aplicación para funcionar
 * también sin Activity. Los episodios los transfiere su propio controlador.
 */
@Singleton
@Suppress("LongParameterList")
class CastHandoffController
    @Inject
    constructor(
        private val cast: CastPlayerManager,
        private val activeStation: ActiveStationHolder,
        private val playback: PlaybackRepo,
        private val resolveSource: ResolvePlaybackSourceUseCase,
        private val engine: PlaybackEngine,
        private val recovery: PlaybackRecoveryManager,
        @ApplicationScope private val scope: CoroutineScope,
    ) {
        private var job: Job? = null

        /** Idempotente: lo llama el servicio cada vez que se crea. */
        fun start() {
            if (job?.isActive == true) return
            job =
                scope.launch(Dispatchers.Main.immediate) {
                    cast.handoffs.collectLatest(::handOff)
                }
        }

        private suspend fun handOff(station: StationDto) {
            recovery.cancel()
            engine.player.playWhenReady = false
            val status = withTimeoutOrNull(STATUS_TIMEOUT_MS) { playback.status(station.id) }
            // El usuario pudo parar, cambiar de emisora o desconectar entretanto.
            if (!cast.isCastConnected || activeStation.station?.id != station.id) return
            engine.player.stop()
            engine.player.clearMediaItems()
            val availability = (status as? ApiResult.Ok)?.value
            if (availability != null && !availability.playable) {
                cast.reportLoadError(PlaybackStatusReason.reasonToMessage(availability.reason))
            } else {
                cast.connectToStation(station, resolveSource(station))
            }
        }

        private companion object {
            const val STATUS_TIMEOUT_MS = 2_000L
        }
    }
