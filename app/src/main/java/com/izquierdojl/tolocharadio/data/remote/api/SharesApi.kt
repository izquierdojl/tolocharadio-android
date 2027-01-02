package com.izquierdojl.tolocharadio.data.remote.api

import com.izquierdojl.tolocharadio.data.remote.dto.CreateShareBody
import com.izquierdojl.tolocharadio.data.remote.dto.CreatedShareDto
import com.izquierdojl.tolocharadio.data.remote.dto.SharedLinksDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/** Enlaces compartidos (`/podcasts/shares`, spec 0076). */
interface SharesApi {
    @POST("podcasts/shares")
    suspend fun create(
        @Body body: CreateShareBody,
    ): Response<CreatedShareDto>

    @GET("podcasts/shares")
    suspend fun list(): Response<SharedLinksDto>

    @DELETE("podcasts/shares/{id}")
    suspend fun revoke(
        @Path("id") id: Long,
    ): Response<OkResult>
}
