package com.izquierdojl.tolocharadio.feature.podcasts.share

import app.cash.turbine.test
import com.izquierdojl.tolocharadio.MainDispatcherRule
import com.izquierdojl.tolocharadio.core.ui.components.ShareTarget
import com.izquierdojl.tolocharadio.data.local.InstancePrefs
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.domain.podcasts.ResolveSharePodcastUseCase
import com.izquierdojl.tolocharadio.domain.podcasts.ShareKind
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    private fun vm(): ShareViewModel {
        every { prefs.baseUrl } returns flowOf(serverUrl)
        return ShareViewModel(resolve, prefs)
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
