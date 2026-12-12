package com.izquierdojl.tolocharadio.data.updates

import com.izquierdojl.tolocharadio.core.network.TolochaJson
import com.izquierdojl.tolocharadio.data.remote.dto.GithubReleaseDto
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.serialization.decodeFromString
import okhttp3.Interceptor
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Parseo tolerante y cliente sin autenticar (spec 0066, FR-003/FR-008). */
class GithubReleasesSourceTest {
    private fun dto(json: String): GithubReleaseDto = TolochaJson.decodeFromString(json)

    @Test
    fun `convierte la respuesta real al dominio con asset estable`() {
        val release =
            dto(
                """
                {
                  "tag_name": "v1.31.0",
                  "name": "Tolocha Radio v1.31.0",
                  "assets": [
                    {
                      "name": "tolocharadio-v1.31.0.apk",
                      "browser_download_url": "https://example.com/versionado.apk",
                      "size": 999,
                      "digest": "sha256:aaaa"
                    },
                    {
                      "name": "tolocharadio.apk",
                      "browser_download_url": "https://example.com/estable.apk",
                      "size": 23772932,
                      "digest": "sha256:8F12000095949D20B81E091D7CC334EEA89557F4FEA0BDE71BC2D6F7EBDAA09B"
                    }
                  ]
                }
                """.trimIndent(),
            ).toVersionRelease()

        assertEquals("v1.31.0", release?.tag)
        assertEquals("1.31.0", release?.version)
        assertEquals("https://example.com/estable.apk", release?.apkUrl)
        assertEquals(23772932L, release?.sizeBytes)
        assertEquals(
            "8f12000095949d20b81e091d7cc334eea89557f4fea0bde71bc2d6f7ebdaa09b",
            release?.digestSha256,
        )
    }

    @Test
    fun `sin asset estable la respuesta se descarta`() {
        val release =
            dto(
                """
                {"tag_name":"v1.31.0","assets":[
                  {"name":"tolocharadio-v1.31.0.apk","browser_download_url":"https://example.com/x.apk"}
                ]}
                """.trimIndent(),
            ).toVersionRelease()
        assertNull(release)
    }

    @Test
    fun `sin url o con tag invalido la respuesta se descarta`() {
        assertNull(
            dto("""{"tag_name":"v1.31.0","assets":[{"name":"tolocharadio.apk"}]}""")
                .toVersionRelease(),
        )
        assertNull(
            dto(
                """
                {"tag_name":"no-es-version","assets":[
                  {"name":"tolocharadio.apk","browser_download_url":"https://example.com/x.apk"}
                ]}
                """.trimIndent(),
            ).toVersionRelease(),
        )
    }

    @Test
    fun `sin digest la release existe pero queda marcada no verificable`() {
        val release =
            dto(
                """
                {"tag_name":"v2.0.0","assets":[
                  {"name":"tolocharadio.apk","browser_download_url":"https://example.com/x.apk"}
                ]}
                """.trimIndent(),
            ).toVersionRelease()
        assertEquals("2.0.0", release?.version)
        assertNull(release?.digestSha256)
    }

    @Test
    fun `el cliente de GitHub nunca adjunta Authorization y fija el User-Agent`() {
        // Los interceptores corren al ejecutar la llamada: se ejercita el
        // único interceptor del cliente directamente sobre un Chain falso.
        val cliente = GithubReleasesSourceImpl().httpClient
        val original =
            Request
                .Builder()
                .url("https://api.github.com/repos/izquierdojl/tolocharadio-android/releases/latest")
                .build()
        val chain: Interceptor.Chain = mockk()
        val slot = slot<Request>()
        every { chain.request() } returns original
        every { chain.proceed(capture(slot)) } returns mockk(relaxed = true)

        cliente.interceptors.single().intercept(chain)
        val enviada = slot.captured

        assertNull(enviada.header("Authorization"))
        assertTrue(enviada.header("User-Agent")?.contains("TolochaRadio") == true)
    }
}
