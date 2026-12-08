package com.izquierdojl.tolocharadio.data.local.podcasts

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.TypeConverter
import kotlinx.coroutines.flow.Flow

/** Estado de la transferencia gestionada por el DownloadManager del sistema. */
enum class DownloadStatus {
    RUNNING,
    COMPLETE,
    FAILED,
}

/**
 * Mapeo episodio→descarga (research D5 de la spec 0046). La reproducción
 * prefiere el `localUri` cuando el estado es COMPLETE y el fichero existe.
 * La clave incluye el servidor porque los ids de episodio solo son únicos
 * dentro de cada instancia (spec 0064). `updatedAt` en ms.
 */
@Entity(tableName = "episode_downloads", primaryKeys = ["serverId", "episodeId"])
data class EpisodeDownloadEntity(
    val serverId: String,
    val episodeId: Long,
    val downloadManagerId: Long,
    val status: DownloadStatus,
    val localUri: String?,
    val updatedAt: Long,
    val podcastId: Long? = null,
    val title: String? = null,
    val podcastTitle: String? = null,
    val imageUrl: String? = null,
    val durationSec: Long? = null,
    val sizeBytes: Long? = null,
)

/** Registro de dominio espejo de la entidad. */
data class DownloadRecord(
    val serverId: String,
    val episodeId: Long,
    val downloadManagerId: Long,
    val status: DownloadStatus,
    val localUri: String?,
    val updatedAt: Long,
    val podcastId: Long? = null,
    val title: String? = null,
    val podcastTitle: String? = null,
    val imageUrl: String? = null,
    val durationSec: Long? = null,
    val sizeBytes: Long? = null,
)

/** Entidad → registro de dominio. */
fun EpisodeDownloadEntity.toRecord(): DownloadRecord =
    DownloadRecord(
        serverId = serverId,
        episodeId = episodeId,
        downloadManagerId = downloadManagerId,
        status = status,
        localUri = localUri,
        updatedAt = updatedAt,
        podcastId = podcastId,
        title = title,
        podcastTitle = podcastTitle,
        imageUrl = imageUrl,
        durationSec = durationSec,
        sizeBytes = sizeBytes,
    )

/** Registro → entidad Room. */
fun DownloadRecord.toEntity(): EpisodeDownloadEntity =
    EpisodeDownloadEntity(
        serverId = serverId,
        episodeId = episodeId,
        downloadManagerId = downloadManagerId,
        status = status,
        localUri = localUri,
        updatedAt = updatedAt,
        podcastId = podcastId,
        title = title,
        podcastTitle = podcastTitle,
        imageUrl = imageUrl,
        durationSec = durationSec,
        sizeBytes = sizeBytes,
    )

@Dao
abstract class EpisodeDownloadDao {
    @Query("SELECT * FROM episode_downloads WHERE serverId = :serverId AND episodeId = :episodeId")
    abstract suspend fun byEpisode(
        serverId: String,
        episodeId: Long,
    ): EpisodeDownloadEntity?

    @Query("SELECT * FROM episode_downloads")
    abstract suspend fun loadAll(): List<EpisodeDownloadEntity>

    @Query("SELECT * FROM episode_downloads")
    abstract fun observeAll(): Flow<List<EpisodeDownloadEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsert(item: EpisodeDownloadEntity)

    @Query("DELETE FROM episode_downloads WHERE serverId = :serverId AND episodeId = :episodeId")
    abstract suspend fun deleteByEpisode(
        serverId: String,
        episodeId: Long,
    )

    @Query("DELETE FROM episode_downloads")
    abstract suspend fun clear()
}

/** Room persiste el estado como nombre (legible en depuración). */
class DownloadStatusConverter {
    @TypeConverter
    fun toName(status: DownloadStatus): String = status.name

    @TypeConverter
    fun toStatus(name: String): DownloadStatus {
        val status = runCatching { DownloadStatus.valueOf(name) }.getOrNull()
        return status ?: DownloadStatus.FAILED
    }
}
