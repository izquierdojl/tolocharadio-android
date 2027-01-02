package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.data.remote.dto.SharedLinkDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Enlace compartido: URL, texto, red privada y posición (T031, T043). */
class ShareLinkTest {
    private val episode = SharedLinkDto(1, "episode", 7, "Programa", 42, "Episodio", 0, 1)
    private val podcast = SharedLinkDto(2, "podcast", 7, "Programa", null, null, 0, 1)

    @Test
    fun `la URL conserva el subdirectorio y no duplica la barra`() {
        assertEquals(
            "https://host.example/radio/compartido/abc",
            shareLinkUrl("https://host.example/radio/", "/compartido/abc"),
        )
        assertEquals("https://host.example/compartido/abc", shareLinkUrl("https://host.example", "/compartido/abc"))
    }

    @Test
    fun `la posicion se añade como t solo si es positiva`() {
        val base = "https://host.example/"
        assertEquals("https://host.example/compartido/abc?t=75", shareLinkUrl(base, "/compartido/abc", 75))
        assertEquals("https://host.example/compartido/abc", shareLinkUrl(base, "/compartido/abc", 0))
        assertEquals("https://host.example/compartido/abc", shareLinkUrl(base, "/compartido/abc", null))
    }

    @Test
    fun `texto de un episodio y de un podcast`() {
        val forEpisode = shareLinkContent(episode, "https://u")
        val forPodcast = shareLinkContent(podcast, "https://u")

        assertEquals(ShareContent(ShareKind.EPISODE, "Episodio", "Episodio — Programa\nhttps://u"), forEpisode)
        assertEquals(ShareContent(ShareKind.PODCAST, "Programa", "Programa\nhttps://u"), forPodcast)
    }

    @Test
    fun `hosts locales y privados`() {
        listOf(
            "https://localhost:8443",
            "https://radio.local",
            "https://nas/radio",
            "https://mi_nas:3000",
            "https://127.0.0.1",
            "https://10.0.0.5",
            "https://172.16.0.1",
            "https://172.31.255.254",
            "https://192.168.1.10:3000",
            "https://169.254.1.1",
            "https://[::1]:8443",
            "https://[fd00::1]",
            "https://[fe80::1]",
        ).forEach { assertTrue(it, isPrivateServer(it)) }
    }

    @Test
    fun `hosts publicos`() {
        listOf(
            "https://radio.example.com",
            "https://172.15.0.1",
            "https://172.32.0.1",
            "https://8.8.8.8",
            "https://10.example.com",
            "https://[2001:db8::1]",
        ).forEach { assertFalse(it, isPrivateServer(it)) }
    }

    @Test
    fun `formato de la posicion`() {
        assertEquals("00:05", formatStartTime(5))
        assertEquals("12:34", formatStartTime(754))
        assertEquals("1:01:01", formatStartTime(3661))
    }
}
