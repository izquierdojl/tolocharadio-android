package com.izquierdojl.tolocharadio.support

import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodePlaybackController
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodePlaybackController.State
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodePlaybackSource
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodePlayerEvent
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

private const val DEFAULT_DURATION_MS = 1_800_000L

/**
 * Controlador VOD simulado: las órdenes cambian el estado como el real,
 * sin player. Los sucesos externos se emulan con [emit] y los ayudantes.
 */
class FakeEpisodeController {
    val state = MutableStateFlow<State>(State.Idle)
    val events = MutableSharedFlow<EpisodePlayerEvent>(extraBufferCapacity = 4)
    val mock: EpisodePlaybackController = mockk(relaxed = true)

    init {
        every { mock.state } returns state
        every { mock.events } returns events
        every { mock.positionMs() } answers { position() }
        every { mock.play(any(), any(), any(), any(), any()) } answers {
            state.value =
                active(
                    episode = secondArg(),
                    podcast = thirdArg(),
                    positionMs = arg(3),
                    rate = arg(4),
                    local = firstArg<EpisodePlaybackSource>().local,
                )
        }
        every { mock.cue(any(), any(), any(), any(), any()) } answers {
            state.value =
                State.Cued(
                    episode = firstArg(),
                    podcast = secondArg(),
                    positionMs = thirdArg(),
                    rate = arg(3),
                    durationMs = arg(4),
                )
        }
        every { mock.pause() } answers { setPlaying(false) }
        every { mock.resume() } answers { setPlaying(true) }
        every { mock.seekTo(any()) } answers { moveTo(firstArg()) }
        every { mock.setRate(any()) } answers {
            val rate = firstArg<Float>()
            when (val current = state.value) {
                is State.Active -> state.value = current.copy(rate = rate)
                is State.Cued -> state.value = current.copy(rate = rate)
                else -> Unit
            }
        }
        every { mock.stop() } answers { finish() }
        every { mock.stopExternal() } answers { finish() }
    }

    fun position(): Long =
        when (val current = state.value) {
            is State.Active -> current.positionMs
            is State.Cued -> current.positionMs
            is State.Error -> current.positionMs
            is State.Reconnecting -> current.positionMs
            is State.WaitingForNetwork -> current.positionMs
            else -> 0L
        }

    /** Muestra de posición del reproductor activo. */
    fun moveTo(positionMs: Long) {
        when (val current = state.value) {
            is State.Active -> state.value = current.copy(positionMs = positionMs)
            is State.Cued -> state.value = current.copy(positionMs = positionMs)
            else -> Unit
        }
    }

    /** Pausa o reanudación (propia o desde un mando externo). */
    fun setPlaying(playing: Boolean) {
        (state.value as? State.Active)?.let { state.value = it.copy(playing = playing) }
    }

    /** Final natural: evento y estado Idle. */
    fun end(
        episodeId: Long,
        durationSec: Long = DEFAULT_DURATION_MS / 1_000,
    ) {
        events.tryEmit(EpisodePlayerEvent.Ended(episodeId, durationSec))
        state.value = State.Idle
    }

    private fun finish(): Long {
        val position = position()
        state.value = State.Idle
        return position
    }

    fun active(
        episode: PodcastEpisode,
        podcast: PodcastSummary? = null,
        positionMs: Long = 0,
        playing: Boolean = true,
        rate: Float = 1f,
        local: Boolean = false,
    ): State.Active =
        State.Active(
            episode = episode,
            podcast = podcast,
            playing = playing,
            positionMs = positionMs,
            durationMs = DEFAULT_DURATION_MS,
            rate = rate,
            local = local,
            casting = false,
        )
}
