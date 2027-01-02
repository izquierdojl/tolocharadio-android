package com.izquierdojl.tolocharadio.data.repo

import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.remote.api.SharesApi
import com.izquierdojl.tolocharadio.data.remote.dto.CreateShareBody
import com.izquierdojl.tolocharadio.data.remote.dto.CreatedShareDto
import com.izquierdojl.tolocharadio.data.remote.dto.SharedLinkDto
import com.izquierdojl.tolocharadio.data.remote.dto.SharedLinksDto
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Response

/** Enlaces compartidos: crear, listar y retirar (T029). */
class SharesRepoTest {
    private val api: SharesApi = mockk()
    private val repo = SharesRepo(api)
    private val link = SharedLinkDto(3, "podcast", 7, "Programa", null, null, 1000, 2000)

    @Test
    fun `crear un episodio envia solo episodeId`() =
        runTest {
            val created = CreatedShareDto(link, "/compartido/abc")
            coEvery { api.create(any()) } returns Response.success(created)

            val result = repo.create(ShareSubject.Episode(42), expiresInDays = 7)

            assertEquals(ApiResult.Ok(created), result)
            coVerify { api.create(CreateShareBody(episodeId = 42, expiresInDays = 7)) }
        }

    @Test
    fun `crear un podcast envia solo podcastId`() =
        runTest {
            coEvery { api.create(any()) } returns Response.success(CreatedShareDto(link, "/x"))

            repo.create(ShareSubject.Podcast(7), expiresInDays = 30)

            coVerify { api.create(CreateShareBody(podcastId = 7, expiresInDays = 30)) }
        }

    @Test
    fun `listar devuelve los enlaces en el orden del servidor`() =
        runTest {
            coEvery { api.list() } returns Response.success(SharedLinksDto(listOf(link)))

            assertEquals(ApiResult.Ok(listOf(link)), repo.list())
        }

    @Test
    fun `retirar conserva el mensaje del servidor`() =
        runTest {
            coEvery { api.revoke(3) } returns
                Response.error(
                    404,
                    """{"error":{"code":"SHARE_NOT_FOUND","message":"Ya no existe","status":404}}"""
                        .toResponseBody(),
                )

            val result = repo.revoke(3)

            assertEquals(ApiResult.Err(DomainError.Rejected("SHARE_NOT_FOUND", "Ya no existe")), result)
        }
}
