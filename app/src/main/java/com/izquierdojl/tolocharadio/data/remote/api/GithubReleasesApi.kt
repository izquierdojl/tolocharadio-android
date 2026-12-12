package com.izquierdojl.tolocharadio.data.remote.api

import com.izquierdojl.tolocharadio.data.remote.dto.GithubReleaseDto
import retrofit2.Response
import retrofit2.http.GET

/**
 * API pública de GitHub Releases (spec 0066). Se usa con un cliente Retrofit
 * propio sin autenticar contra `https://api.github.com/`; `/latest` excluye
 * por construcción borradores y pre-releases.
 */
interface GithubReleasesApi {
    @GET("repos/izquierdojl/tolocharadio-android/releases/latest")
    suspend fun latest(): Response<GithubReleaseDto>
}
