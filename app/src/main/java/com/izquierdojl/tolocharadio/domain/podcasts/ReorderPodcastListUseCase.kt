package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastList
import com.izquierdojl.tolocharadio.data.repo.PodcastListsRepo
import javax.inject.Inject

/** Resultado de guardar un nuevo orden. */
sealed interface ReorderOutcome {
    /** El servidor aceptó el orden; [list] trae la revisión nueva. */
    data class Saved(val list: PodcastList) : ReorderOutcome

    /** No se pudo guardar: la UI vuelve a [order] y muestra [message]. */
    data class Restored(val order: List<Long>, val message: String) : ReorderOutcome

    /** Otro dispositivo cambió la lista: se recargó con [list] y se avisa con [message]. */
    data class Reloaded(val list: PodcastList, val message: String) : ReorderOutcome
}

/**
 * Reordena los episodios de una lista con revisión optimista (spec 0065,
 * research D6; data-model.md `PodcastListSummary.revision`). Un conflicto
 * recarga el detalle del servidor; cualquier otro error devuelve el orden
 * anterior para que el arrastre no deje la pantalla inconsistente.
 */
class ReorderPodcastListUseCase
    @Inject
    constructor(private val repo: PodcastListsRepo) {
        private suspend fun reload(listId: Long): PodcastList? = (repo.detail(listId) as? ApiResult.Ok)?.value?.list

        /** Mueve [from] a [to] y devuelve la permutación completa; sin cambios si los índices no valen. */
        fun move(
            order: List<Long>,
            from: Int,
            to: Int,
        ): List<Long> {
            if (from !in order.indices || to !in order.indices || from == to) return order
            return order.toMutableList().apply { add(to, removeAt(from)) }
        }

        suspend fun save(
            listId: Long,
            baseRevision: Int,
            previous: List<Long>,
            order: List<Long>,
        ): ReorderOutcome =
            when (val r = repo.reorder(listId, baseRevision, order)) {
                is ApiResult.Ok -> ReorderOutcome.Saved(r.value)
                is ApiResult.Err -> {
                    val message = r.error.toListMessage()
                    val reloaded = if (r.error is DomainError.Conflict) reload(listId) else null
                    if (reloaded != null) {
                        ReorderOutcome.Reloaded(reloaded, message)
                    } else {
                        ReorderOutcome.Restored(previous, message)
                    }
                }
            }
    }
