package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.data.local.podcasts.DownloadRecord
import com.izquierdojl.tolocharadio.data.local.podcasts.DownloadStatus
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.data.repo.DownloadKey
import com.izquierdojl.tolocharadio.data.repo.DownloadProgress
import com.izquierdojl.tolocharadio.data.repo.DownloadsRepo
import com.izquierdojl.tolocharadio.data.repo.key
import com.izquierdojl.tolocharadio.data.repo.servers.ServerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Nombre de una descarga anterior de la que no se conserva el título. */
private const val UNKNOWN_TITLE = "Episodio descargado"

private const val REMOVED_SERVER = "Servidor eliminado"

/** Descarga lista para mostrarse (spec 0064). */
data class DownloadItem(
    val record: DownloadRecord,
    val title: String,
    val serverName: String,
    val onActiveServer: Boolean,
    val progress: DownloadProgress?,
)

/** Todas las descargas y el espacio que ocupan las completadas. */
data class DownloadLibrary(
    val items: List<DownloadItem>,
    val totalBytes: Long,
)

/** Episodio reproducible o reintentable a partir de lo guardado. */
fun DownloadItem.toEpisode(): PodcastEpisode =
    PodcastEpisode(
        id = record.episodeId,
        podcastId = record.podcastId ?: 0L,
        title = title,
        durationSec = record.durationSec,
        imageUrl = record.imageUrl,
    )

/** Programa mínimo para el reproductor, o null si no se conoce. */
fun DownloadItem.toPodcast(): PodcastSummary? {
    val id = record.podcastId ?: return null
    val name = record.podcastTitle ?: return null
    return PodcastSummary(id = id, feedUrl = "", title = name)
}

/** Biblioteca de descargas de todos los servidores, de más reciente a más antigua. */
class ObserveDownloadLibraryUseCase
    @Inject
    constructor(
        private val downloads: DownloadsRepo,
        private val servers: ServerRepository,
    ) {
        operator fun invoke(): Flow<DownloadLibrary> =
            combine(downloads.all, downloads.allProgress, servers.servers) { records, progress, saved ->
                val byId = saved.associateBy { it.id }
                DownloadLibrary(
                    items =
                        records
                            .sortedByDescending { it.updatedAt }
                            .map { record ->
                                val server = byId[record.serverId]
                                DownloadItem(
                                    record = record,
                                    title = record.title ?: UNKNOWN_TITLE,
                                    serverName = server?.alias ?: REMOVED_SERVER,
                                    onActiveServer = server?.isActive == true,
                                    progress = progress[record.key],
                                )
                            },
                    totalBytes =
                        records
                            .filter { it.status == DownloadStatus.COMPLETE }
                            .sumOf { it.sizeBytes ?: 0L },
                )
            }
    }

/**
 * Elimina descargas. Si una de ellas está cargada en el reproductor desde su
 * archivo, antes lo detiene conservando la posición.
 */
class DeleteDownloadsUseCase
    @Inject
    constructor(
        private val downloads: DownloadsRepo,
        private val servers: ServerRepository,
        private val controller: EpisodePlaybackController,
        private val coordinator: EpisodeSessionCoordinator,
    ) {
        /** true si borrar [keys] detendrá la reproducción. */
        suspend fun stopsPlayback(keys: Set<DownloadKey>): Boolean {
            val state = controller.state.value as? EpisodePlaybackController.State.Active ?: return false
            if (!state.local) return false
            return DownloadKey(servers.getActive()?.id.orEmpty(), state.episode.id) in keys
        }

        suspend operator fun invoke(keys: Set<DownloadKey>) {
            // El coordinador solo admite llamadas desde el hilo principal.
            if (stopsPlayback(keys)) withContext(Dispatchers.Main.immediate) { coordinator.interrupt() }
            keys.forEach { downloads.delete(it) }
        }
    }
