package com.izquierdojl.tolocharadio.data.repo

import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.remote.api.BulkSubscribeBody
import com.izquierdojl.tolocharadio.data.remote.api.PodcastResolveResult
import com.izquierdojl.tolocharadio.data.remote.api.PodcastSearchPage
import com.izquierdojl.tolocharadio.data.remote.api.PodcastSubscriptionList
import com.izquierdojl.tolocharadio.data.remote.api.PodcastWrapper
import com.izquierdojl.tolocharadio.data.remote.api.PodcastsApi
import com.izquierdojl.tolocharadio.data.remote.dto.BulkSubscriptionResult
import com.izquierdojl.tolocharadio.data.remote.dto.PaginationDto
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisodePage
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSearchResult
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.data.remote.dto.SubscribePodcastBody
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class PodcastSubscriptionsRepoTest {
    private val api: PodcastsApi = mockk()
    private val repo = PodcastSubscriptionsRepo(api)

    private val show = PodcastSummary(7L, "https://a.example/f.xml", "Tolocha", isSubscribed = true)

    @Test
    fun `search devuelve resultados`() =
        runTest {
            val r1 = PodcastSearchResult("A", null, "https://a.example/f.xml")
            coEvery { api.search("tol", any()) } returns
                Response.success(PodcastSearchPage(listOf(r1)))
            val r = repo.search("tol")
            assertTrue(r is ApiResult.Ok)
            assertEquals("https://a.example/f.xml", (r as ApiResult.Ok).value.single().feedUrl)
        }

    @Test
    fun `search en blanco no llama a la API`() =
        runTest {
            val r = repo.search("   ")
            assertTrue((r as ApiResult.Err).error is DomainError.Validation)
        }

    @Test
    fun `resolve valida la url antes de red`() =
        runTest {
            val r = repo.resolveFeed("ftp://x")
            assertTrue((r as ApiResult.Err).error is DomainError.Validation)
        }

    @Test
    fun `resolve devuelve podcast y episodios`() =
        runTest {
            val feed = "https://a.example/f.xml"
            val result =
                PodcastResolveResult(
                    podcast = show,
                    episodes = PodcastEpisodePage(listOf(PodcastEpisode(11L, 7L, "E1")), PaginationDto(0, 20, false)),
                )
            coEvery { api.resolve(SubscribePodcastBody(feedUrl = feed)) } returns Response.success(result)

            val r = repo.resolveFeed(feed)

            assertTrue(r is ApiResult.Ok)
            val value = (r as ApiResult.Ok).value
            assertEquals(show, value.podcast)
            assertEquals(11L, value.episodes.items.single().id)
        }

    @Test
    fun `subscribe envia podcastId y refresca suscripciones`() =
        runTest {
            coEvery { api.subscribe(SubscribePodcastBody(podcastId = 7L)) } returns
                Response.success(PodcastWrapper(show))
            coEvery { api.subscriptions() } returns Response.success(PodcastSubscriptionList(listOf(show)))

            val r = repo.subscribe(7L)

            assertTrue(r is ApiResult.Ok)
            assertEquals(listOf(show), repo.subscriptions.value)
            assertEquals(setOf(7L), repo.subscribedIds.value)
            assertEquals(setOf(show.feedUrl), repo.subscribedFeedUrls.value)
            coVerify(exactly = 1) { api.subscriptions() }
        }

    @Test
    fun `subscribe con error no refresca suscripciones`() =
        runTest {
            coEvery { api.subscribe(SubscribePodcastBody(podcastId = 7L)) } returns
                Response.error(
                    503,
                    """{"error":{"code":"UNAVAILABLE","message":"x","status":503}}""".toResponseBody(),
                )

            val r = repo.subscribe(7L)

            assertTrue(r is ApiResult.Err)
            coVerify(exactly = 0) { api.subscriptions() }
            assertTrue(repo.subscriptions.value.isEmpty())
        }

    @Test
    fun `unsubscribe 404 se reconcilia como exito`() =
        runTest {
            coEvery { api.unsubscribe(7L) } returns
                Response.error(404, """{"error":{"code":"NOT_FOUND","message":"x","status":404}}""".toResponseBody())
            val r = repo.unsubscribe(7L)
            assertTrue(r is ApiResult.Ok)
            assertTrue(7L !in repo.subscribedIds.value)
        }

    @Test
    fun `list publica suscripciones y ids`() =
        runTest {
            coEvery { api.subscriptions() } returns Response.success(PodcastSubscriptionList(listOf(show)))
            val r = repo.list()
            assertTrue(r is ApiResult.Ok)
            assertEquals(setOf(7L), repo.subscribedIds.value)
            assertEquals(listOf(show), repo.subscriptions.value)
        }

    @Test
    fun `bulkImport delega feedUrls y devuelve informe`() =
        runTest {
            val bulk = BulkSubscriptionResult(imported = 2, skipped = 1)
            coEvery { api.bulkSubscribe(BulkSubscribeBody(listOf("https://a.example/f.xml"))) } returns
                Response.success(bulk)
            val r = repo.bulkImport(listOf("https://a.example/f.xml"))
            assertTrue(r is ApiResult.Ok)
            assertEquals(2, (r as ApiResult.Ok).value.imported)
        }

    @Test
    fun `exportOpml devuelve el texto`() =
        runTest {
            coEvery { api.exportOpml() } returns Response.success("<opml></opml>".toResponseBody())
            val r = repo.exportOpml()
            assertTrue(r is ApiResult.Ok)
            assertEquals("<opml></opml>", (r as ApiResult.Ok).value)
        }

    @Test
    fun `top envia pais genero y limite y mapea items`() =
        runTest {
            val r1 = PodcastSearchResult("A", "Autor", "https://a.example/f.xml")
            coEvery { api.top("es", "1303", 50) } returns
                Response.success(PodcastSearchPage(listOf(r1)))

            val r = repo.top("es", "1303", 50)

            assertTrue(r is ApiResult.Ok)
            assertEquals("https://a.example/f.xml", (r as ApiResult.Ok).value.single().feedUrl)
        }

    @Test
    fun `top general no envia genero`() =
        runTest {
            val r1 = PodcastSearchResult("A", null, "https://a.example/f.xml")
            coEvery { api.top("es", null, 50) } returns
                Response.success(PodcastSearchPage(listOf(r1)))

            val r = repo.top("es")

            assertTrue(r is ApiResult.Ok)
            assertEquals(listOf(r1), (r as ApiResult.Ok).value)
        }

    @Test
    fun `top propaga errores`() =
        runTest {
            coEvery { api.top("es", null, 50) } returns
                Response.error(
                    503,
                    """{"error":{"code":"DISCOVERY_UNAVAILABLE","message":"x","status":503}}""".toResponseBody(),
                )

            val r = repo.top("es")

            assertTrue((r as ApiResult.Err).error is DomainError.Unavailable)
        }
}
