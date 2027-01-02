package com.izquierdojl.tolocharadio.feature.podcasts.share

import app.cash.turbine.test
import com.izquierdojl.tolocharadio.MainDispatcherRule
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.core.network.FieldError
import com.izquierdojl.tolocharadio.core.ui.components.ShareTarget
import com.izquierdojl.tolocharadio.data.local.InstancePrefs
import com.izquierdojl.tolocharadio.data.remote.dto.CreatedShareDto
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.data.remote.dto.SharedLinkDto
import com.izquierdojl.tolocharadio.data.repo.PodcastCapabilities
import com.izquierdojl.tolocharadio.data.repo.ServerBaseUrl
import com.izquierdojl.tolocharadio.data.repo.ShareSubject
import com.izquierdojl.tolocharadio.data.repo.SharesRepo
import com.izquierdojl.tolocharadio.data.repo.SystemRepo
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodeSessionCoordinator
import com.izquierdojl.tolocharadio.domain.podcasts.ResolveSharePodcastUseCase
import com.izquierdojl.tolocharadio.domain.podcasts.ShareKind
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Compartir episodios (T006) y podcasts (T016), spec 0076. */
class ShareViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val resolve: ResolveSharePodcastUseCase = mockk()
    private val prefs: InstancePrefs = mockk()

    private val serverHost = "servidor.privado.example"
    private val serverUrl = "https://$serverHost"
    private val podcastLink = "https://programa.example/episodio"
    private val podcast =
        PodcastSummary(
            id = 7,
            feedUrl = "https://feed.example/rss?clave=secreta",
            title = "Programa",
            author = "Autor",
            link = podcastLink,
        )
    private val episode =
        PodcastEpisode(
            id = 11,
            podcastId = 7,
            title = "Episodio de prueba",
        )

    private val system: SystemRepo = mockk()
    private val shares: SharesRepo = mockk()
    private val coordinator: EpisodeSessionCoordinator = mockk()
    private val logger: ShareErrorLogger = mockk(relaxed = true)
    private val created =
        CreatedShareDto(
            SharedLinkDto(3, "episode", 7, "Programa", 11, "Episodio de prueba", 0, 1),
            "/compartido/abc",
        )

    private fun vm(sharing: Boolean = false): ShareViewModel {
        every { prefs.baseUrl } returns flowOf(serverUrl)
        coEvery { system.podcastCapabilities(any()) } returns
            ApiResult.Ok(PodcastCapabilities(podcasts = true, sharing = sharing))
        every { coordinator.positionSecOf(any()) } returns null
        return buildVm()
    }

    private fun buildVm(): ShareViewModel {
        val server = ServerBaseUrl("$serverUrl/")
        return ShareViewModel(resolve, prefs, system, shares, server, coordinator, logger)
    }

    private fun choosing(v: ShareViewModel) = v.linkUi.value as ShareLinkUi.Choosing

    private fun openedForEpisode(position: Long? = null): ShareViewModel {
        val v = vm(sharing = true)
        every { coordinator.positionSecOf(episode.id) } returns position
        v.share(ShareTarget.Episode(episode, podcast))
        return v
    }

    @Test
    fun `sin capacidad no se abre el dialogo`() =
        runTest {
            coEvery { resolve(any(), any()) } returns podcast
            val v = vm(sharing = false)

            v.share(ShareTarget.Episode(episode, podcast))

            assertEquals(ShareLinkUi.Hidden, v.linkUi.value)
        }

    @Test
    fun `con error al consultar la capacidad se comparte texto`() =
        runTest {
            val v = vm()
            coEvery { system.podcastCapabilities(any()) } returns ApiResult.Err(DomainError.Unavailable(""))

            v.events.test {
                v.share(ShareTarget.Podcast(podcast))

                assertEquals(ShareKind.PODCAST, awaitItem().kind)
                assertEquals(ShareLinkUi.Hidden, v.linkUi.value)
            }
        }

    @Test
    fun `si la capacidad tarda mas de dos segundos se comparte texto`() =
        runTest {
            val v = vm()
            coEvery { system.podcastCapabilities(any()) } coAnswers {
                CompletableDeferred<ApiResult<PodcastCapabilities>>().await()
            }

            v.events.test {
                v.share(ShareTarget.Podcast(podcast))

                assertEquals(ShareKind.PODCAST, awaitItem().kind)
            }
        }

    @Test
    fun `con capacidad se elige con 30 dias y sin posicion marcada`() =
        runTest {
            val v = openedForEpisode(position = 75)

            assertEquals(30, choosing(v).days)
            assertEquals(75L, choosing(v).startSec)
            assertFalse(choosing(v).startSelected)
        }

    @Test
    fun `un podcast no ofrece posicion`() =
        runTest {
            val v = vm(sharing = true)

            v.share(ShareTarget.Podcast(podcast))

            assertNull(choosing(v).startSec)
        }

    @Test
    fun `un doble confirmar crea un solo enlace y creando no se cierra`() =
        runTest {
            val pending = CompletableDeferred<ApiResult<CreatedShareDto>>()
            coEvery { shares.create(any(), any()) } coAnswers { pending.await() }
            val v = openedForEpisode()

            v.confirm()
            v.confirm()
            v.dismiss()

            assertTrue(v.linkUi.value is ShareLinkUi.Creating)
            coVerify(exactly = 1) { shares.create(ShareSubject.Episode(11), 30) }
        }

    @Test
    fun `al crear se muestra el enlace con la posicion elegida y se abre el panel una vez`() =
        runTest {
            coEvery { shares.create(any(), any()) } returns ApiResult.Ok(created)
            val v = openedForEpisode(position = 75)
            v.selectDays(7)
            v.selectStart(true)

            v.events.test {
                v.confirm()

                val url = "$serverUrl/compartido/abc?t=75"
                assertTrue(awaitItem().text.endsWith(url))
                assertEquals(url, (v.linkUi.value as ShareLinkUi.Created).url)
                expectNoEvents()
            }
            coVerify { shares.create(ShareSubject.Episode(11), 7) }
        }

    @Test
    fun `un error vuelve a elegir con el mensaje del servidor y lo registra`() =
        runTest {
            val error = DomainError.Rejected("SHARE_LIMIT_REACHED", "Máximo alcanzado")
            coEvery { shares.create(any(), any()) } returns ApiResult.Err(error)
            val v = openedForEpisode()

            v.confirm()

            assertEquals("Máximo alcanzado", choosing(v).error)
            assertFalse(choosing(v).canEditServer)
            verify { logger.log("create", error) }
        }

    @Test
    fun `un 422 muestra un texto propio`() =
        runTest {
            val error = DomainError.Validation(listOf(FieldError("x", "texto técnico")))
            coEvery { shares.create(any(), any()) } returns ApiResult.Err(error)
            val v = openedForEpisode()

            v.confirm()

            assertFalse(choosing(v).error!!.contains("técnico"))
        }

    @Test
    fun `un fallo de credenciales permite revisar el servidor una sola vez`() =
        runTest {
            coEvery { shares.create(any(), any()) } returns
                ApiResult.Err(DomainError.Unauthorized("UNAUTHORIZED"))
            val v = openedForEpisode()
            v.confirm()
            assertTrue(choosing(v).canEditServer)

            v.editServerRequests.test {
                v.requestEditServer()
                v.requestEditServer()

                awaitItem()
                expectNoEvents()
            }
            assertEquals(ShareLinkUi.Hidden, v.linkUi.value)
        }

    @Test
    fun `episodio emite un ShareContent una sola vez`() =
        runTest {
            coEvery { resolve(any(), any()) } returns podcast
            val v = vm()

            v.events.test {
                v.share(ShareTarget.Episode(episode, podcast))

                val event = awaitItem()
                assertEquals(ShareKind.EPISODE, event.kind)
                assertEquals(episode.title, event.subject)
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `el enlace usa el servidor de preferencias y su host no aparece en el texto`() =
        runTest {
            coEvery { resolve(any(), any()) } returns podcast
            val v = vm()

            v.events.test {
                v.share(ShareTarget.Episode(episode, null))

                val event = awaitItem()
                assertTrue(event.text.contains(episode.title))
                assertTrue(event.text.contains(podcast.title))
                assertTrue(event.text.contains(podcastLink))
                assertFalse(event.text.contains(serverHost))
                assertFalse(event.text.contains("feed.example"))
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `una pulsacion nueva cancela la anterior y solo emite un evento`() =
        runTest {
            coEvery { resolve(any(), any()) } coAnswers {
                CompletableDeferred<PodcastSummary?>().await()
            }
            val v = vm()

            v.events.test {
                v.share(ShareTarget.Episode(episode, null))
                v.share(ShareTarget.Podcast(podcast))

                val event = awaitItem()
                assertEquals(ShareKind.PODCAST, event.kind)
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `podcast emite contenido PODCAST sin resolver programa`() =
        runTest {
            coEvery { resolve(any(), any()) } returns null
            val v = vm()

            v.events.test {
                v.share(ShareTarget.Podcast(podcast))

                val event = awaitItem()
                assertEquals(ShareKind.PODCAST, event.kind)
                assertEquals(podcast.title, event.subject)
                assertTrue(event.text.contains(podcast.author!!))
                assertFalse(event.text.contains(serverHost))
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
            coVerify(exactly = 0) { resolve(any(), any()) }
        }
}
