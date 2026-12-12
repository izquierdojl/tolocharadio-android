package com.izquierdojl.tolocharadio.data.updates

import android.util.Log
import com.izquierdojl.tolocharadio.core.network.TolochaJson
import com.izquierdojl.tolocharadio.data.remote.api.GithubReleasesApi
import com.izquierdojl.tolocharadio.data.remote.dto.GithubReleaseDto
import com.izquierdojl.tolocharadio.domain.updates.VersionComparison
import com.izquierdojl.tolocharadio.domain.updates.VersionRelease
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import java.io.IOException
import javax.inject.Inject

/** Nombre estable del asset APK que publica cada release (spec 0066, FR-003). */
const val UPDATE_ASSET_NAME: String = "tolocharadio.apk"

/**
 * Fuente de la última release estable publicada (spec 0066, FR-001/FR-002).
 *
 * Contrato: devuelve `null` ante cualquier fallo (sin red, HTTP no-2xx —
 * incluido el 403/429 por límite sin token —, JSON mal formado o sin el
 * asset estable). Nunca lanza: el llamante decide si el silencio (automático)
 * o el aviso (manual) es lo correcto. Sin parámetros sensibles: jamás se
 * envía `Authorization` ni credenciales del usuario a GitHub.
 */
interface GithubReleasesSource {
    suspend fun ultimaReleaseEstable(): VersionRelease?
}

/**
 * Implementación contra la API pública de GitHub con un `OkHttpClient`
 * **separado y sin autenticar** (spec 0066, research D2): no reutiliza el
 * cliente de `RetrofitFactory` porque su `AuthInterceptor` adjunta el
 * `Bearer` del servidor a toda petición, y ese token jamás debe salir hacia
 * un host externo. Tampoco lleva logging de cabeceras.
 *
 * @param httpClient Cliente limpio; en producción lo construye el
 * constructor sin argumentos con el `User-Agent` fijo, en tests se inyecta.
 * @param dispatcher Despacho de la llamada (IO por defecto).
 */
class GithubReleasesSourceImpl
    @Inject
    constructor() : GithubReleasesSource {
        internal constructor(httpClient: OkHttpClient, dispatcher: CoroutineDispatcher) : this() {
            this.httpClient = httpClient
            this.dispatcher = dispatcher
        }

        internal var httpClient: OkHttpClient = crearClienteLimpio()
        internal var dispatcher: CoroutineDispatcher = Dispatchers.IO

        private val api: GithubReleasesApi by lazy {
            Retrofit
                .Builder()
                .baseUrl("https://api.github.com/")
                .client(httpClient)
                .addConverterFactory(TolochaJson.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(GithubReleasesApi::class.java)
        }

        override suspend fun ultimaReleaseEstable(): VersionRelease? =
            withContext(dispatcher) {
                try {
                    val response = api.latest()
                    val body = response.body()
                    if (!response.isSuccessful || body == null) {
                        Log.w(TAG, "op=latestRelease status=${response.code()}")
                        return@withContext null
                    }
                    body.toVersionRelease().also { release ->
                        if (release == null) Log.w(TAG, "op=latestRelease status=sinAssetValido")
                    }
                } catch (error: IOException) {
                    Log.w(TAG, "op=latestRelease error=${error.javaClass.simpleName}")
                    null
                } catch (error: HttpException) {
                    Log.w(TAG, "op=latestRelease status=${error.code()}")
                    null
                } catch (error: SerializationException) {
                    Log.w(TAG, "op=latestRelease error=${error.javaClass.simpleName}")
                    null
                }
            }

        private companion object {
            const val TAG: String = "Actualizaciones"

            /** Cliente sin auth ni logging; solo fija el `User-Agent` que exige la API. */
            fun crearClienteLimpio(): OkHttpClient =
                OkHttpClient
                    .Builder()
                    .addInterceptor(
                        Interceptor { chain ->
                            chain.proceed(
                                chain
                                    .request()
                                    .newBuilder()
                                    .header("User-Agent", USER_AGENT)
                                    .build(),
                            )
                        },
                    ).build()

            const val USER_AGENT: String = "TolochaRadio"
        }
    }

/**
 * Convierte el DTO tolerante al modelo de dominio (spec 0066, FR-003).
 *
 * Devuelve `null` si falta la etiqueta normalizable, el asset de nombre
 * estable o su URL. La huella viaja sin el prefijo `sha256:` y en
 * minúsculas; si el asset no la declara, [VersionRelease.digestSha256]
 * queda `null` (descarga no verificable, FR-006).
 */
internal fun GithubReleaseDto.toVersionRelease(): VersionRelease? {
    val etiqueta = tagName?.takeIf(String::isNotBlank) ?: return null
    val version = VersionComparison.normalizar(etiqueta) ?: return null
    val asset = assets?.firstOrNull { it.name == UPDATE_ASSET_NAME } ?: return null
    val url = asset.browserDownloadUrl?.takeIf(String::isNotBlank) ?: return null
    val digest =
        asset.digest
            ?.removePrefix("sha256:")
            ?.lowercase()
            ?.takeIf(String::isNotBlank)
    return VersionRelease(
        tag = etiqueta,
        version = version,
        apkUrl = url,
        sizeBytes = asset.size?.takeIf { it >= 0L } ?: 0L,
        digestSha256 = digest,
    )
}
