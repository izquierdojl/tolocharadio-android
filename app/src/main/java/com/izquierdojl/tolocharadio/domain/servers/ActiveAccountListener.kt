package com.izquierdojl.tolocharadio.domain.servers

/** Resultado de una operación que podía cambiar la cuenta activa. */
enum class AccountChangeOutcome {
    /** La operación falló o no cambió nada. */
    UNCHANGED,

    /** Hay otro servidor o cuenta activos. */
    CHANGED,

    /**
     * Se eliminó el servidor activo: la red sigue apuntando a él hasta el
     * siguiente arranque.
     */
    ACTIVE_REMOVED,
}

/**
 * Aviso alrededor de un cambio de la cuenta activa (activar otro servidor,
 * eliminar el activo o cambiar su email), spec 0063 FR-022.
 */
interface ActiveAccountListener {
    /** Antes de tocar credenciales: último momento para escribir en la cuenta actual. */
    suspend fun beforeAccountChange()

    /** Al terminar la operación, haya cambiado algo o no. */
    suspend fun afterAccountChange(outcome: AccountChangeOutcome)
}
