package com.izquierdojl.tolocharadio.cast

import androidx.media3.common.Player
import com.google.android.gms.cast.MediaStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sesión retenida, final natural y móvil despierto (bug 0074). */
class CastSessionPolicyTest {
    @Test
    fun `una sesion suspendida sigue siendo duena de la reproduccion`() {
        assertTrue(CastSessionPolicy.isActive(CastConnectionState.CONNECTED, hasPlayer = true))
        assertTrue(CastSessionPolicy.isActive(CastConnectionState.RECONNECTING, hasPlayer = true))
        assertTrue(CastSessionPolicy.isActive(CastConnectionState.CONNECTING, hasPlayer = true))
    }

    @Test
    fun `sin receptor previo ni desconectada no hay nada que retener`() {
        assertFalse(CastSessionPolicy.isActive(CastConnectionState.DISCONNECTED, hasPlayer = true))
        assertFalse(CastSessionPolicy.isActive(CastConnectionState.RECONNECTING, hasPlayer = false))
        assertFalse(CastSessionPolicy.isActive(CastConnectionState.CONNECTING, hasPlayer = false))
    }

    @Test
    fun `hay relevo si falta el medio y se espera un episodio`() {
        val idle = Player.STATE_IDLE
        val loading = Player.STATE_BUFFERING
        assertTrue(CastSessionPolicy.isRelaying(true, resolving = true, episodePlaying = false, idle))
        assertTrue(CastSessionPolicy.isRelaying(true, resolving = false, episodePlaying = true, idle))
        assertFalse(CastSessionPolicy.isRelaying(true, resolving = false, episodePlaying = false, idle))
        assertFalse(CastSessionPolicy.isRelaying(false, resolving = true, episodePlaying = true, idle))
        assertFalse(CastSessionPolicy.isRelaying(true, resolving = false, episodePlaying = true, Player.STATE_READY))
        assertFalse(CastSessionPolicy.isRelaying(true, resolving = false, episodePlaying = true, loading))
    }

    @Test
    fun `solo el reposo por final cuenta como terminado`() {
        val idle = MediaStatus.PLAYER_STATE_IDLE
        assertTrue(CastSessionPolicy.hasFinished(idle, MediaStatus.IDLE_REASON_FINISHED))
        assertFalse(CastSessionPolicy.hasFinished(idle, MediaStatus.IDLE_REASON_CANCELED))
        assertFalse(CastSessionPolicy.hasFinished(idle, MediaStatus.IDLE_REASON_INTERRUPTED))
        assertFalse(CastSessionPolicy.hasFinished(idle, MediaStatus.IDLE_REASON_ERROR))
        assertFalse(
            CastSessionPolicy.hasFinished(MediaStatus.PLAYER_STATE_PLAYING, MediaStatus.IDLE_REASON_FINISHED),
        )
        assertFalse(CastSessionPolicy.hasFinished(null, null))
    }

    @Test
    fun `solo se mantiene despierto mientras suena o carga`() {
        assertTrue(CastSessionPolicy.shouldStayAwake(true, true, Player.STATE_READY))
        assertTrue(CastSessionPolicy.shouldStayAwake(true, true, Player.STATE_BUFFERING))
        assertFalse(CastSessionPolicy.shouldStayAwake(true, false, Player.STATE_READY))
        assertFalse(CastSessionPolicy.shouldStayAwake(true, true, Player.STATE_IDLE))
        assertFalse(CastSessionPolicy.shouldStayAwake(false, true, Player.STATE_READY))
    }
}
