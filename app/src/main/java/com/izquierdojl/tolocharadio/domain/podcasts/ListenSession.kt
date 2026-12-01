package com.izquierdojl.tolocharadio.domain.podcasts

import java.util.UUID

/** Milisegundos por segundo. */
private const val MS_PER_SEC = 1_000L

/** Estado de escucha que se compara para decidir si hay algo que enviar. */
data class ProgressSnapshot(
    val positionSec: Long,
    val listenedMs: Long,
    val completed: Boolean,
)

/** Informe de progreso listo para enviar (idempotente por [sequence]). */
data class ProgressReport(
    val episodeId: Long,
    val sessionId: String,
    val sequence: Long,
    val snapshot: ProgressSnapshot,
    val durationSec: Long?,
)

/**
 * Sesión de escucha del episodio cargado (spec 0063, FR-017/FR-018).
 *
 * Solo genera informes cuando la posición, el tiempo escuchado o la
 * finalización cambian respecto al último envío en vuelo o, si no lo hay,
 * respecto al confirmado. Nace confirmada en [initialPositionSec] para que
 * un reproductor parado no pise lo escuchado en otro dispositivo.
 *
 * No es segura entre hilos: se usa desde el hilo principal.
 */
class ListenSession(
    val episodeId: Long,
    initialPositionSec: Long,
    initialProgressUpdatedAt: Long = 0,
    private val sessionId: String = UUID.randomUUID().toString(),
) {
    private val listening = ListeningTimeTracker()
    private var sequence = 0L
    private var confirmed = ProgressSnapshot(initialPositionSec, listenedMs = 0, completed = false)
    private var confirmedSequence = 0L
    private val inFlight = mutableListOf<ProgressReport>()

    /** Última fecha de escritura del progreso que conoce este dispositivo. */
    var knownProgressUpdatedAt = initialProgressUpdatedAt
        private set

    /** Última posición vista, para cuando el reproductor ya no la tiene. */
    var lastPositionMs = initialPositionSec * MS_PER_SEC
        private set

    /** Última duración conocida (0 si no se sabe). */
    var lastDurationMs = 0L
        private set

    /**
     * Registra una muestra del reproductor.
     *
     * @param closing `true` en la muestra que cierra un tramo de escucha
     *   (pausa o error): cuenta el último avance antes de parar.
     */
    fun sample(
        positionMs: Long,
        durationMs: Long,
        playing: Boolean,
        closing: Boolean = false,
    ) {
        if (closing) listening.synchronize(positionMs) else listening.onProgress(positionMs, playing)
        remember(positionMs, durationMs)
    }

    /** Siguiente informe, o null si no hay cambios que enviar. */
    fun nextReport(
        positionMs: Long,
        durationMs: Long,
        playing: Boolean,
        completed: Boolean = false,
    ): ProgressReport? {
        listening.onProgress(positionMs, playing)
        remember(positionMs, durationMs)
        val snapshot =
            ProgressSnapshot(
                positionSec = (if (completed) durationMs else positionMs) / MS_PER_SEC,
                listenedMs = listening.totalMs,
                completed = completed,
            )
        val baseline = inFlight.lastOrNull()?.snapshot ?: confirmed
        val unchanged =
            snapshot.positionSec == baseline.positionSec &&
                snapshot.listenedMs == baseline.listenedMs &&
                (!completed || baseline.completed)
        if (unchanged) return null
        sequence += 1
        val report =
            ProgressReport(
                episodeId = episodeId,
                sessionId = sessionId,
                sequence = sequence,
                snapshot = snapshot,
                durationSec = durationMs.takeIf { it > 0L }?.div(MS_PER_SEC),
            )
        inFlight += report
        return report
    }

    /** El servidor aceptó [report] y escribió el progreso en [updatedAt]. */
    fun confirm(
        report: ProgressReport,
        updatedAt: Long,
    ) {
        inFlight -= report
        if (report.sequence > confirmedSequence) {
            confirmedSequence = report.sequence
            confirmed =
                report.snapshot.copy(completed = report.snapshot.completed || confirmed.completed)
        }
        knownProgressUpdatedAt = maxOf(knownProgressUpdatedAt, updatedAt)
    }

    /** El envío falló: queda sin confirmar y se reintentará. */
    fun reject(report: ProgressReport) {
        inFlight -= report
    }

    private fun remember(
        positionMs: Long,
        durationMs: Long,
    ) {
        lastPositionMs = positionMs
        if (durationMs > 0L) lastDurationMs = durationMs
    }
}
