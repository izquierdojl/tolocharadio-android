package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.support.testEpisode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Siguiente episodio según la cola devuelta al quitar el terminado (spec 0063, FR-024). */
class QueueOrderTest {
    @Test
    fun `el siguiente es el primero de la cola`() {
        assertEquals(2L, nextQueueEpisode(listOf(testEpisode(2), testEpisode(3)), endedEpisodeId = 1L)?.id)
    }

    @Test
    fun `se salta el terminado si aun figura`() {
        assertEquals(3L, nextQueueEpisode(listOf(testEpisode(1), testEpisode(3)), endedEpisodeId = 1L)?.id)
    }

    @Test
    fun `sin otro episodio no hay siguiente`() {
        assertNull(nextQueueEpisode(listOf(testEpisode(1)), endedEpisodeId = 1L))
        assertNull(nextQueueEpisode(emptyList(), endedEpisodeId = 1L))
    }
}
