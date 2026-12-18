package com.izquierdojl.tolocharadio.data.repo

import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.data.remote.api.PodcastDismissResult
import com.izquierdojl.tolocharadio.data.remote.api.PodcastProgressValue
import com.izquierdojl.tolocharadio.data.remote.api.PodcastProgressWrapper
import com.izquierdojl.tolocharadio.data.remote.api.PodcastsApi
import com.izquierdojl.tolocharadio.data.remote.dto.ReportEpisodeProgressBody
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

/** Progreso: reporte, keepalive y descarte (T036, Red→Green). */
@OptIn(ExperimentalCoroutinesApi::class)
class ProgressRepoTest {
    private val api: PodcastsApi = mockk()
    private val repo = ProgressRepo(api)

    private fun wrapper() = PodcastProgressWrapper(PodcastProgressValue(120, 3600, false, null, 5))

    @Test
    fun `load mapea el progreso`() =
        runTest {
            coEvery { api.progress(11L) } returns Response.success(wrapper())
            val r = repo.load(11L)
            assertTrue(r is ApiResult.Ok)
            assertEquals(120L, (r as ApiResult.Ok).value?.positionSec)
        }

    @Test
    fun `report envia sesion secuencia y posicion`() =
        runTest {
            coEvery {
                api.reportProgress(
                    11L,
                    ReportEpisodeProgressBody(
                        sessionId = "s1",
                        sequence = 3,
                        positionSec = 60,
                        listenedMs = 30_000,
                        source = "android",
                    ),
                )
            } returns Response.success(wrapper())
            val r = repo.report(11L, "s1", 3, 60, listenedMs = 30_000)
            assertTrue(r is ApiResult.Ok)
        }

    @Test
    fun `report respeta listenedMs aunque difiera de la posicion`() =
        runTest {
            coEvery {
                api.reportProgress(
                    11L,
                    ReportEpisodeProgressBody(
                        sessionId = "s3",
                        sequence = 4,
                        positionSec = 1_200,
                        listenedMs = 5_000,
                        source = "android",
                    ),
                )
            } returns Response.success(wrapper())
            val r = repo.report(11L, "s3", 4, 1_200, listenedMs = 5_000)
            assertTrue(r is ApiResult.Ok)
        }

    @Test
    fun `report incluye listenedMs y completed para desmarcar`() =
        runTest {
            coEvery {
                api.reportProgress(
                    11L,
                    ReportEpisodeProgressBody(
                        sessionId = "s2",
                        sequence = 1,
                        positionSec = 0,
                        listenedMs = 0,
                        durationSec = 100,
                        completed = false,
                        source = "android",
                    ),
                )
            } returns Response.success(wrapper())
            val r = repo.report(11L, "s2", 1, 0, durationSec = 100, listenedMs = 0, completed = false)
            assertTrue(r is ApiResult.Ok)
        }

    @Test
    fun `keepalive devuelve el progreso con su fecha de escritura`() =
        runTest {
            coEvery { api.keepaliveProgress(11L, any()) } returns Response.success(wrapper())
            val r = repo.keepalive(11L, "s1", 1, 60, listenedMs = 1_000)
            assertEquals(5L, (r as ApiResult.Ok).value.updatedAt)
        }

    @Test
    fun `dismiss devuelve el flag del servidor`() =
        runTest {
            coEvery { api.dismiss(11L) } returns Response.success(PodcastDismissResult(true))
            val r = repo.dismiss(11L)
            assertTrue(r is ApiResult.Ok)
            assertEquals(true, (r as ApiResult.Ok).value)
        }

    @Test
    fun `report con completed emite el episodio en progressChanged`() =
        runTest {
            coEvery { api.reportProgress(11L, any()) } returns Response.success(wrapper())
            val received =
                async(UnconfinedTestDispatcher(testScheduler), start = CoroutineStart.UNDISPATCHED) {
                    repo.progressChanged.first()
                }

            repo.report(11L, "s1", 1, 1_800, listenedMs = 1_800_000, completed = true)
            advanceUntilIdle()

            assertEquals(11L, received.await())
        }

    @Test
    fun `report sin completed no emite en progressChanged`() =
        runTest {
            coEvery { api.reportProgress(11L, any()) } returns Response.success(wrapper())
            val received =
                async(UnconfinedTestDispatcher(testScheduler), start = CoroutineStart.UNDISPATCHED) {
                    repo.progressChanged.first()
                }

            repo.report(11L, "s1", 1, 60, listenedMs = 30_000, completed = null)
            advanceUntilIdle()

            assertFalse(received.isCompleted)
            received.cancel()
        }

    @Test
    fun `keepalive y error no emiten en progressChanged`() =
        runTest {
            coEvery { api.keepaliveProgress(11L, any()) } returns Response.success(wrapper())
            coEvery { api.reportProgress(11L, any()) } returns
                Response.error(500, """{"error":{"code":"UNAVAILABLE","message":"x","status":500}}""".toResponseBody())
            val received =
                async(UnconfinedTestDispatcher(testScheduler), start = CoroutineStart.UNDISPATCHED) {
                    repo.progressChanged.first()
                }

            repo.keepalive(11L, "s1", 1, 60, listenedMs = 1_000)
            repo.report(11L, "s1", 2, 60, listenedMs = 1_000, completed = true)
            advanceUntilIdle()

            assertFalse(received.isCompleted)
            received.cancel()
        }
}
