package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import java.net.URI
import java.net.URISyntaxException

private val WEB_SCHEMES = setOf("http", "https")

/** Tipo de contenido compartido. */
enum class ShareKind { EPISODE, PODCAST }

/**
 * Contenido efímero para el panel de compartir de Android.
 *
 * [subject] es el título del episodio o del programa y [text] sigue el
 * contrato de `specs/0076-izquierdojl-20261231-compartir-episodio-podcast/contracts/share-content.md`.
 */
data class ShareContent(
    val kind: ShareKind,
    val subject: String,
    val text: String,
)

/**
 * Devuelve la web pública del programa si supera el filtro del enlace:
 * http/https, con host, sin usuario en la URL, distinta del `feedUrl` y
 * con host distinto del servidor activo. Si no, devuelve `null`.
 */
fun publicWebLink(
    podcast: PodcastSummary?,
    serverUrl: String,
): String? {
    val link = podcast?.link?.trim().orEmpty()
    val uri = parseUri(link).takeIf { link != podcast?.feedUrl?.trim() }
    return link.takeIf { uri != null && isPublicWebUri(uri, serverUrl) }
}

/** http/https, con host, sin usuario y ajena al servidor activo. */
private fun isPublicWebUri(
    uri: URI,
    serverUrl: String,
): Boolean {
    val isWeb = uri.scheme?.lowercase() in WEB_SCHEMES
    val host = uri.host?.takeIf(String::isNotBlank)
    val isServer = host != null && host.equals(parseUri(serverUrl)?.host, ignoreCase = true)
    return isWeb && host != null && uri.rawUserInfo == null && !isServer
}

/**
 * Compone el contenido para compartir un episodio: título y, si se conoce,
 * nombre del programa, más la web pública filtrada cuando procede.
 */
fun buildEpisodeShare(
    title: String,
    podcast: PodcastSummary?,
    serverUrl: String,
): ShareContent {
    val cleanTitle = title.trim()
    val text =
        composeText(
            parts = listOf(cleanTitle, podcast?.title.orEmpty()),
            link = publicWebLink(podcast, serverUrl),
        )
    return ShareContent(
        kind = ShareKind.EPISODE,
        subject = cleanTitle,
        text = text,
    )
}

/**
 * Compone el contenido para compartir un programa: nombre y, si se conoce,
 * autor, más la web pública filtrada cuando procede.
 */
fun buildPodcastShare(
    podcast: PodcastSummary,
    serverUrl: String,
): ShareContent {
    val cleanTitle = podcast.title.trim()
    val text =
        composeText(
            parts = listOf(cleanTitle, podcast.author.orEmpty()),
            link = publicWebLink(podcast, serverUrl),
        )
    return ShareContent(
        kind = ShareKind.PODCAST,
        subject = cleanTitle,
        text = text,
    )
}

/**
 * Compone el texto compartido con las partes no en blanco separadas por un
 * guion largo y, si existe, el enlace en una línea nueva.
 */
private fun composeText(
    parts: List<String>,
    link: String?,
): String {
    val body = parts.map(String::trim).filter(String::isNotEmpty).joinToString(" — ")
    return when {
        link == null -> body
        body.isEmpty() -> link
        else -> "$body\n$link"
    }
}

/**
 * Convierte una URL en [URI] o devuelve `null` si no es sintácticamente válida.
 */
private fun parseUri(rawUrl: String): URI? {
    val candidate = rawUrl.trim()
    if (candidate.isEmpty()) return null
    return try {
        URI(candidate)
    } catch (_: URISyntaxException) {
        null
    }
}
