package com.izquierdojl.tolocharadio.feature.podcasts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.userMessage
import com.izquierdojl.tolocharadio.data.local.HeadsetControlSettingsCache
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.domain.playback.HeadsetControlSettings
import com.izquierdojl.tolocharadio.domain.playback.SkipSource
import com.izquierdojl.tolocharadio.domain.podcasts.DismissEpisodeUseCase
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodePlaybackController
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodePlaybackController.State
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodeSessionCoordinator
import com.izquierdojl.tolocharadio.domain.podcasts.LoadedEpisode
import com.izquierdojl.tolocharadio.domain.podcasts.episodeId
import com.izquierdojl.tolocharadio.feature.player.HeadsetControlsController
import com.izquierdojl.tolocharadio.feature.player.VoiceBoostController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Velocidades del reproductor de podcast (paridad web). */
val EPISODE_RATES = listOf(1f, 1.25f, 1.5f, 2f)

/** Milisegundos por segundo. */
private const val MS_PER_SEC = 1_000L

/** UI del reproductor de episodios (US3, FR-014–FR-018). */
data class EpisodePlayerUi(
    val episode: PodcastEpisode? = null,
    val podcast: PodcastSummary? = null,
    val playing: Boolean = false,
    val loading: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val rate: Float = 1f,
    val downloaded: Boolean = false,
    val recovering: Boolean = false,
    val skipBackSeconds: Int = HeadsetControlSettings.DEFAULT_SKIP_BACK_SECONDS,
    val skipForwardSeconds: Int = HeadsetControlSettings.DEFAULT_SKIP_FORWARD_SECONDS,
    /** `true` si el episodio cargado está fallido y la acción debe reintentar. */
    val failed: Boolean = false,
    val message: String? = null,
)

/**
 * Adapta el episodio cargado a la UI y le envía las órdenes de la persona.
 * La reproducción, el progreso y la sincronización viven en
 * [EpisodeSessionCoordinator] (spec 0063).
 */
@HiltViewModel
@Suppress("TooManyFunctions", "LongParameterList")
class EpisodePlayerViewModel
    @Inject
    constructor(
        private val controller: EpisodePlaybackController,
        private val coordinator: EpisodeSessionCoordinator,
        private val dismiss: DismissEpisodeUseCase,
        private val voiceBoost: VoiceBoostController,
        private val headsetControls: HeadsetControlsController,
        private val headsetSettingsCache: HeadsetControlSettingsCache,
    ) : ViewModel() {
        private val _ui = MutableStateFlow(EpisodePlayerUi())
        val ui: StateFlow<EpisodePlayerUi> = _ui.asStateFlow()

        /** Preferencia del potenciador de voz (spec 0047, US4). */
        val voiceBoostEnabled: StateFlow<Boolean> = voiceBoost.enabled

        /** Avisos propios de este ViewModel (descartes). */
        private val notice = MutableStateFlow<String?>(null)

        init {
            viewModelScope.launch {
                combine(
                    coordinator.loaded,
                    controller.state,
                    coordinator.rate,
                    headsetSettingsCache.settings,
                    notice,
                ) { loaded, state, rate, settings, message ->
                    val base =
                        EpisodePlayerUi(
                            rate = rate,
                            skipBackSeconds = settings.skipBackSeconds,
                            skipForwardSeconds = settings.skipForwardSeconds,
                            message = message,
                        )
                    if (loaded == null) base else uiFor(base, loaded, state, _ui.value)
                }.collect { _ui.value = it }
            }
        }

        /** Reproduce un episodio desde su progreso guardado. */
        fun play(
            episode: PodcastEpisode,
            podcast: PodcastSummary?,
        ) = coordinator.play(episode, podcast)

        fun toggle() = coordinator.toggle()

        fun seekTo(positionMs: Long) = coordinator.seekTo(positionMs)

        fun skipBack() {
            if (!canSkip()) return
            val target = _ui.value.positionMs - _ui.value.skipBackSeconds.toLong() * MS_PER_SEC
            seekTo(target.coerceAtLeast(0))
        }

        fun skipForward() {
            if (!canSkip()) return
            val target = _ui.value.positionMs + _ui.value.skipForwardSeconds.toLong() * MS_PER_SEC
            seekTo(
                if (_ui.value.durationMs > 0L) target.coerceAtMost(_ui.value.durationMs) else target,
            )
        }

        fun cycleRate() {
            val nextRate = EPISODE_RATES.firstOrNull { it > _ui.value.rate } ?: EPISODE_RATES.first()
            coordinator.setRate(nextRate)
        }

        /** Activa/desactiva el potenciador de voz y lo persiste (US4). */
        fun setVoiceBoost(enabled: Boolean) = voiceBoost.setEnabled(enabled)

        /** Cierre pedido por la persona: libera el episodio en reproducción. */
        fun stop() = coordinator.dismiss()

        /** Descarta de "continuar escuchando" sin completar (FR-016). */
        fun dismissFromContinue(episodeId: Long) {
            viewModelScope.launch {
                notice.value =
                    when (val r = dismiss(episodeId)) {
                        is ApiResult.Ok -> "Episodio descartado."
                        is ApiResult.Err -> r.error.userMessage()
                    }
            }
        }

        fun onForeground() = coordinator.onForeground()

        fun onResume() = coordinator.onResume()

        fun onBackground() = coordinator.onBackground()

        fun clearMessage() {
            notice.value = null
            coordinator.clearMessage()
        }

        /** En pausa sin fuente no hay player que condicione el salto. */
        private fun canSkip(): Boolean {
            if (controller.state.value is State.Cued) return true
            return headsetControls.canSkip(SkipSource.ExplicitControl)
        }

        private fun uiFor(
            base: EpisodePlayerUi,
            loaded: LoadedEpisode,
            state: State,
            previous: EpisodePlayerUi,
        ): EpisodePlayerUi {
            val resolutionFailed = loaded.message != null && state.episodeId() == null
            val shown =
                base.copy(
                    episode = loaded.episode,
                    podcast = loaded.podcast,
                    loading = loaded.resolving,
                    failed = resolutionFailed,
                    message = base.message ?: loaded.message,
                )
            if (state.episodeId() != loaded.episode.id) return shown
            // Los estados sin duración o descarga conservan lo último mostrado.
            val last = previous.takeIf { it.episode?.id == loaded.episode.id } ?: shown
            val kept = shown.copy(durationMs = last.durationMs, downloaded = last.downloaded)
            return when (state) {
                State.Idle -> shown
                is State.Loading -> kept.copy(loading = true)
                is State.Active ->
                    shown.copy(
                        playing = state.playing,
                        loading = false,
                        positionMs = state.positionMs,
                        durationMs = state.durationMs,
                        rate = state.rate,
                        downloaded = state.local,
                    )
                is State.WaitingForNetwork ->
                    kept.copy(positionMs = state.positionMs, recovering = true)
                is State.Reconnecting -> kept.copy(positionMs = state.positionMs, recovering = true)
                is State.Error ->
                    kept.copy(
                        positionMs = state.positionMs,
                        rate = state.rate,
                        failed = true,
                        message = state.message,
                    )
                is State.Cued ->
                    kept.copy(
                        positionMs = state.positionMs,
                        durationMs = state.durationMs,
                        rate = state.rate,
                    )
            }
        }
    }
