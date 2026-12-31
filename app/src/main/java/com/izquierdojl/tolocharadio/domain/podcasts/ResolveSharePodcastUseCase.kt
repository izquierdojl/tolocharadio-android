package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.data.repo.EpisodesRepo
import com.izquierdojl.tolocharadio.data.repo.PodcastSubscriptionsRepo
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/** Límite de espera al detalle del programa para compartir (ms). */
private const val DETAIL_TIMEOUT_MS = 2_000L

/**
 * Resuelve el resumen del programa que se va a compartir cuando la pantalla
 * solo tiene un resumen nulo o incompleto (`feedUrl` vacío).
 *
 * Reglas (spec 0076, research.md «Programa desconocido o incompleto»):
 * - Si el resumen recibido tiene `feedUrl`, se devuelve sin consultar nada.
 * - Si falta o está vacío, se busca por id en las suscripciones en memoria.
 * - Si no está suscrito, se consulta `EpisodesRepo.detail` con un límite de 2 s.
 * - Si la consulta falla o agota el límite, se devuelve el resumen recibido o
 *   `null`.
 * - La cancelación de la corrutina se propaga.
 */
class ResolveSharePodcastUseCase
    @Inject
    constructor(
        private val subscriptions: PodcastSubscriptionsRepo,
        private val episodes: EpisodesRepo,
    ) {
        suspend operator fun invoke(
            podcastId: Long,
            podcast: PodcastSummary?,
        ): PodcastSummary? {
            if (!podcast?.feedUrl.isNullOrEmpty()) return podcast
            val subscribed = subscriptions.subscriptions.value.firstOrNull { it.id == podcastId }
            if (subscribed != null) return subscribed
            val detail = withTimeoutOrNull(DETAIL_TIMEOUT_MS) { episodes.detail(podcastId) }
            return when (detail) {
                is ApiResult.Ok -> detail.value
                is ApiResult.Err, null -> podcast
            }
        }
    }
