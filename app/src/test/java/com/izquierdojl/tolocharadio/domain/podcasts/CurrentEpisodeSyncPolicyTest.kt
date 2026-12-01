package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisodeProgress
import com.izquierdojl.tolocharadio.support.testEpisode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reglas puras de restauración y sincronización (spec 0063, FR-002, FR-008–FR-011). */
class CurrentEpisodeSyncPolicyTest {
    private fun progress(
        positionSec: Long,
        updatedAt: Long = 0,
        durationSec: Long? = 1_800,
        completed: Boolean = false,
    ) = PodcastEpisodeProgress(
        positionSec = positionSec,
        durationSec = durationSec,
        completed = completed,
        updatedAt = updatedAt,
    )

    private fun player(
        episodeId: Long? = null,
        positionSec: Long = 0,
        known: Long = 0,
    ) = PlayerSnapshot(
        episodeId = episodeId,
        positionSec = positionSec,
        audioActive = false,
        radioLoaded = false,
        pendingWrites = false,
        actions = 0,
        knownProgressUpdatedAt = known,
    )

    private fun restored(
        positionSec: Long,
        durationSec: Long? = 1_800,
    ): Long {
        val saved = progress(positionSec, durationSec = durationSec)
        return restorePositionSec(testEpisode(durationSec = durationSec, progress = saved))
    }

    @Test
    fun `restaura la posicion exacta en los primeros segundos y en los ultimos`() {
        assertEquals(3L, restored(3))
        assertEquals(1_790L, restored(1_790))
    }

    @Test
    fun `restaura en cero solo si alcanza la duracion`() {
        assertEquals(1_799L, restored(1_799))
        assertEquals(0L, restored(1_800))
        assertEquals(0L, restored(2_000))
    }

    @Test
    fun `un completado por el servidor conserva su posicion`() {
        val episode = testEpisode(progress = progress(1_750, completed = true))

        assertEquals(1_750L, restorePositionSec(episode))
    }

    @Test
    fun `sin duracion en el progreso usa la del episodio y sin progreso es cero`() {
        val noDuration = testEpisode(durationSec = 100, progress = progress(120, durationSec = null))

        assertEquals(0L, restorePositionSec(noDuration))
        assertEquals(0L, restorePositionSec(testEpisode(progress = null)))
        assertEquals(50L, restored(50, durationSec = null))
    }

    @Test
    fun `no sincroniza con audio activo, emisora cargada o envios pendientes`() {
        assertTrue(CurrentEpisodeSyncPolicy.canSync(player()))
        assertFalse(CurrentEpisodeSyncPolicy.canSync(player().copy(audioActive = true)))
        assertFalse(CurrentEpisodeSyncPolicy.canSync(player().copy(radioLoaded = true)))
        assertFalse(CurrentEpisodeSyncPolicy.canSync(player().copy(pendingWrites = true)))
    }

    @Test
    fun `descarta la respuesta si el reproductor cambio`() {
        val before = player(episodeId = 1, positionSec = 10)

        assertTrue(CurrentEpisodeSyncPolicy.isUnchanged(before, before.copy()))
        assertFalse(CurrentEpisodeSyncPolicy.isUnchanged(before, before.copy(actions = 1)))
        assertFalse(CurrentEpisodeSyncPolicy.isUnchanged(before, before.copy(episodeId = 2)))
        assertFalse(CurrentEpisodeSyncPolicy.isUnchanged(before, before.copy(positionSec = 40)))
        assertFalse(CurrentEpisodeSyncPolicy.isUnchanged(before, before.copy(audioActive = true)))
        assertFalse(CurrentEpisodeSyncPolicy.isUnchanged(before, before.copy(pendingWrites = true)))
    }

    @Test
    fun `con el reproductor vacio carga el actual y sin actual no hace nada`() {
        val episode = testEpisode(id = 5)

        assertEquals(SyncAction.Replace(episode), CurrentEpisodeSyncPolicy.decide(player(), episode))
        assertEquals(SyncAction.None, CurrentEpisodeSyncPolicy.decide(player(), null))
    }

    @Test
    fun `sin actual en el servidor vacia el reproductor`() {
        assertEquals(SyncAction.Clear, CurrentEpisodeSyncPolicy.decide(player(episodeId = 1), null))
    }

    @Test
    fun `otro episodio sustituye al cargado`() {
        val other = testEpisode(id = 2)

        assertEquals(SyncAction.Replace(other), CurrentEpisodeSyncPolicy.decide(player(episodeId = 1), other))
    }

    @Test
    fun `el mismo episodio solo se actualiza con un progreso posterior y distinto`() {
        val loaded = player(episodeId = 1, positionSec = 600, known = 100)
        val newer = testEpisode(id = 1, progress = progress(1_700, updatedAt = 101))
        val sameDate = testEpisode(id = 1, progress = progress(1_700, updatedAt = 100))
        val older = testEpisode(id = 1, progress = progress(30, updatedAt = 50))
        val samePosition = testEpisode(id = 1, progress = progress(600, updatedAt = 200))

        assertEquals(SyncAction.Replace(newer), CurrentEpisodeSyncPolicy.decide(loaded, newer))
        assertEquals(SyncAction.None, CurrentEpisodeSyncPolicy.decide(loaded, sameDate))
        assertEquals(SyncAction.None, CurrentEpisodeSyncPolicy.decide(loaded, older))
        assertEquals(SyncAction.None, CurrentEpisodeSyncPolicy.decide(loaded, samePosition))
    }
}
