package com.izquierdojl.tolocharadio.domain.podcasts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Progreso solo ante cambios locales (spec 0063, FR-017/FR-018). */
class ListenSessionTest {
    private val durationMs = 1_800_000L

    private fun session(
        positionSec: Long = 600,
        updatedAt: Long = 10,
    ) = ListenSession(episodeId = 1L, initialPositionSec = positionSec, initialProgressUpdatedAt = updatedAt)

    private fun ListenSession.report(
        positionMs: Long,
        playing: Boolean = false,
        completed: Boolean = false,
    ) = nextReport(positionMs, durationMs, playing, completed)

    @Test
    fun `nace confirmada en la posicion inicial y no envia nada`() {
        assertNull(session().report(600_000))
    }

    @Test
    fun `un salto sobre un episodio restaurado se envia`() {
        val report = session().report(630_000)

        assertEquals(630L, report?.snapshot?.positionSec)
        assertEquals(1_800L, report?.durationSec)
        assertEquals(0L, report?.snapshot?.listenedMs)
        assertEquals(1L, report?.sequence)
    }

    @Test
    fun `tras confirmar no reenvia lo mismo`() {
        val session = session()
        session.confirm(session.report(630_000)!!, updatedAt = 20)

        assertNull(session.report(630_000))
    }

    @Test
    fun `un envio en vuelo no se duplica`() {
        val session = session()
        assertNotNull(session.report(630_000))

        assertNull(session.report(630_000))
    }

    @Test
    fun `un envio fallido se reintenta con una secuencia nueva`() {
        val session = session()
        session.reject(session.report(630_000)!!)

        assertEquals(2L, session.report(630_000)?.sequence)
    }

    @Test
    fun `el regreso a la posicion confirmada se envia si hay otro envio en vuelo`() {
        val session = session()
        assertNotNull(session.report(630_000))

        assertEquals(600L, session.report(600_000)?.snapshot?.positionSec)
    }

    @Test
    fun `la finalizacion se envia aunque la posicion no cambie`() {
        val session = session(positionSec = 1_800)

        val report = session.report(1_800_000, completed = true)

        assertEquals(true, report?.snapshot?.completed)
        assertEquals(1_800L, report?.snapshot?.positionSec)
    }

    @Test
    fun `el tiempo escuchado cuenta como cambio`() {
        val session = session()
        session.sample(600_000, durationMs, playing = true)
        session.sample(601_000, durationMs, playing = true)

        assertEquals(1_000L, session.report(601_000, playing = true)?.snapshot?.listenedMs)
    }

    @Test
    fun `buscar en pausa no suma tiempo escuchado`() {
        val session = session()
        session.sample(600_000, durationMs, playing = false)

        assertEquals(0L, session.report(605_000)?.snapshot?.listenedMs)
    }

    @Test
    fun `recuerda la ultima fecha de progreso conocida`() {
        val session = session(updatedAt = 10)
        val first = session.report(610_000)!!
        val second = session.report(620_000)!!

        session.confirm(second, updatedAt = 40)
        session.confirm(first, updatedAt = 30)

        assertEquals(40L, session.knownProgressUpdatedAt)
        assertNull(session.report(620_000))
    }
}
