package com.izquierdojl.tolocharadio.cast

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Notificación retenida entre dos episodios en Cast (bug 0074). */
@OptIn(ExperimentalCoroutinesApi::class)
class CastRelayHoldTest {
    private var waiting = false
    private var releases = 0

    private fun TestScope.hold() = CastRelayHold(backgroundScope, { waiting }, { releases++ })

    private fun TestScope.pass(ms: Long) {
        advanceTimeBy(ms)
        runCurrent()
    }

    @Test
    fun `sin relevo la notificacion se actualiza con normalidad`() =
        runTest {
            assertFalse(hold().evaluate())
            pass(CastRelayHold.LIMIT_MS)
            assertEquals(0, releases)
        }

    @Test
    fun `se retiene hasta que carga el siguiente y luego se actualiza una vez`() =
        runTest {
            val hold = hold()
            waiting = true
            assertTrue(hold.evaluate())
            pass(2_000)

            waiting = false
            assertTrue("el controlador aún puede ver el hueco", hold.evaluate())
            hold.evaluate()
            pass(CastRelayHold.SETTLE_MS)

            assertFalse(hold.evaluate())
            pass(CastRelayHold.LIMIT_MS)
            assertEquals(1, releases)
        }

    @Test
    fun `un segundo hueco antes de soltar sigue retenido`() =
        runTest {
            val hold = hold()
            waiting = true
            hold.evaluate()
            waiting = false
            hold.evaluate()
            waiting = true
            assertTrue(hold.evaluate())

            pass(CastRelayHold.SETTLE_MS * 2)

            assertTrue(hold.held)
            assertEquals(0, releases)
        }

    @Test
    fun `si el siguiente no llega se suelta al agotar el limite`() =
        runTest {
            val hold = hold()
            waiting = true
            hold.evaluate()
            pass(CastRelayHold.LIMIT_MS)

            assertEquals(1, releases)
            assertFalse("no se vuelve a retener la misma espera", hold.evaluate())

            waiting = false
            hold.evaluate()
            waiting = true
            assertTrue("el relevo siguiente sí", hold.evaluate())
        }
}
