package com.izquierdojl.tolocharadio.cast

import com.izquierdojl.tolocharadio.feature.player.PlayerStateType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cuándo se transfiere la radio al conectar a Cast (bug 0073). */
class CastHandoffPolicyTest {
    @Test
    fun `al iniciar sesion solo se transfiere lo que suena o carga`() {
        val transferred = PlayerStateType.entries.filter(CastHandoffPolicy::onSessionStarted)
        assertEquals(listOf(PlayerStateType.BUFFERING, PlayerStateType.PLAYING), transferred)
    }

    @Test
    fun `al reanudar no se recarga un receptor con medio`() {
        assertFalse(CastHandoffPolicy.onSessionResumed(PlayerStateType.PLAYING, true, remoteHasMedia = true))
    }

    @Test
    fun `al reanudar no se transfiere si el motor local no suena`() {
        assertFalse(CastHandoffPolicy.onSessionResumed(PlayerStateType.PLAYING, false, remoteHasMedia = false))
    }

    @Test
    fun `al reanudar se transfiere si suena en local y el receptor esta vacio`() {
        assertTrue(CastHandoffPolicy.onSessionResumed(PlayerStateType.PLAYING, true, remoteHasMedia = false))
    }
}
