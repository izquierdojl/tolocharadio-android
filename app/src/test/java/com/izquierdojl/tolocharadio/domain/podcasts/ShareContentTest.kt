package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShareContentTest {
    private val serverUrl = "https://tolocha.example"

    private fun podcast(
        link: String? = null,
        feedUrl: String = "https://feed.example/podcast.xml",
        title: String = "Programa",
        author: String? = null,
    ) = PodcastSummary(
        id = 7L,
        feedUrl = feedUrl,
        title = title,
        author = author,
        link = link,
    )

    // --- Filtro del enlace ---

    @Test
    fun `sin podcast no hay enlace`() {
        assertNull(publicWebLink(null, serverUrl))
    }

    @Test
    fun `enlace nulo no se comparte`() {
        assertNull(publicWebLink(podcast(link = null), serverUrl))
    }

    @Test
    fun `enlace en blanco no se comparte`() {
        assertNull(publicWebLink(podcast(link = "   "), serverUrl))
    }

    @Test
    fun `enlace mal formado no se comparte`() {
        assertNull(publicWebLink(podcast(link = "no es una url"), serverUrl))
        assertNull(publicWebLink(podcast(link = "http://exa mple.com"), serverUrl))
    }

    @Test
    fun `enlace que no es http o https no se comparte`() {
        assertNull(publicWebLink(podcast(link = "ftp://example.com/web"), serverUrl))
        assertNull(publicWebLink(podcast(link = "javascript:alert(1)"), serverUrl))
    }

    @Test
    fun `enlace sin host no se comparte`() {
        assertNull(publicWebLink(podcast(link = "https://"), serverUrl))
        assertNull(publicWebLink(podcast(link = "https:///solo-ruta"), serverUrl))
    }

    @Test
    fun `enlace con usuario no se comparte`() {
        assertNull(publicWebLink(podcast(link = "https://usuario@example.com"), serverUrl))
        assertNull(publicWebLink(podcast(link = "https://usuario:clave@example.com"), serverUrl))
    }

    @Test
    fun `enlace igual al feedUrl no se comparte`() {
        val feed = "https://feed.example/podcast.xml"
        assertNull(publicWebLink(podcast(link = feed, feedUrl = feed), serverUrl))
        assertNull(publicWebLink(podcast(link = "  $feed  ", feedUrl = feed), serverUrl))
    }

    @Test
    fun `enlace con el mismo host que el servidor no se comparte sin distinguir mayusculas`() {
        assertNull(publicWebLink(podcast(link = "https://TOLOCHA.example/web"), serverUrl))
        assertNull(publicWebLink(podcast(link = "http://Tolocha.Example:8080/web"), serverUrl))
        assertNull(
            publicWebLink(
                podcast(link = "https://tolocha.example/web"),
                "https://TOLOCHA.EXAMPLE/",
            ),
        )
    }

    @Test
    fun `enlace valido http o https se conserva`() {
        val https = "https://example.com/programa"
        val http = "http://example.org/programa?ref=radio"
        assertEquals(https, publicWebLink(podcast(link = https), serverUrl))
        assertEquals(http, publicWebLink(podcast(link = http), serverUrl))
        assertEquals(
            "https://example.com/programa",
            publicWebLink(podcast(link = "  https://example.com/programa  "), serverUrl),
        )
    }

    // --- Episodio ---

    @Test
    fun `episodio con programa y web incluye titulo programa y enlace`() {
        val content =
            buildEpisodeShare(
                title = "Título del episodio",
                podcast = podcast(link = "https://example.com/web", title = "Programa"),
                serverUrl = serverUrl,
            )
        assertEquals(
            ShareContent(
                kind = ShareKind.EPISODE,
                subject = "Título del episodio",
                text = "Título del episodio — Programa\nhttps://example.com/web",
            ),
            content,
        )
    }

    @Test
    fun `episodio sin web se comparte solo con texto`() {
        val content =
            buildEpisodeShare(
                title = "Título del episodio",
                podcast = podcast(link = null, title = "Programa"),
                serverUrl = serverUrl,
            )
        assertEquals(
            ShareContent(
                kind = ShareKind.EPISODE,
                subject = "Título del episodio",
                text = "Título del episodio — Programa",
            ),
            content,
        )
    }

    @Test
    fun `episodio con enlace filtrado se comparte sin enlace`() {
        val content =
            buildEpisodeShare(
                title = "Título del episodio",
                podcast = podcast(link = "https://TOLOCHA.example/web", title = "Programa"),
                serverUrl = serverUrl,
            )
        assertEquals(
            ShareContent(
                kind = ShareKind.EPISODE,
                subject = "Título del episodio",
                text = "Título del episodio — Programa",
            ),
            content,
        )
    }

    @Test
    fun `episodio sin programa se comparte solo con su titulo`() {
        val content =
            buildEpisodeShare(
                title = "Título del episodio",
                podcast = null,
                serverUrl = serverUrl,
            )
        assertEquals(
            ShareContent(
                kind = ShareKind.EPISODE,
                subject = "Título del episodio",
                text = "Título del episodio",
            ),
            content,
        )
    }

    @Test
    fun `episodio omite valores en blanco sin separadores sueltos`() {
        val blankPodcast =
            buildEpisodeShare(
                title = "Título del episodio",
                podcast = podcast(link = null, title = "   "),
                serverUrl = serverUrl,
            )
        assertEquals(
            ShareContent(
                kind = ShareKind.EPISODE,
                subject = "Título del episodio",
                text = "Título del episodio",
            ),
            blankPodcast,
        )

        val blankTitle =
            buildEpisodeShare(
                title = "   ",
                podcast = podcast(link = null, title = "Programa"),
                serverUrl = serverUrl,
            )
        assertEquals("Programa", blankTitle.text)

        val bothBlank =
            buildEpisodeShare(
                title = "  ",
                podcast = podcast(link = null, title = "\t"),
                serverUrl = serverUrl,
            )
        assertEquals("", bothBlank.text)
    }

    @Test
    fun `episodio con titulos largos se comparte completo`() {
        val longTitle = "Episodio ".repeat(200).trim()
        val longPodcast = "Programa ".repeat(200).trim()
        val content =
            buildEpisodeShare(
                title = longTitle,
                podcast = podcast(link = null, title = longPodcast),
                serverUrl = serverUrl,
            )
        assertEquals(longTitle, content.subject)
        assertEquals("$longTitle — $longPodcast", content.text)
    }

    // --- Podcast ---

    @Test
    fun `podcast con autor y web incluye nombre autor y enlace`() {
        val content =
            buildPodcastShare(
                podcast =
                    podcast(
                        link = "https://example.com/web",
                        title = "Programa",
                        author = "Autor",
                    ),
                serverUrl = serverUrl,
            )
        assertEquals(
            ShareContent(
                kind = ShareKind.PODCAST,
                subject = "Programa",
                text = "Programa — Autor\nhttps://example.com/web",
            ),
            content,
        )
    }

    @Test
    fun `podcast sin autor ni web se comparte solo con su nombre`() {
        val content =
            buildPodcastShare(
                podcast = podcast(link = null, title = "Programa", author = null),
                serverUrl = serverUrl,
            )
        assertEquals(
            ShareContent(
                kind = ShareKind.PODCAST,
                subject = "Programa",
                text = "Programa",
            ),
            content,
        )
    }

    @Test
    fun `podcast con web pero sin autor incluye solo nombre y enlace`() {
        val content =
            buildPodcastShare(
                podcast = podcast(link = "https://example.com/web", title = "Programa", author = "  "),
                serverUrl = serverUrl,
            )
        assertEquals(
            ShareContent(
                kind = ShareKind.PODCAST,
                subject = "Programa",
                text = "Programa\nhttps://example.com/web",
            ),
            content,
        )
    }

    @Test
    fun `podcast con autor pero sin web se comparte sin enlace`() {
        val content =
            buildPodcastShare(
                podcast = podcast(link = null, title = "Programa", author = "Autor"),
                serverUrl = serverUrl,
            )
        assertEquals(
            ShareContent(
                kind = ShareKind.PODCAST,
                subject = "Programa",
                text = "Programa — Autor",
            ),
            content,
        )
    }

    @Test
    fun `podcast con enlace filtrado se comparte sin enlace`() {
        val content =
            buildPodcastShare(
                podcast =
                    podcast(
                        link = "https://feed.example/podcast.xml",
                        feedUrl = "https://feed.example/podcast.xml",
                        title = "Programa",
                        author = "Autor",
                    ),
                serverUrl = serverUrl,
            )
        assertEquals(
            ShareContent(
                kind = ShareKind.PODCAST,
                subject = "Programa",
                text = "Programa — Autor",
            ),
            content,
        )
    }

    @Test
    fun `podcast con titulos largos se comparte completo`() {
        val longTitle = "Programa ".repeat(200).trim()
        val longAuthor = "Autor ".repeat(200).trim()
        val content =
            buildPodcastShare(
                podcast = podcast(link = null, title = longTitle, author = longAuthor),
                serverUrl = serverUrl,
            )
        assertEquals(longTitle, content.subject)
        assertEquals("$longTitle — $longAuthor", content.text)
    }
}
