package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.data.remote.dto.SharedLinkDto
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

/** Caducidades que se ofrecen, en días. */
val SHARE_EXPIRY_DAYS = listOf(1, 7, 30, 90)

/** Caducidad preseleccionada. */
const val DEFAULT_SHARE_EXPIRY_DAYS = 30

private const val EPISODE_KIND = "episode"
private const val SECONDS_PER_MINUTE = 60L
private const val SECONDS_PER_HOUR = 3600L
private const val IPV4_PARTS = 4
private const val OCTET_MAX = 255
private const val LOOPBACK_NET = 127
private const val CLASS_A_NET = 10
private const val CLASS_B_NET = 172
private const val CLASS_C_NET = 192
private const val CLASS_C_SUBNET = 168
private const val LINK_LOCAL_NET = 169
private const val LINK_LOCAL_SUBNET = 254
private val CLASS_B_PRIVATE = 16..31
private val IPV6_PRIVATE_PREFIX = Regex("^(f[cd][0-9a-f]{2}|fe[89ab][0-9a-f]):")

/**
 * URL que se comparte: [serverUrl] (con su subdirectorio) más el `path` del
 * servidor y, si [startSec] es positivo, el momento de inicio.
 */
fun shareLinkUrl(
    serverUrl: String,
    path: String,
    startSec: Long? = null,
): String {
    val url = serverUrl.trimEnd('/') + "/" + path.trimStart('/')
    return if (startSec != null && startSec > 0) "$url?t=$startSec" else url
}

/** Asunto y texto del panel de compartir para un enlace recién creado. */
fun shareLinkContent(
    link: SharedLinkDto,
    url: String,
): ShareContent {
    val isEpisode = link.kind == EPISODE_KIND
    val episodeTitle = link.episodeTitle.orEmpty().takeIf { isEpisode && it.isNotBlank() }
    val title = listOfNotNull(episodeTitle, link.podcastTitle.takeIf { it.isNotBlank() }).joinToString(" — ")
    return ShareContent(
        kind = if (isEpisode) ShareKind.EPISODE else ShareKind.PODCAST,
        subject = episodeTitle ?: link.podcastTitle,
        text = if (title.isEmpty()) url else "$title\n$url",
    )
}

/** `mm:ss`, o `h:mm:ss` a partir de una hora. */
fun formatStartTime(seconds: Long): String {
    val hours = seconds / SECONDS_PER_HOUR
    val minutes = seconds % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
    val rest = seconds % SECONDS_PER_MINUTE
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, rest)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, rest)
    }
}

/**
 * `true` si el host de [serverUrl] es local o una IP privada. Solo mira el
 * texto: no resuelve DNS.
 */
fun isPrivateServer(serverUrl: String): Boolean {
    val host = hostOf(serverUrl)
    return when {
        host.isEmpty() -> false
        ':' in host -> host == "::1" || IPV6_PRIVATE_PREFIX.containsMatchIn(host)
        isPrivateIpv4(host) -> true
        else -> host.endsWith(".local") || '.' !in host
    }
}

private fun hostOf(serverUrl: String): String {
    val uri =
        try {
            URI(serverUrl.trim())
        } catch (_: URISyntaxException) {
            null
        }
    // `URI.host` es nulo con nombres como `mi_nas`: se recurre a la autoridad.
    val host = uri?.host ?: uri?.rawAuthority?.substringAfter('@')?.substringBefore(':')
    return host.orEmpty().removeSurrounding("[", "]").lowercase(Locale.ROOT)
}

private fun isPrivateIpv4(host: String): Boolean {
    val parts = host.split('.').map { it.toIntOrNull() }
    if (parts.size != IPV4_PARTS || parts.any { it == null || it !in 0..OCTET_MAX }) return false
    val (first, second) = parts.map { it ?: 0 }
    return when (first) {
        LOOPBACK_NET, CLASS_A_NET -> true
        CLASS_B_NET -> second in CLASS_B_PRIVATE
        CLASS_C_NET -> second == CLASS_C_SUBNET
        LINK_LOCAL_NET -> second == LINK_LOCAL_SUBNET
        else -> false
    }
}
