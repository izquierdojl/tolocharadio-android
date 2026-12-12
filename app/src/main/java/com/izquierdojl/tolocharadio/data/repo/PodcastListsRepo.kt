package com.izquierdojl.tolocharadio.data.repo

import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.core.network.TolochaJson
import com.izquierdojl.tolocharadio.core.network.safeCodedCall
import com.izquierdojl.tolocharadio.data.local.CachedPodcastList
import com.izquierdojl.tolocharadio.data.local.PodcastListsCacheDao
import com.izquierdojl.tolocharadio.data.remote.api.CreateListBody
import com.izquierdojl.tolocharadio.data.remote.api.EpisodeIdBody
import com.izquierdojl.tolocharadio.data.remote.api.PodcastListWrapper
import com.izquierdojl.tolocharadio.data.remote.api.PodcastsApi
import com.izquierdojl.tolocharadio.data.remote.api.PreviewListBody
import com.izquierdojl.tolocharadio.data.remote.api.ReorderListBody
import com.izquierdojl.tolocharadio.data.remote.api.UpdateListBody
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastList
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastListPreview
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastListSummary
import com.izquierdojl.tolocharadio.data.remote.dto.SmartListRules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.ListSerializer
import javax.inject.Inject
import javax.inject.Singleton

/** Índice de listas: [stale] indica que viene de la caché sin conexión. */
data class PodcastListsState(
    val lists: List<PodcastListSummary> = emptyList(),
    val stale: Boolean = false,
    val loaded: Boolean = false,
)

/** Detalle de una lista; [stale] si sus episodios salen de la caché. */
data class PodcastListDetail(
    val list: PodcastList,
    val stale: Boolean = false,
)

/** Listas del usuario marcadas por pertenencia de un episodio. */
data class PodcastListsForEpisode(
    val lists: List<PodcastListSummary>,
    val stale: Boolean = false,
)

/**
 * Listas de episodios del usuario (spec 0065). El servidor es la verdad:
 * la caché Room solo sirve para consultar sin conexión y las mutaciones
 * exigen red. Los 400 con código de negocio llegan como
 * [DomainError.Rejected].
 */
@Singleton
@Suppress("TooManyFunctions")
class PodcastListsRepo
    @Inject
    constructor(
        private val api: PodcastsApi,
        private val cache: PodcastListsCacheDao,
        private val queue: QueueRepo,
    ) {
        private val _state = MutableStateFlow(PodcastListsState())
        val state: StateFlow<PodcastListsState> = _state.asStateFlow()

        private val itemsSerializer = ListSerializer(PodcastEpisode.serializer())

        /** Carga el índice; sin conexión sirve la caché en modo solo lectura. */
        suspend fun load(): ApiResult<PodcastListsState> =
            when (val r = safeCodedCall { api.lists(null) }) {
                is ApiResult.Ok -> {
                    persist(r.value.lists)
                    _state.value = PodcastListsState(r.value.lists, stale = false, loaded = true)
                    ApiResult.Ok(_state.value)
                }
                is ApiResult.Err -> {
                    if (r.error is DomainError.Unavailable) {
                        val rows = cache.loadAll()
                        _state.value =
                            PodcastListsState(rows.map { it.toSummary() }, stale = true, loaded = rows.isNotEmpty())
                    }
                    r
                }
            }

        /** Detalle con episodios; sin conexión usa los episodios guardados. */
        suspend fun detail(id: Long): ApiResult<PodcastListDetail> =
            when (val r = safeCodedCall { api.list(id) }) {
                is ApiResult.Ok -> {
                    applyList(r.value.list)
                    ApiResult.Ok(PodcastListDetail(r.value.list))
                }
                is ApiResult.Err -> {
                    when (r.error) {
                        is DomainError.Unavailable -> offlineDetail(id) ?: r
                        is DomainError.NotFound -> {
                            drop(id)
                            r
                        }
                        else -> r
                    }
                }
            }

        suspend fun create(
            name: String,
            description: String?,
        ): ApiResult<PodcastList> =
            mutate({ api.createList(CreateListBody(name, description)) }) { list ->
                publish(_state.value.lists + list.toSummary(), mapOf(list.id to encode(list.items)))
            }

        suspend fun update(
            id: Long,
            name: String,
            description: String?,
        ): ApiResult<PodcastList> = mutate({ api.updateList(id, UpdateListBody(name, description)) }, ::replace)

        /** Crea una lista inteligente con el objeto de reglas completo (spec 0067). */
        suspend fun createSmart(
            name: String,
            description: String?,
            rules: SmartListRules,
        ): ApiResult<PodcastList> =
            mutate(
                { api.createList(CreateListBody(name, description, kind = "smart", rules = rules)) },
            ) { list ->
                publish(_state.value.lists + list.toSummary(), mapOf(list.id to encode(list.items)))
            }

        /**
         * Edita solo las reglas de una lista inteligente (spec 0067): el `PATCH`
         * no lleva nombre, descripción ni `kind`; la revisión la decide el servidor.
         */
        suspend fun updateSmartRules(
            id: Long,
            rules: SmartListRules,
        ): ApiResult<PodcastList> = mutate({ api.updateList(id, UpdateListBody(rules = rules)) }, ::replace)

        /** Vista previa de reglas sin persistir (spec 0067); no toca estado ni caché. */
        suspend fun preview(rules: SmartListRules): ApiResult<PodcastListPreview> =
            safeCodedCall { api.previewList(PreviewListBody(rules)) }

        suspend fun delete(id: Long): ApiResult<Unit> =
            when (val r = safeCodedCall { api.deleteList(id) }) {
                is ApiResult.Ok -> {
                    drop(id)
                    ApiResult.Ok(Unit)
                }
                is ApiResult.Err -> {
                    if (r.error is DomainError.NotFound) drop(id)
                    r
                }
            }

        suspend fun addItem(
            listId: Long,
            episodeId: Long,
        ): ApiResult<PodcastList> = mutate({ api.addListItem(listId, EpisodeIdBody(episodeId)) }, ::replace)

        suspend fun removeItem(
            listId: Long,
            episodeId: Long,
        ): ApiResult<PodcastList> = mutate({ api.removeListItem(listId, episodeId) }) { list -> replace(list) }

        /** Reordena con la revisión base conocida (un conflicto lo resuelve `ReorderPodcastListUseCase`). */
        suspend fun reorder(
            listId: Long,
            baseRevision: Int,
            episodeIds: List<Long>,
        ): ApiResult<PodcastList> {
            val body = ReorderListBody(baseRevision, episodeIds)
            return mutate({ api.reorderList(listId, body) }, ::replace)
        }

        /** Sustituye la cola por la lista; con la lista vacía la cola queda intacta. */
        suspend fun play(listId: Long): ApiResult<QueueState> =
            when (val r = safeCodedCall { api.playList(listId) }) {
                is ApiResult.Ok -> ApiResult.Ok(queue.applyQueue(r.value.queue))
                is ApiResult.Err -> r
            }

        /**
         * Listas con `containsEpisode`; sin conexión se deduce de los episodios
         * guardados. Solo devuelve manuales: una inteligente nunca es destino de
         * «Añadir a lista» (spec 0067, FR-008).
         */
        suspend fun listsFor(episodeId: Long): ApiResult<PodcastListsForEpisode> =
            when (val r = safeCodedCall { api.lists(episodeId) }) {
                is ApiResult.Ok ->
                    ApiResult.Ok(PodcastListsForEpisode(r.value.lists.filterNot { it.isSmart }))
                is ApiResult.Err -> {
                    val rows =
                        if (r.error is DomainError.Unavailable) {
                            cache.loadAll().filterNot { it.kind == "smart" }
                        } else {
                            emptyList()
                        }
                    if (rows.isEmpty()) {
                        r
                    } else {
                        ApiResult.Ok(
                            PodcastListsForEpisode(
                                rows.map { row ->
                                    row.toSummary().copy(
                                        containsEpisode = row.itemsJson?.let { contains(it, episodeId) },
                                    )
                                },
                                stale = true,
                            ),
                        )
                    }
                }
            }

        /** Descarta el estado de la cuenta anterior (la caché la limpia `CacheManager`). */
        fun clear() {
            _state.value = PodcastListsState()
        }

        private suspend fun mutate(
            call: suspend () -> retrofit2.Response<PodcastListWrapper>,
            onOk: suspend (PodcastList) -> Unit,
        ): ApiResult<PodcastList> =
            when (val r = safeCodedCall(call)) {
                is ApiResult.Ok -> {
                    onOk(r.value.list)
                    ApiResult.Ok(r.value.list)
                }
                is ApiResult.Err -> r
            }

        private suspend fun replace(list: PodcastList) {
            val current = _state.value.lists
            val next = current.map { if (it.id == list.id) list.toSummary() else it }
            publish(next, mapOf(list.id to encode(list.items)))
        }

        private suspend fun applyList(list: PodcastList) {
            if (_state.value.lists.any { it.id == list.id }) {
                replace(list)
            } else {
                cache.updateItems(list.id, encode(list.items), System.currentTimeMillis())
            }
        }

        private suspend fun drop(id: Long) {
            _state.value = _state.value.copy(lists = _state.value.lists.filterNot { it.id == id })
            cache.deleteById(id)
        }

        private suspend fun publish(
            lists: List<PodcastListSummary>,
            itemsOverride: Map<Long, String?>,
        ) {
            val sorted = lists.sortedBy { it.name.lowercase() }
            persist(sorted, itemsOverride)
            _state.value = PodcastListsState(sorted, stale = false, loaded = true)
        }

        /** Guarda el índice; conserva los episodios en caché si la revisión no cambió. */
        private suspend fun persist(
            lists: List<PodcastListSummary>,
            itemsOverride: Map<Long, String?> = emptyMap(),
        ) {
            val existing = cache.loadAll().associateBy { it.id }
            val now = System.currentTimeMillis()
            cache.replaceAll(
                lists.mapIndexed { index, l ->
                    val old = existing[l.id]
                    // En smart el contenido cambia sin cambiar la revisión: nunca
                    // se conservan episodios cacheados (spec 0067, research D3).
                    val items =
                        when {
                            l.isSmart -> null
                            l.id in itemsOverride -> itemsOverride[l.id]
                            old != null && old.revision == l.revision -> old.itemsJson
                            else -> null
                        }
                    CachedPodcastList(
                        l.id,
                        l.name,
                        l.description,
                        l.revision,
                        l.episodeCount,
                        index,
                        items,
                        now,
                        kind = l.kind,
                        rulesJson = encodeRules(l.rules),
                    )
                },
            )
        }

        private suspend fun offlineDetail(id: Long): ApiResult.Ok<PodcastListDetail>? {
            val row = cache.loadAll().firstOrNull { it.id == id } ?: return null
            // Una smart nunca sirve episodios cacheados como frescos (spec 0067).
            if (row.kind == "smart") return null
            val json = row.itemsJson ?: return null
            val summary = row.toSummary()
            val list =
                PodcastList(
                    id = summary.id,
                    name = summary.name,
                    description = summary.description,
                    revision = summary.revision,
                    episodeCount = summary.episodeCount,
                    items = decode(json),
                    kind = summary.kind,
                    rules = summary.rules,
                )
            return ApiResult.Ok(PodcastListDetail(list, stale = true))
        }

        private fun CachedPodcastList.toSummary() =
            PodcastListSummary(
                id = id,
                name = name,
                description = description,
                revision = revision,
                episodeCount = episodeCount,
                kind = kind,
                rules = rulesJson?.let(::decodeRules),
            )

        private fun encodeRules(rules: SmartListRules?): String? =
            rules?.let { TolochaJson.encodeToString(SmartListRules.serializer(), it) }

        private fun decodeRules(json: String): SmartListRules? =
            runCatching { TolochaJson.decodeFromString(SmartListRules.serializer(), json) }.getOrNull()

        private fun contains(
            json: String,
            episodeId: Long,
        ) = decode(json).any { it.id == episodeId }

        private fun encode(items: List<PodcastEpisode>): String = TolochaJson.encodeToString(itemsSerializer, items)

        private fun decode(json: String): List<PodcastEpisode> =
            runCatching { TolochaJson.decodeFromString(itemsSerializer, json) }.getOrDefault(emptyList())
    }
