package com.izquierdojl.tolocharadio.domain.podcasts

import com.izquierdojl.tolocharadio.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Escrituras encadenadas en orden (spec 0063, FR-015/FR-016). */
@OptIn(ExperimentalCoroutinesApi::class)
class EpisodeWriteQueueTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    @Test
    fun `ejecuta en el orden pedido aunque la primera tarde`() =
        runTest {
            val writes = EpisodeWriteQueue(backgroundScope)
            val gate = CompletableDeferred<Unit>()
            val done = mutableListOf<Int>()

            writes.submit {
                gate.await()
                done += 1
            }
            writes.submit { done += 2 }
            runCurrent()
            assertEquals(emptyList<Int>(), done)
            assertEquals(2, writes.pending)

            gate.complete(Unit)
            runCurrent()
            assertEquals(listOf(1, 2), done)
            assertEquals(0, writes.pending)
        }

    @Test
    fun `un fallo no rompe la cadena`() =
        runTest {
            val writes = EpisodeWriteQueue(backgroundScope)

            val failed = writes.submit<Unit> { error("boom") }
            val next = writes.submit { 2 }
            runCurrent()

            assertTrue(failed.isCancelled)
            assertEquals(2, next.await())
            assertEquals(0, writes.pending)
        }

    @Test
    fun `awaitIdle espera a los envios pendientes`() =
        runTest {
            val writes = EpisodeWriteQueue(backgroundScope)
            val gate = CompletableDeferred<Unit>()
            writes.submit { gate.await() }
            var idle = false

            writes.submit { idle = true }
            runCurrent()
            assertFalse(idle)

            gate.complete(Unit)
            writes.awaitIdle()
            assertTrue(idle)
            assertEquals(0, writes.pending)
        }

    @Test
    fun `cancelAll descarta lo pendiente y sigue aceptando envios`() =
        runTest {
            val writes = EpisodeWriteQueue(backgroundScope)
            val gate = CompletableDeferred<Unit>()
            var ran = false
            writes.submit { gate.await() }
            writes.submit { ran = true }

            writes.cancelAll()
            gate.complete(Unit)
            runCurrent()

            assertFalse(ran)
            assertEquals(0, writes.pending)
            assertEquals(3, writes.submit { 3 }.await())
        }
}
