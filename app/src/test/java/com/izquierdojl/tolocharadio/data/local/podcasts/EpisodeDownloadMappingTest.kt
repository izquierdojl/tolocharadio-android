package com.izquierdojl.tolocharadio.data.local.podcasts

import org.junit.Assert.assertEquals
import org.junit.Test

/** Mapeo entidad↔registro de descargas (specs 0046 y 0064). */
class EpisodeDownloadMappingTest {
    @Test
    fun `toRecord conserva todos los campos`() {
        val entity =
            EpisodeDownloadEntity(
                serverId = "s1",
                episodeId = 11L,
                downloadManagerId = 99L,
                status = DownloadStatus.COMPLETE,
                localUri = "content://descargas/11",
                updatedAt = 5L,
                podcastId = 7L,
                title = "Episodio",
                podcastTitle = "Programa",
                imageUrl = "https://img.example/e.png",
                durationSec = 60L,
                sizeBytes = 1_024L,
            )
        val expected =
            DownloadRecord(
                serverId = "s1",
                episodeId = 11L,
                downloadManagerId = 99L,
                status = DownloadStatus.COMPLETE,
                localUri = "content://descargas/11",
                updatedAt = 5L,
                podcastId = 7L,
                title = "Episodio",
                podcastTitle = "Programa",
                imageUrl = "https://img.example/e.png",
                durationSec = 60L,
                sizeBytes = 1_024L,
            )

        assertEquals(expected, entity.toRecord())
        assertEquals(entity, expected.toEntity())
    }

    @Test
    fun `los campos opcionales admiten nulo`() {
        val record = DownloadRecord("", 7L, 3L, DownloadStatus.RUNNING, null, 1L)

        assertEquals(record, record.toEntity().toRecord())
        assertEquals(null, record.title)
        assertEquals(null, record.sizeBytes)
    }
}
