package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisodeProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Clasificación y filtrado de episodios por estado de escucha (spec 0071). */
class EpisodeFilterTest {
    private fun episode(progress: PodcastEpisodeProgress?) =
        PodcastEpisode(
            id = 1L,
            podcastId = 7L,
            title = "Episodio",
            progress = progress,
        )

    private val unplayed = episode(null)
    private val zeroUnplayed = episode(PodcastEpisodeProgress(positionSec = 0L, completed = false))
    private val inProgress = episode(PodcastEpisodeProgress(positionSec = 120L, completed = false))
    private val completed = episode(PodcastEpisodeProgress(positionSec = 0L, completed = true))

    @Test
    fun `progressState distingue sin empezar en progreso y completado`() {
        assertEquals(EpisodeProgressState.NOT_STARTED, progressState(0L, completed = false))
        assertEquals(EpisodeProgressState.IN_PROGRESS, progressState(1L, completed = false))
        assertEquals(EpisodeProgressState.COMPLETED, progressState(0L, completed = true))
    }

    @Test
    fun `ALL acepta cualquier episodio`() {
        listOf(unplayed, zeroUnplayed, inProgress, completed).forEach {
            assertTrue(EpisodeFilter.ALL.matches(it))
        }
    }

    @Test
    fun `UNPLAYED solo acepta sin empezar y trata null como sin empezar`() {
        assertTrue(EpisodeFilter.UNPLAYED.matches(unplayed))
        assertTrue(EpisodeFilter.UNPLAYED.matches(zeroUnplayed))
        assertFalse(EpisodeFilter.UNPLAYED.matches(inProgress))
        assertFalse(EpisodeFilter.UNPLAYED.matches(completed))
    }

    @Test
    fun `IN_PROGRESS solo acepta posicion mayor que cero sin completar`() {
        assertTrue(EpisodeFilter.IN_PROGRESS.matches(inProgress))
        assertFalse(EpisodeFilter.IN_PROGRESS.matches(unplayed))
        assertFalse(EpisodeFilter.IN_PROGRESS.matches(completed))
    }

    @Test
    fun `COMPLETED manda sobre la posicion y solo acepta completados`() {
        assertTrue(EpisodeFilter.COMPLETED.matches(completed))
        assertFalse(EpisodeFilter.COMPLETED.matches(inProgress))
        assertFalse(EpisodeFilter.COMPLETED.matches(unplayed))
    }

    @Test
    fun `apiValue conserva el contrato de la ficha`() {
        assertEquals("all", EpisodeFilter.ALL.apiValue)
        assertEquals("unplayed", EpisodeFilter.UNPLAYED.apiValue)
        assertEquals("in_progress", EpisodeFilter.IN_PROGRESS.apiValue)
        assertEquals("completed", EpisodeFilter.COMPLETED.apiValue)
    }
}
