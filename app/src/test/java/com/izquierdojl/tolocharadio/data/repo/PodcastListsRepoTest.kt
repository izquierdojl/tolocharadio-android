package com.izquierdojl.tolocharadio.data.repo

import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.local.CachedPodcastList
import com.izquierdojl.tolocharadio.data.local.PodcastListsCacheDao
import com.izquierdojl.tolocharadio.data.remote.api.CreateListBody
import com.izquierdojl.tolocharadio.data.remote.api.EpisodeIdBody
import com.izquierdojl.tolocharadio.data.remote.api.OkResult
import com.izquierdojl.tolocharadio.data.remote.api.PodcastListWrapper
import com.izquierdojl.tolocharadio.data.remote.api.PodcastListsWrapper
import com.izquierdojl.tolocharadio.data.remote.api.PodcastQueueWrapper
import com.izquierdojl.tolocharadio.data.remote.api.PodcastsApi
import com.izquierdojl.tolocharadio.data.remote.api.ReorderListBody
import com.izquierdojl.tolocharadio.data.remote.api.UpdateListBody
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastList
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastListSummary
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastQueue
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException

/** Caché en memoria con la misma semántica que el DAO de Room. */
private class FakeListsCache : PodcastListsCacheDao() {
    var rows: List<CachedPodcastList> = emptyList()

    override suspend fun loadAll() = rows.sortedBy { it.position }

    override suspend fun upsertAll(items: List<CachedPodcastList>) {
        rows = rows.filterNot { r -> items.any { it.id == r.id } } + items
    }

    override suspend fun updateItems(
        id: Long,
        itemsJson: String?,
        cachedAt: Long,
    ) {
        rows = rows.map { if (it.id == id) it.copy(itemsJson = itemsJson, cachedAt = cachedAt) else it }
    }

    override suspend fun deleteById(id: Long) {
        rows = rows.filterNot { it.id == id }
    }

    override suspend fun clear() {
        rows = emptyList()
    }
}

private fun <T> error(
    status: Int,
    code: String,
): Response<T> =
    Response.error(
        status,
        """{"error":{"code":"$code","message":"x","status":$status}}""".toResponseBody(),
    )

/** Repositorio de listas de episodios (spec 0065, Red→Green). */
class PodcastListsRepoTest {
    private val api: PodcastsApi = mockk()
    private val cache = FakeListsCache()
    private val queue = QueueRepo(api)
    private val repo = PodcastListsRepo(api, cache, queue)

    private fun summary(
        id: Long,
        name: String = "Lista $id",
        revision: Int = 0,
        count: Int = 0,
    ) = PodcastListSummary(id = id, name = name, revision = revision, episodeCount = count)

    private fun detail(
        id: Long,
        revision: Int = 1,
        vararg episodes: Long,
        name: String = "Lista $id",
    ) = PodcastList(
        id = id,
        name = name,
        revision = revision,
        episodeCount = episodes.size,
        items = episodes.map { PodcastEpisode(it, 7L, "E$it") },
    )

    @Test
    fun `load publica el resumen y lo guarda en cache`() =
        runTest {
            coEvery { api.lists(any()) } returns
                Response.success(PodcastListsWrapper(listOf(summary(1, "A"), summary(2, "B", count = 3))))

            val r = repo.load()

            assertTrue(r is ApiResult.Ok)
            assertEquals(listOf("A", "B"), repo.state.value.lists.map { it.name })
            assertFalse(repo.state.value.stale)
            assertTrue(repo.state.value.loaded)
            assertEquals(listOf(1L, 2L), cache.rows.map { it.id })
            assertEquals(listOf(0, 1), cache.rows.map { it.position })
            assertEquals(3, cache.rows[1].episodeCount)
        }

    @Test
    fun `sin conexion load devuelve la cache en solo lectura`() =
        runTest {
            cache.rows = listOf(CachedPodcastList(1, "Guardada", null, 2, 4, 0, null, 10))
            coEvery { api.lists(any()) } throws IOException("sin red")

            val r = repo.load()

            assertTrue(r is ApiResult.Err && r.error is DomainError.Unavailable)
            assertEquals(listOf("Guardada"), repo.state.value.lists.map { it.name })
            assertEquals(4, repo.state.value.lists.single().episodeCount)
            assertTrue(repo.state.value.stale)
        }

    @Test
    fun `sin conexion y sin cache el estado queda vacio y no cargado`() =
        runTest {
            coEvery { api.lists(any()) } throws IOException("sin red")

            val r = repo.load()

            assertTrue(r is ApiResult.Err)
            assertTrue(repo.state.value.lists.isEmpty())
            assertFalse(repo.state.value.loaded)
        }

    @Test
    fun `load conserva los episodios guardados si la revision no cambia`() =
        runTest {
            cache.rows =
                listOf(
                    CachedPodcastList(1, "A", null, 5, 1, 0, "[{\"id\":9,\"podcastId\":7,\"title\":\"E9\"}]", 1),
                    CachedPodcastList(2, "B", null, 1, 1, 1, "[{\"id\":8,\"podcastId\":7,\"title\":\"E8\"}]", 1),
                )
            coEvery { api.lists(any()) } returns
                Response.success(
                    PodcastListsWrapper(listOf(summary(1, "A", revision = 5), summary(2, "B", revision = 2))),
                )

            repo.load()

            assertNotNull(cache.rows.first { it.id == 1L }.itemsJson)
            assertNull(cache.rows.first { it.id == 2L }.itemsJson)
        }

    @Test
    fun `detail guarda los episodios y los sirve sin conexion`() =
        runTest {
            cache.rows = listOf(CachedPodcastList(3, "L", null, 1, 2, 0, null, 1))
            coEvery { api.list(3) } returns Response.success(PodcastListWrapper(detail(3, 1, 11, 12)))

            val online = repo.detail(3)
            assertTrue(online is ApiResult.Ok && !online.value.stale)
            assertNotNull(cache.rows.single().itemsJson)

            coEvery { api.list(3) } throws IOException("sin red")
            val offline = repo.detail(3)
            assertTrue(offline is ApiResult.Ok)
            offline as ApiResult.Ok
            assertTrue(offline.value.stale)
            assertEquals(listOf(11L, 12L), offline.value.list.items.map { it.id })
            assertEquals("L", offline.value.list.name)
        }

    @Test
    fun `detail sin conexion y sin episodios guardados es un error`() =
        runTest {
            cache.rows = listOf(CachedPodcastList(3, "L", null, 1, 2, 0, null, 1))
            coEvery { api.list(3) } throws IOException("sin red")

            val r = repo.detail(3)

            assertTrue(r is ApiResult.Err && r.error is DomainError.Unavailable)
        }

    @Test
    fun `create anade la lista ordenada por nombre y la guarda`() =
        runTest {
            coEvery { api.lists(any()) } returns Response.success(PodcastListsWrapper(listOf(summary(1, "Zeta"))))
            repo.load()
            coEvery { api.createList(CreateListBody("Alfa", null)) } returns
                Response.success(PodcastListWrapper(detail(2, 0, name = "Alfa")))

            val r = repo.create("Alfa", null)

            assertTrue(r is ApiResult.Ok)
            assertEquals(listOf("Alfa", "Zeta"), repo.state.value.lists.map { it.name })
            assertEquals(setOf(1L, 2L), cache.rows.map { it.id }.toSet())
        }

    @Test
    fun `create con nombre repetido devuelve el conflicto y no cambia el estado`() =
        runTest {
            coEvery { api.createList(any()) } returns error(409, "LIST_NAME_TAKEN")

            val r = repo.create("Repetida", null)

            assertTrue(r is ApiResult.Err)
            r as ApiResult.Err
            assertEquals("LIST_NAME_TAKEN", (r.error as DomainError.Conflict).code)
            assertTrue(repo.state.value.lists.isEmpty())
        }

    @Test
    fun `limite de listas llega como rechazo con su codigo`() =
        runTest {
            coEvery { api.createList(any()) } returns error(400, "LISTS_LIMIT_REACHED")

            val r = repo.create("Otra", null)

            assertTrue(r is ApiResult.Err)
            r as ApiResult.Err
            assertEquals("LISTS_LIMIT_REACHED", (r.error as DomainError.Rejected).code)
        }

    @Test
    fun `update y delete actualizan estado y cache`() =
        runTest {
            coEvery { api.lists(any()) } returns
                Response.success(PodcastListsWrapper(listOf(summary(1, "A"), summary(2, "B"))))
            repo.load()
            coEvery { api.updateList(1, UpdateListBody("Nueva", "desc")) } returns
                Response.success(PodcastListWrapper(detail(1, 1, name = "Nueva").copy(description = "desc")))
            coEvery { api.deleteList(2) } returns Response.success(OkResult())

            assertTrue(repo.update(1, "Nueva", "desc") is ApiResult.Ok)
            assertTrue(repo.delete(2) is ApiResult.Ok)

            assertEquals(listOf("Nueva"), repo.state.value.lists.map { it.name })
            assertEquals("desc", repo.state.value.lists.single().description)
            assertEquals(listOf(1L), cache.rows.map { it.id })
        }

    @Test
    fun `addItem actualiza contador y revision y no duplica`() =
        runTest {
            coEvery { api.lists(any()) } returns Response.success(PodcastListsWrapper(listOf(summary(1, "A"))))
            repo.load()
            coEvery { api.addListItem(1, EpisodeIdBody(11)) } returns
                Response.success(PodcastListWrapper(detail(1, 1, 11)))
            repo.addItem(1, 11)
            coEvery { api.addListItem(1, EpisodeIdBody(11)) } returns
                Response.success(PodcastListWrapper(detail(1, 1, 11)))

            val again = repo.addItem(1, 11)

            assertTrue(again is ApiResult.Ok)
            assertEquals(1, repo.state.value.lists.single().episodeCount)
            assertEquals(1, repo.state.value.lists.single().revision)
        }

    @Test
    fun `removeItem actualiza el resumen`() =
        runTest {
            coEvery { api.lists(any()) } returns
                Response.success(PodcastListsWrapper(listOf(summary(1, "A", revision = 1, count = 2))))
            repo.load()
            coEvery { api.removeListItem(1, 11) } returns Response.success(PodcastListWrapper(detail(1, 2, 12)))

            repo.removeItem(1, 11)

            assertEquals(1, repo.state.value.lists.single().episodeCount)
            assertEquals(2, repo.state.value.lists.single().revision)
        }

    @Test
    fun `reorder envia revision base e ids y publica la nueva revision`() =
        runTest {
            coEvery { api.lists(any()) } returns
                Response.success(PodcastListsWrapper(listOf(summary(1, "A", revision = 4, count = 2))))
            repo.load()
            coEvery { api.reorderList(1, ReorderListBody(4, listOf(2L, 1L))) } returns
                Response.success(PodcastListWrapper(detail(1, 5, 2, 1)))

            val r = repo.reorder(1, 4, listOf(2L, 1L))

            assertTrue(r is ApiResult.Ok)
            assertEquals(5, repo.state.value.lists.single().revision)
        }

    @Test
    fun `reorder con revision obsoleta devuelve el conflicto sin tocar el estado`() =
        runTest {
            coEvery { api.reorderList(1, any()) } returns error(409, "LIST_CONFLICT")

            val r = repo.reorder(1, 4, listOf(2L, 1L))

            assertTrue(r is ApiResult.Err)
            r as ApiResult.Err
            assertEquals("LIST_CONFLICT", (r.error as DomainError.Conflict).code)
            coVerify(exactly = 0) { api.list(any()) }
        }

    @Test
    fun `play publica la cola devuelta por el servidor`() =
        runTest {
            val received =
                PodcastQueue(
                    revision = 12,
                    limit = 200,
                    items = listOf(PodcastEpisode(2, 7, "E2"), PodcastEpisode(3, 7, "E3")),
                    current = PodcastEpisode(1, 7, "E1"),
                )
            coEvery { api.playList(1) } returns Response.success(PodcastQueueWrapper(received))

            val r = repo.play(1)

            assertTrue(r is ApiResult.Ok)
            assertEquals(1L, queue.queue.value.current?.id)
            assertEquals(listOf(2L, 3L), queue.queue.value.items.map { it.id })
        }

    @Test
    fun `play con la lista vacia no toca la cola`() =
        runTest {
            coEvery { api.playList(1) } returns error(400, "LIST_EMPTY")

            val r = repo.play(1)

            assertTrue(r is ApiResult.Err)
            r as ApiResult.Err
            assertEquals("LIST_EMPTY", (r.error as DomainError.Rejected).code)
            assertEquals(QueueState(), queue.queue.value)
        }

    @Test
    fun `listsFor devuelve la marca de pertenencia`() =
        runTest {
            coEvery { api.lists(9) } returns
                Response.success(
                    PodcastListsWrapper(
                        listOf(
                            summary(1, "A").copy(containsEpisode = true),
                            summary(2, "B").copy(containsEpisode = false),
                        ),
                    ),
                )

            val r = repo.listsFor(9)

            assertTrue(r is ApiResult.Ok)
            r as ApiResult.Ok
            assertEquals(listOf(true, false), r.value.lists.map { it.containsEpisode })
            assertFalse(r.value.stale)
        }

    @Test
    fun `listsFor sin conexion usa la cache y marca los episodios conocidos`() =
        runTest {
            cache.rows =
                listOf(
                    CachedPodcastList(1, "A", null, 1, 1, 0, "[{\"id\":9,\"podcastId\":7,\"title\":\"E9\"}]", 1),
                    CachedPodcastList(2, "B", null, 1, 0, 1, null, 1),
                )
            coEvery { api.lists(9) } throws IOException("sin red")

            val r = repo.listsFor(9)

            assertTrue(r is ApiResult.Ok)
            r as ApiResult.Ok
            assertTrue(r.value.stale)
            assertEquals(listOf(true, false), r.value.lists.map { it.containsEpisode == true })
        }

    @Test
    fun `clear vacia el estado de la cuenta anterior`() =
        runTest {
            coEvery { api.lists(any()) } returns Response.success(PodcastListsWrapper(listOf(summary(1, "A"))))
            repo.load()

            repo.clear()

            assertTrue(repo.state.value.lists.isEmpty())
            assertFalse(repo.state.value.loaded)
        }

    // -- Listas inteligentes (spec 0067, US3) --

    private fun smartSummary(id: Long = 9) =
        PodcastListSummary(
            id = id,
            name = "Smart",
            revision = 2,
            episodeCount = 1,
            kind = "smart",
            rules = com.izquierdojl.tolocharadio.data.remote.dto.SmartListRules(status = "unplayed"),
        )

    @Test
    fun `load conserva kind y reglas y nunca guarda episodios de una smart`() =
        runTest {
            coEvery { api.lists(any()) } returns Response.success(PodcastListsWrapper(listOf(smartSummary())))
            coEvery { api.list(9) } returns
                Response.success(
                    PodcastListWrapper(
                        PodcastList(
                            id = 9,
                            name = "Smart",
                            revision = 2,
                            episodeCount = 1,
                            items = listOf(PodcastEpisode(11, 7, "E11")),
                            kind = "smart",
                            rules = smartSummary().rules,
                        ),
                    ),
                )

            repo.load()
            repo.detail(9)

            val cached = cache.rows.single()
            assertEquals("smart", cached.kind)
            assertTrue(cached.rulesJson!!.contains("unplayed"))
            assertNull(cached.itemsJson)
            assertEquals("smart", repo.state.value.lists.single().kind)
        }

    @Test
    fun `listsFor filtra las inteligentes online y offline`() =
        runTest {
            coEvery { api.lists(9) } returns
                Response.success(
                    PodcastListsWrapper(
                        listOf(
                            summary(1, "Manual").copy(containsEpisode = true),
                            smartSummary().copy(containsEpisode = true),
                        ),
                    ),
                )

            val online = repo.listsFor(9) as ApiResult.Ok
            assertEquals(listOf(1L), online.value.lists.map { it.id })

            cache.rows =
                listOf(
                    CachedPodcastList(1, "Manual", null, 1, 1, 0, "[{\"id\":9,\"podcastId\":7,\"title\":\"E9\"}]", 1),
                    CachedPodcastList(
                        9,
                        "Smart",
                        null,
                        1,
                        1,
                        1,
                        null,
                        1,
                        kind = "smart",
                        rulesJson = "{}",
                    ),
                )
            coEvery { api.lists(9) } throws IOException("sin red")

            val offline = repo.listsFor(9) as ApiResult.Ok
            assertTrue(offline.value.stale)
            assertEquals(listOf(1L), offline.value.lists.map { it.id })
            assertEquals(listOf(true), offline.value.lists.map { it.containsEpisode })
        }

    @Test
    fun `updateSmartRules envia solo las reglas`() =
        runTest {
            val rules = com.izquierdojl.tolocharadio.data.remote.dto.SmartListRules(limit = 25)
            var seen: UpdateListBody? = null
            coEvery { api.updateList(9, any()) } coAnswers {
                seen = secondArg()
                Response.success(
                    PodcastListWrapper(
                        PodcastList(id = 9, name = "Smart", revision = 3, kind = "smart", rules = rules),
                    ),
                )
            }

            val r = repo.updateSmartRules(9, rules)

            assertTrue(r is ApiResult.Ok)
            assertEquals(rules, seen?.rules)
            assertNull(seen?.name)
            assertNull(seen?.description)
        }

    @Test
    fun `preview propaga el error codificado sin tocar el estado`() =
        runTest {
            coEvery { api.previewList(any()) } returns
                error<com.izquierdojl.tolocharadio.data.remote.dto.PodcastListPreview>(400, "VALIDATION_ERROR")
            val before = repo.state.value

            val r = repo.preview(com.izquierdojl.tolocharadio.data.remote.dto.SmartListRules())

            assertTrue(r is ApiResult.Err)
            assertEquals(before, repo.state.value)
        }

    @Test
    fun `create manual sigue enviando el cuerpo de siempre`() =
        runTest {
            var seen: CreateListBody? = null
            coEvery { api.createList(any()) } coAnswers {
                seen = firstArg()
                Response.success(PodcastListWrapper(detail(4, 0)))
            }

            val r = repo.create("Coche", null)

            assertTrue(r is ApiResult.Ok)
            assertEquals("Coche", seen?.name)
            assertNull(seen?.kind)
            assertNull(seen?.rules)
        }

    @Test
    fun `respuesta antigua sin kind ni rules se trata como manual`() =
        runTest {
            coEvery { api.lists(any()) } returns Response.success(PodcastListsWrapper(listOf(summary(3, "Vieja"))))
            coEvery { api.list(3) } returns Response.success(PodcastListWrapper(detail(3, 1, 11)))

            repo.load()
            val loaded = repo.state.value.lists.single()

            assertEquals("manual", loaded.kind)
            assertNull(loaded.rules)
            assertEquals("manual", cache.rows.single().kind)
        }
}
