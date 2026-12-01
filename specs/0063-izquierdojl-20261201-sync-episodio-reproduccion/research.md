# Research: episodio en reproducción sincronizado

Fuentes: `../tolocharadio` rama `main` (release v0.45.0): `openapi.ts`,
`routes/podcasts.ts`, `services/podcasts/{queue,progress}.ts`,
`stores/{player,currentEpisodeSync,podcastAdvance}.ts` y el change
`2026-12-01-sync-episodio-en-reproduccion`.

## D1. La orquestación sale del ViewModel a un singleton

- **Decisión**: `EpisodeSessionCoordinator` (`domain/podcasts`, `@Singleton`) pasa
  a ser dueño del episodio cargado, la sesión de escucha, el progreso, la
  publicación y el avance. `EpisodePlayerViewModel` queda como adaptador de UI.
- **Motivo**: FR-014 y FR-019. El `ViewModel` es de ámbito de Activity: si la
  Activity muere con el servicio sonando, hoy no se informa progreso, y reanudar
  desde la notificación o los auriculares no pasa por él.
- **Alternativas**: observar desde `RadioPlaybackService` (acopla reglas de
  negocio a Android y no cubre el estado restaurado, que no arranca servicio);
  mantenerlo en el `ViewModel` (no cumple FR-019).

## D2. Estado `Cued` en el controlador

- **Decisión**: `EpisodePlaybackController.State.Cued(episode, podcast,
  positionMs, durationMs, rate)`: cargado en pausa sin fuente. `cue()` suelta la
  fuente anterior (`stop` + `clearMediaItems`) para que ningún mando externo la
  reanude. `seekTo`, `skip` y `setRate` solo cambian el estado.
  `isEpisodeActive()` es falso en `Cued` (no ocupa el player).
- **Motivo**: FR-003/FR-004: sin MediaItem no hay notificación, servicio en primer
  plano ni URL firmada. Sirve también para temporizador y parada externa.
- **Alternativa**: preparar el `MediaItem` con `playWhenReady=false` (pide URL
  firmada y levanta notificación).

## D3. Reanudar, pausar y parar desde fuera

Defectos actuales detectados en el controlador, imprescindibles para FR-008,
FR-014 y FR-021:

| Hoy | Cambio |
|---|---|
| `playWhenReady=true` (notificación, auriculares) no cambia el estado | pasa a `Active(playing=true)`; si había recarga pendiente, recarga |
| Pausa por ruido/foco (`reason != USER_REQUEST`) deja `playing=true` | cualquier `playWhenReady=false` marca pausa |
| `player.stop()` externo deja la tarjeta «sonando» | `STATE_IDLE` sin `playerError` y sin Cast emite `StoppedExternally` |
| Tras `fail()` se suelta el listener | se conserva; `isPlaying=true` recupera el estado |

El «Stop» de la notificación llama además a `coordinator.interrupt()` antes de
detener el player.

## D4. Publicación basada en transiciones de estado

- **Decisión**: el coordinador observa `controller.state`; al entrar en
  `Active(playing=true)` desde un estado sin audio publica el actual (una vez por
  tramo). `Reconnecting`/`WaitingForNetwork` no cierran el tramo, así una
  reconexión no «roba» el actual. Al salir del tramo guarda progreso.
- **Motivo**: un único punto cubre tarjeta, lista, cola, auto-avance, panel,
  notificación y auriculares.
- **Alternativa**: publicar en cada llamada (`play`, `toggle`…): deja fuera los
  mandos externos.

## D5. Una sola cola de escrituras

- **Decisión**: `EpisodeWriteQueue` (Mutex FIFO) para progreso, `PUT`/`DELETE
  current` y `DELETE queue/{id}`; expone si hay envíos pendientes.
- **Motivo**: garantiza FR-015, FR-016 y el orden completar → quitar → publicar
  del fin de episodio; FR-009 necesita saber si quedan envíos.
- **Diferencia con la web**: allí el progreso no va encadenado; aquí sí, por
  simplicidad y determinismo. Las llamadas fallan por timeout, no bloquean sin fin.

## D6. Progreso solo con cambios

- **Decisión**: `ListenSession` puro: compara `(positionSec, listenedMs,
  completed)` con el último envío en vuelo o, si no hay, con el confirmado.
  `knownProgressUpdatedAt` = máximo de la restauración y de las respuestas.
- **Motivo**: FR-017/FR-018 y corrige el keepalive en pausa. Comparar con el
  envío en vuelo permite mandar un regreso a la posición confirmada y evita
  duplicados.
- Se conservan: reporte periódico de 30 s, posición truncada a segundos y reglas
  `resumePositionSec`.

## D7. Sincronización por consulta

- `CurrentEpisodeSynchronizer`: bucle en primer plano con sesión `Ready` (al
  quedar lista y cada 30 s) más una consulta en `ON_RESUME`; una sola en vuelo.
- Reglas puras en `CurrentEpisodeSyncPolicy` (`canSync`, `isUnchanged`,
  `decide`, `restorePositionSec`). `isUnchanged` compara también la posición, para
  descartar respuestas si un mando externo movió el reproductor.
- Si `revision` difiere de la de `QueueRepo`, recarga la cola (FR-013).
- Solo con capacidad `podcasts` del servidor.
- Datos del programa: `EpisodesRepo.detail(podcastId)`; si fallan, no se cambia.

## D8. Servidor anterior

- `GET /podcasts/queue/current` → 404 marca `UNSUPPORTED`; un `200` posterior,
  `SUPPORTED`. `PUT` con 404 distinto de `EPISODE_NOT_FOUND` marca `UNSUPPORTED`.
- En `UNSUPPORTED` no se envía `PUT` ni `DELETE current`; ningún error se muestra.
- `PodcastQueue.current` es `null` por defecto.

## D9. Radio y episodio

- `ActiveStationHolder` no se limpia hoy al arrancar un episodio, así que no
  sirve para saber si hay una emisora cargada. Se introduce el puerto
  `RadioOccupancy` (implementado por el holder): el coordinador lo libera al tomar
  el reproductor y `PlayerViewModel` pasa a `Idle` cuando hay episodio cargado.
  De paso evita que el fin de una sesión Cast reanude una emisora antigua.
- `PlayerViewModel.play` → `handOverToRadio()`; `PlayerViewModel.stop` →
  `interrupt()` (cubre el temporizador de sueño, que solo llama a `stop()`).

## D10. Cambio de cuenta

- Puerto `ActiveAccountListener` (`domain/servers`) que `ServerRepository` invoca
  alrededor de activar otro servidor, eliminar el activo o cambiar el email del
  activo: guarda la posición **antes** de que cambien los tokens; si la operación
  falla, no vacía.
- Al eliminar el activo la app no reinicia y la red sigue apuntando al servidor
  borrado (comportamiento preexistente): la sincronización del actual queda
  suspendida hasta el siguiente arranque para no restaurar desde él.

## D11. Cola

- `QueueState.current`; `reorder` envía solo `items`; `clear` sin
  `keepEpisodeId`.
- Se eliminan `mergeQueueOrder`, `applyQueueOrder`, `nextQueueEpisodeId`,
  `QueueRepo.nextAfter`, `NextEpisodeUseCase`, `setPlayingId` y el filtrado del
  episodio en curso. Queda `nextQueueEpisode(items, endedId)`.
