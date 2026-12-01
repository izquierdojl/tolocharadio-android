package com.izquierdojl.tolocharadio.domain.podcasts

/** Ocupación del reproductor compartido por la radio (spec 0063). */
interface RadioOccupancy {
    /** `true` si hay una emisora cargada, sonando o en pausa. */
    fun isStationLoaded(): Boolean

    /** Olvida la emisora: un episodio ha tomado el reproductor. */
    fun release()
}
