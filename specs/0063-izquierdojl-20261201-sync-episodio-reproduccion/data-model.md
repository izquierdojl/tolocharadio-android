# Data model

Sin cambios en Room ni DataStore: todo es estado en memoria o del servidor.

## DTO

- `PodcastQueue`: añade `current: PodcastEpisode? = null`; `items` = «a
  continuación».
- `PodcastQueueCurrent(revision: Long = 0, current: PodcastEpisode? = null)`.
- `SetCurrentEpisodeBody(episodeId: Long)`. No se envía `previous`: Android no
  tiene «siguiente episodio», así que siempre aplica `next` (por defecto).

## `QueueState` (`data/repo`)

`revision`, `current: PodcastEpisode?`, `items`, `limit`. `reset()` vuelve al
valor inicial al cambiar de cuenta.

## `EpisodePlaybackController.State`

```text
Idle · Loading · Active(playing) · WaitingForNetwork · Reconnecting · Error · Cued (nuevo)
```

Audio activo = `Loading`, `Active(playing)`, `WaitingForNetwork`, `Reconnecting`.

| Desde | Suceso | Hacia |
|---|---|---|
| Idle, Active, Error | `cue()` | Cued (suelta la fuente) |
| Cued | coordinador resuelve fuente y llama `play()` | Loading → Active |
| Cued | `stop()` / `stopExternal()` | Idle |
| Active(pausa) | `playWhenReady=true` externo | Active(playing) |
| Active(playing) | `playWhenReady=false` (cualquier motivo) | Active(pausa) |
| Error | `isPlaying=true` | Active(playing) |
| Active | `STATE_IDLE` sin error ni Cast | evento `StoppedExternally` → coordinador hace `cue()` |

## `LoadedEpisode` (`domain/podcasts`)

`episode`, `podcast: PodcastSummary?`, `resolving: Boolean`, `message: String?`.
`null` = reproductor sin episodio.

## `ListenSession` (`domain/podcasts`, puro)

| Campo | Uso |
|---|---|
| `episodeId`, `sessionId`, `sequence` | idempotencia del servidor |
| tracker de escucha | `listenedMs` |
| `confirmed(positionSec, listenedMs, completed)` | nace en la posición inicial |
| envíos en vuelo | referencia para «sin cambios» |
| `knownProgressUpdatedAt` | regla de «mismo episodio» |
| `lastPositionMs`, `lastDurationMs` | posición cuando el controlador ya no la tiene |

`nextReport(...)` devuelve `null` si no hay cambios.

## `PlayerSnapshot` y `SyncAction` (puro)

```text
PlayerSnapshot(episodeId?, positionSec, audioActive, radioLoaded, pendingWrites,
               actions, knownProgressUpdatedAt)

canSync      = !audioActive && !radioLoaded && !pendingWrites
isUnchanged  = canSync(now) && mismos actions, episodeId, positionSec
decide       = current == null  -> episodeId != null ? Clear : None
               otro episodio    -> Replace
               mismo episodio   -> updatedAt > known && restorePos != positionSec
                                   ? Replace : None

restorePositionSec(ep) = pos < 0 -> 0; dur > 0 && pos >= dur -> 0; pos
  dur = progress.durationSec ?: durationSec
```

## `CurrentEpisodeSupport`

`UNKNOWN` → `SUPPORTED` / `UNSUPPORTED` (ver research D8).

## Puertos

- `RadioOccupancy { isStationLoaded(): Boolean; release() }`
- `ActiveAccountListener { suspend beforeAccountChange();
  suspend afterAccountChange(outcome) }` con `outcome` =
  `UNCHANGED | CHANGED | ACTIVE_REMOVED`.
