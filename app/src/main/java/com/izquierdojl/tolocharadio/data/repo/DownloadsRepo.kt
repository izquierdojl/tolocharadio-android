package com.izquierdojl.tolocharadio.data.repo

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.util.Log
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.core.network.safeCall
import com.izquierdojl.tolocharadio.data.local.InstancePrefs
import com.izquierdojl.tolocharadio.data.local.TolochaDb
import com.izquierdojl.tolocharadio.data.local.podcasts.DownloadFiles
import com.izquierdojl.tolocharadio.data.local.podcasts.DownloadRecord
import com.izquierdojl.tolocharadio.data.local.podcasts.DownloadStatus
import com.izquierdojl.tolocharadio.data.local.podcasts.EpisodeDownloadEntity
import com.izquierdojl.tolocharadio.data.local.podcasts.toRecord
import com.izquierdojl.tolocharadio.data.local.servers.ServerDao
import com.izquierdojl.tolocharadio.data.remote.api.PodcastsApi
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.di.ApplicationScope
import com.izquierdojl.tolocharadio.domain.podcasts.absoluteUrl
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.URI
import java.util.Collections
import javax.inject.Inject
import javax.inject.Singleton

/** Intervalo de sondeo del DownloadManager mientras hay descargas activas. */
private const val DOWNLOAD_POLL_MS = 1_000L

/** Sondeos máximos por descarga (30 min); después queda el estado del sistema. */
private const val DOWNLOAD_MAX_POLLS = 1_800

/** Milisegundos de un día para la retención. */
private const val DAY_MS = 24L * 60L * 60L * 1_000L

private const val TAG = "Downloads"

/** `downloadManagerId` de las filas cuyo archivo ya está a salvo (research D10). */
const val NO_TRANSFER = -1L

/** Identidad de una descarga: los ids de episodio solo son únicos por servidor. */
data class DownloadKey(
    val serverId: String,
    val episodeId: Long,
)

/** Clave de un registro de descarga. */
val DownloadRecord.key: DownloadKey
    get() = DownloadKey(serverId, episodeId)

private val EpisodeDownloadEntity.key: DownloadKey
    get() = DownloadKey(serverId, episodeId)

/** Progreso efímero de una descarga (no persiste; el sistema es el dueño). */
data class DownloadProgress(
    val episodeId: Long,
    val bytesDownloaded: Long,
    val totalBytes: Long?,
) {
    /** Fracción 0..1, o null si el tamaño total no se conoce. */
    val fraction: Float?
        get() =
            totalBytes
                ?.takeIf { it > 0 }
                ?.let { total ->
                    (bytesDownloaded.toDouble() / total).toFloat().coerceIn(0f, 1f)
                }
}

/** Lo que el sistema sabe de una transferencia. */
private data class SystemDownload(
    val status: DownloadStatus,
    val bytesDownloaded: Long,
    val totalBytes: Long?,
    val title: String?,
    val localPath: String?,
)

/** Estado del sistema → estado de dominio (research D5). */
fun mapDownloadStatus(systemStatus: Int): DownloadStatus =
    when (systemStatus) {
        DownloadManager.STATUS_SUCCESSFUL -> DownloadStatus.COMPLETE
        DownloadManager.STATUS_FAILED -> DownloadStatus.FAILED
        else -> DownloadStatus.RUNNING
    }

/**
 * Descargas de episodios (specs 0046, 0047 y 0064). Cada una pertenece a un
 * servidor. [records] y [progress] muestran las del servidor activo,
 * indexadas por episodio; [all] y [allProgress], las de todos.
 *
 * Las funciones `suspend` se pueden llamar desde cualquier dispatcher. Los
 * fallos esperables se devuelven como [ApiResult.Err] o como estado
 * `FAILED`; no lanzan.
 */
@Singleton
@Suppress("LongParameterList", "TooManyFunctions")
class DownloadsRepo
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val manager: DownloadManager,
        private val api: PodcastsApi,
        private val db: TolochaDb,
        private val prefs: InstancePrefs,
        private val servers: ServerDao,
        private val episodes: EpisodesRepo,
        private val files: DownloadFiles,
        @ApplicationScope private val scope: CoroutineScope,
    ) {
        private val activeServerId =
            servers.getAll()
                .map { list -> list.firstOrNull { it.isActive }?.id.orEmpty() }
                .distinctUntilChanged()

        private val stored =
            db.episodeDownloads().observeAll().map { list -> list.map { it.toRecord() } }

        /** Descargas de todos los servidores. */
        val all: StateFlow<List<DownloadRecord>> =
            stored.stateIn(scope, SharingStarted.Eagerly, emptyList())

        /** Descargas del servidor activo, por id de episodio. */
        val records: StateFlow<Map<Long, DownloadRecord>> =
            combine(stored, activeServerId) { list, active ->
                list.filter { it.serverId == active }.associateBy { it.episodeId }
            }.stateIn(scope, SharingStarted.Eagerly, emptyMap())

        private val _allProgress = MutableStateFlow<Map<DownloadKey, DownloadProgress>>(emptyMap())

        /** Progreso de las transferencias en curso de todos los servidores. */
        val allProgress: StateFlow<Map<DownloadKey, DownloadProgress>> = _allProgress.asStateFlow()

        /** Progreso de las transferencias del servidor activo, por id de episodio. */
        val progress: StateFlow<Map<Long, DownloadProgress>> =
            combine(_allProgress, activeServerId) { map, active ->
                map.filterKeys { it.serverId == active }.mapKeys { it.key.episodeId }
            }.stateIn(scope, SharingStarted.Eagerly, emptyMap())

        private val monitoring: MutableSet<Long> = Collections.synchronizedSet(mutableSetOf())

        /** Evita que una reconciliación resucite una fila recién borrada. */
        private val writes = Mutex()

        /**
         * Reconcilia las filas: pone a salvo lo completado, falla las
         * transferencias perdidas, detecta archivos borrados, rellena datos
         * antiguos y vigila las que siguen en curso.
         */
        suspend fun refresh() {
            withContext(Dispatchers.IO) {
                writes.withLock {
                    val (kept, pending) =
                        db.episodeDownloads().loadAll().partition { it.downloadManagerId == NO_TRANSFER }
                    kept.forEach { reconcile(it, info = null) }
                    if (pending.isEmpty()) return@withLock
                    val system = querySystem(pending.map { it.downloadManagerId }) ?: return@withLock
                    pending.forEach { reconcile(it, system[it.downloadManagerId]) }
                }
            }
        }

        /** Atiende el aviso de fin de la transferencia [dmId]. */
        suspend fun onTransferFinished(dmId: Long) {
            if (dmId == NO_TRANSFER) return
            withContext(Dispatchers.IO) {
                writes.withLock {
                    val row =
                        db.episodeDownloads().loadAll().firstOrNull { it.downloadManagerId == dmId }
                            ?: return@withLock
                    val system = querySystem(listOf(dmId)) ?: return@withLock
                    reconcile(row, system[dmId])
                }
            }
        }

        /**
         * Emite la URL firmada y encola la transferencia en el directorio de
         * la app. Sirve también para reintentar: la transferencia anterior
         * solo se retira cuando ya hay URL nueva.
         *
         * @return id del sistema, o el error de red, servidor o almacenamiento.
         */
        suspend fun download(episode: PodcastEpisode): ApiResult<Long> {
            val serverId = activeId()
            val existing = db.episodeDownloads().byEpisode(serverId, episode.id)
            if (existing?.status == DownloadStatus.RUNNING) {
                val current = querySystem(listOf(existing.downloadManagerId))?.get(existing.downloadManagerId)
                if (current?.status == DownloadStatus.RUNNING) {
                    return ApiResult.Ok(existing.downloadManagerId)
                }
            }
            val issued =
                when (val r = safeCall { api.issueDownload(episode.id) }) {
                    is ApiResult.Ok -> r.value
                    is ApiResult.Err -> return r
                }
            val absolute = absoluteUrl(prefs.baseUrl.first(), issued.url)
            val podcastTitle =
                (episodes.detail(episode.podcastId) as? ApiResult.Ok)?.value?.title
                    ?: existing?.podcastTitle
            val key = DownloadKey(serverId, episode.id)
            return writes.withLock {
                existing?.let {
                    discard(it.downloadManagerId)
                    files.delete(key)
                }
                val dmId =
                    enqueue(absolute, episode.title, key)
                        ?: return@withLock ApiResult.Err(
                            DomainError.Unavailable("No se pudo iniciar la descarga. Revisa el espacio disponible."),
                        )
                db.episodeDownloads().upsert(
                    EpisodeDownloadEntity(
                        serverId = serverId,
                        episodeId = episode.id,
                        downloadManagerId = dmId,
                        status = DownloadStatus.RUNNING,
                        localUri = null,
                        updatedAt = System.currentTimeMillis(),
                        podcastId = episode.podcastId,
                        title = episode.title,
                        podcastTitle = podcastTitle,
                        imageUrl = episode.imageUrl,
                        durationSec = episode.durationSec,
                    ),
                )
                publish(key, bytes = 0L, total = null)
                monitor(dmId, key)
                ApiResult.Ok(dmId)
            }
        }

        /**
         * URI local del episodio del servidor activo cuando la descarga está
         * completa y el fichero existe. Null en otro caso.
         */
        suspend fun localUriFor(episodeId: Long): String? {
            val serverId = activeId()
            return withContext(Dispatchers.IO) {
                writes.withLock {
                    val row = db.episodeDownloads().byEpisode(serverId, episodeId) ?: return@withLock null
                    var info: SystemDownload? = null
                    if (row.downloadManagerId != NO_TRANSFER) {
                        val system = querySystem(listOf(row.downloadManagerId)) ?: return@withLock null
                        info = system[row.downloadManagerId]
                        // Las que siguen en curso las gestiona el monitor.
                        if (info?.status == DownloadStatus.RUNNING) return@withLock null
                    }
                    reconcile(row, info)
                    db.episodeDownloads().byEpisode(serverId, episodeId)?.localUri
                }
            }
        }

        /** Cancela la transferencia, borra el archivo y elimina el registro. */
        suspend fun delete(key: DownloadKey) {
            writes.withLock {
                db.episodeDownloads().byEpisode(key.serverId, key.episodeId)?.let { remove(it) }
            }
        }

        /**
         * Borra las descargas completadas más antiguas que [retentionDays]
         * (0 = nunca), conservando el episodio en curso del servidor activo.
         */
        suspend fun cleanupExpired(
            retentionDays: Int,
            keepEpisodeId: Long? = null,
        ) {
            if (retentionDays <= 0) return
            val cutoff = System.currentTimeMillis() - retentionDays * DAY_MS
            val keep = keepEpisodeId?.let { DownloadKey(activeId(), it) }
            writes.withLock {
                db.episodeDownloads().loadAll()
                    .filter { it.status == DownloadStatus.COMPLETE && it.updatedAt < cutoff && it.key != keep }
                    .forEach { remove(it) }
            }
        }

        private suspend fun activeId(): String = servers.getActive()?.id.orEmpty()

        private suspend fun remove(row: EpisodeDownloadEntity) {
            discard(row.downloadManagerId)
            files.delete(row.key)
            db.episodeDownloads().deleteByEpisode(row.serverId, row.episodeId)
            _allProgress.update { it - row.key }
        }

        private fun discard(dmId: Long) {
            if (dmId == NO_TRANSFER) return
            manager.remove(dmId)
            monitoring.remove(dmId)
        }

        private fun enqueue(
            url: String,
            title: String,
            key: DownloadKey,
        ): Long? =
            try {
                val request =
                    DownloadManager.Request(Uri.parse(url)).apply {
                        // VISIBILITY_VISIBLE (sin notificación): VISIBILITY_*_NOTIFY_*
                        // exige POST_NOTIFICATIONS en API 33+ y reventaba la descarga.
                        setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                        setTitle(title)
                        // La caché compartida por defecto la puede vaciar el sistema.
                        setDestinationInExternalFilesDir(
                            context,
                            Environment.DIRECTORY_PODCASTS,
                            "${key.serverId}-${key.episodeId}",
                        )
                    }
                manager.enqueue(request)
            } catch (e: IllegalStateException) {
                logEnqueueError(e)
            } catch (e: IllegalArgumentException) {
                logEnqueueError(e)
            } catch (e: SecurityException) {
                logEnqueueError(e)
            }

        /** Solo el tipo: el mensaje puede incluir la URL firmada. */
        private fun logEnqueueError(error: Exception): Long? {
            Log.w(TAG, "op=enqueue error=${error.javaClass.simpleName}")
            return null
        }

        /** Aplica a [row] lo que dice el sistema ([info] null = no la conoce). */
        private suspend fun reconcile(
            row: EpisodeDownloadEntity,
            info: SystemDownload?,
        ) {
            if (info?.status == DownloadStatus.RUNNING) {
                if (row.status != DownloadStatus.RUNNING) {
                    db.episodeDownloads().upsert(row.copy(status = DownloadStatus.RUNNING, localUri = null))
                }
                publish(row.key, info.bytesDownloaded, info.totalBytes)
                monitor(row.downloadManagerId, row.key)
                return
            }
            val updated = settled(row, info)
            if (updated != row) db.episodeDownloads().upsert(updated)
            // La transferencia se retira después de guardar dónde quedó el archivo.
            if (updated.downloadManagerId == NO_TRANSFER) discard(row.downloadManagerId)
            _allProgress.update { it - row.key }
        }

        /**
         * Fila terminada. Un archivo ya a salvo manda sobre lo que diga el
         * sistema; si aún no lo está se mueve o copia, y si eso falla se
         * sigue usando el del gestor para reintentarlo más tarde. La fecha
         * solo cambia si la transferencia acaba de terminar o fallar.
         */
        private fun settled(
            row: EpisodeDownloadEntity,
            info: SystemDownload?,
        ): EpisodeDownloadEntity {
            val systemUri =
                info
                    ?.takeIf { it.status == DownloadStatus.COMPLETE }
                    ?.let { manager.getUriForDownloadedFile(row.downloadManagerId)?.toString() }
            val kept =
                files.keptUri(row.key)
                    ?: systemUri?.takeIf(::readable)?.let { files.keep(row.key, info?.localPath, it) }
            val uri = kept ?: systemUri?.takeIf(::readable)
            return row.copy(
                downloadManagerId = if (kept != null) NO_TRANSFER else row.downloadManagerId,
                status = if (uri != null) DownloadStatus.COMPLETE else DownloadStatus.FAILED,
                localUri = uri,
                updatedAt =
                    if (row.status == DownloadStatus.RUNNING) System.currentTimeMillis() else row.updatedAt,
                title = row.title ?: info?.title,
                sizeBytes = files.size(row.key) ?: info?.totalBytes ?: row.sizeBytes,
            )
        }

        /** Estado de las transferencias pedidas; null si el sistema no responde. */
        @Suppress("SpreadOperator") // `setFilterById` solo admite vararg.
        private fun querySystem(ids: List<Long>): Map<Long, SystemDownload>? {
            val cursor = manager.query(DownloadManager.Query().setFilterById(*ids.toLongArray())) ?: return null
            return cursor.use {
                val result = mutableMapOf<Long, SystemDownload>()
                while (it.moveToNext()) {
                    val statusColumn = it.getColumnIndex(DownloadManager.COLUMN_STATUS)
                    if (statusColumn == -1) continue
                    val titleColumn = it.getColumnIndex(DownloadManager.COLUMN_TITLE)
                    result[it.longColumn(DownloadManager.COLUMN_ID)] =
                        SystemDownload(
                            status = mapDownloadStatus(it.getInt(statusColumn)),
                            bytesDownloaded =
                                it.longColumn(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR).coerceAtLeast(0L),
                            totalBytes =
                                it.longColumn(DownloadManager.COLUMN_TOTAL_SIZE_BYTES).takeIf { size -> size > 0L },
                            title =
                                if (titleColumn == -1) {
                                    null
                                } else {
                                    it.getString(titleColumn)?.takeIf { title -> title.isNotBlank() }
                                },
                            localPath = it.filePath(),
                        )
                }
                result
            }
        }

        private fun publish(
            key: DownloadKey,
            bytes: Long,
            total: Long?,
        ) {
            _allProgress.update { it + (key to DownloadProgress(key.episodeId, bytes, total)) }
        }

        /** Sigue una descarga hasta que termina o falla, publicando el progreso. */
        private fun monitor(
            dmId: Long,
            key: DownloadKey,
        ) {
            if (!monitoring.add(dmId)) return
            scope.launch {
                try {
                    repeat(DOWNLOAD_MAX_POLLS) {
                        delay(DOWNLOAD_POLL_MS)
                        if (!poll(dmId, key)) return@launch
                    }
                } finally {
                    monitoring.remove(dmId)
                }
            }
        }

        /** Un sondeo; false cuando ya no hay nada que vigilar. */
        private suspend fun poll(
            dmId: Long,
            key: DownloadKey,
        ): Boolean =
            writes.withLock {
                val row = db.episodeDownloads().byEpisode(key.serverId, key.episodeId)
                if (row == null || row.downloadManagerId != dmId) return@withLock false
                val system = querySystem(listOf(dmId)) ?: return@withLock false
                val info = system[dmId]
                if (info?.status == DownloadStatus.RUNNING) {
                    publish(key, info.bytesDownloaded, info.totalBytes)
                    true
                } else {
                    reconcile(row, info)
                    false
                }
            }

        private fun android.database.Cursor.filePath(): String? {
            val index = getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)
            val uri = if (index == -1) null else getString(index)
            return uri?.let { runCatching { URI(it).path }.getOrNull() }
        }

        private fun android.database.Cursor.longColumn(name: String): Long {
            val index = getColumnIndex(name)
            return if (index == -1) 0L else getLong(index)
        }

        private fun readable(uri: String): Boolean =
            runCatching {
                context.contentResolver.openAssetFileDescriptor(Uri.parse(uri), "r")?.close()
                true
            }.getOrDefault(false)
    }
