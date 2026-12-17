# Data Model: Previsualización de podcasts desde Descubrir

**Feature**: `0070-izquierdojl-20261217-podcast-preview-discover`
**Date**: 2026-12-17
**Sources**: [spec.md](spec.md), [research.md](research.md), contrato OpenAPI existente

No se añaden tablas Room ni claves DataStore/Preferences. Se reutilizan los DTOs
existentes (`PodcastSummary`, `PodcastEpisode`, `PodcastEpisodePage`,
`PodcastEpisodeProgress`, `PodcastResolveResult`) y se modela el estado de
presentación de la previsualización.

## Entidades de presentación

### `PodcastPreviewUi` (estado sellado del ViewModel)

`feature/podcasts/preview/PodcastPreviewViewModel.kt`

| Estado | Campos | Reglas / invariantes |
|---|---|---|
| `Closed` | — | No hay hoja visible; se cancelan trabajos de resolución/suscripción en curso. |
| `Loading` | `feedUrl: String` | `feedUrl` capturado tal cual de la tarjeta de origen (puede ser vacío o inválido; `resolveFeed` lo valida y lo convierte en `Error`). Muestra indicador de carga; la hoja sigue pudiendo cerrarse. |
| `Error` | `feedUrl: String`, `message: String` | `feedUrl` es el mismo valor capturado que falló y se reutiliza en `retry()`; `message` es un texto en español mapeado con `DomainError.userMessage()` y nunca el mensaje técnico crudo. Permite `retry()` y `close()`. |
| `Ready` | `feedUrl: String`, `podcast: PodcastSummary`, `episodes: List<PodcastEpisode>`, `subscribed: Boolean`, `subscribing: Boolean`, `feedback: PreviewFeedback?` | `episodes` contiene como máximo los 10 primeros ítems de `episodes.items` en el orden recibido (fecha descendente); `subscribed` nace de `podcast.isSubscribed` y, si era `false`, solo pasa a `true` tras un alta correcta; `subscribing` bloquea altas duplicadas; `feedback` es confirmación o error de suscripción. |

### `PreviewFeedback` (mensaje de suscripción)

| Campo | Tipo | Reglas |
|---|---|---|
| `message` | `String` | Texto visible en español: confirmación («Te has suscrito a <título>.») o error mapeado. |
| `isError` | `Boolean` | `true` para error (estado anterior conservado), `false` para confirmación. |

### `PodcastPreviewEpisode` (proyección/vista de episodio en la hoja)

Es una proyección de `PodcastEpisode` sin entidad nueva de dominio ni DTO nuevo
(puede consumirse directamente desde `PodcastEpisode`); los campos consumidos son:

| Campo | Origen | Regla de presentación |
|---|---|---|
| `id` | `PodcastEpisode.id` | Clave de fila y de comparación con el episodio actual del reproductor. |
| `title` | `PodcastEpisode.title` | Visible en la fila. |
| `publishedAt` | `PodcastEpisode.publishedAt` | Fecha corta `d MMM yyyy`; se omite si es nula. |
| `durationSec` | `PodcastEpisode.durationSec` o `progress?.durationSec` | Se formatea con `formatEpisodeDuration`; si no hay duración se muestra el valor neutro existente (`--:--`). |
| `progress` | `PodcastEpisode.progress` (`PodcastEpisodeProgress`) | Si existe y no está completado con `positionSec > 0` y duración > 0, barra de progreso; si `completed`, etiqueta «Completado». No añade acciones. |

Restricciones duras:
- La lista visible está limitada a `PREVIEW_EPISODE_LIMIT = 10` (`items.take(10)`),
  aunque la respuesta contenga hasta 20 (contrato del servidor).
- No se ordena en cliente: se conserva el orden de fecha descendente del
  servidor.
- No se exponen en la hoja `isFavorite`, acciones de cola/listas/descarga ni
  apertura de ficha; esos campos del DTO se ignoran.

### `EpisodePlayerUi.failed` (extensión del estado del reproductor)

`feature/podcasts/EpisodePlayerViewModel.kt`

| Campo | Tipo | Regla |
|---|---|---|
| `failed` | `Boolean` (default `false`) | `true` solo cuando el episodio cargado está en `EpisodePlaybackController.State.Error`, o cuando falla la resolución de la fuente del episodio sin episodio actual en el controlador; `false` en `Loading`/`Active`/`WaitingForNetwork`/`Reconnecting`/`Cued`/`Idle` y al cambiar de episodio con éxito. Permite a la fila mostrar `Reintentar`; la acción sigue siendo `toggle()`/`resume()` existente. |

### `PreviewEpisodeActionState` (derivado en UI)

| Condición (por `episode` vs `playerUi`) | Etiqueta accesible / icono | Acción invocada en `EpisodePlayerViewModel` |
|---|---|---|
| `playerUi.episode?.id == episode.id` y `playerUi.failed` | «Reintentar» | `toggle()` (reanuda/reintenta) |
| `playerUi.episode?.id == episode.id` y `playerUi.playing` | «Pausar» | `toggle()` |
| Resto (incluido otro episodio o pausado) | «Reproducir» | `if (mismo id) toggle() else play(episode, podcast)` |

No existe botón/fila para favorito, cola manual, listas, descarga ni ficha de
episodio.

## Invalidación de cachés

### `EpisodesRepo.homeInvalidated` / `invalidateHome()`

`data/repo/EpisodesRepo.kt`

| Elemento | Tipo | Regla |
|---|---|---|
| `homeInvalidated` | `SharedFlow<Unit>` | Emite un evento cuando cambia una suscripción que afecta a la portada; buffer de 1 evento; sin replay. |
| `invalidateHome()` | `fun` | Emite el evento tras una suscripción correcta desde la previsualización. No se llama en error ni al cerrar. |
| `PodcastHomeViewModel` | consumidor | Colecciona el flujo y ejecuta `refreshSilently()`; conserva contenido visible y recarga `GET /podcasts/home`. |

Las suscripciones se invalidan/refrescan mediante el `list()` que ya ejecuta
`PodcastSubscriptionsRepo.subscribe(podcastId)` tras el alta correcta,
publicando `subscriptions`, `subscribedIds` y `subscribedFeedUrls`.

## Contrato de red consumido (sin cambios)

- `POST /api/v1/podcasts/resolve` — body `{ "feedUrl": string }`; respuesta
  `{ podcast: PodcastSummary, episodes: PodcastEpisodePage }`; no crea
  suscripción; `episodes.items` limitado a 20 por el servidor.
- `POST /api/v1/podcasts/subscriptions` — body `{ "podcastId": <id> }`
  (o `{ "feedUrl": string }` según contrato); respuesta `{ podcast }`; la app
  usa `podcastId` por paridad web.
- `PUT /api/v1/podcasts/queue/current` — body `{ "episodeId": <id> }` sin
  `previous` (clarificación 2026-12-17); el servidor aplica `previous: "next"`
  por defecto. No se modifica `SetCurrentEpisodeBody` ni `QueueRepo`.

## Relaciones y flujo

```text
Tarjeta Descubrir (PodcastSearchResult.feedUrl)
  -> PodcastPreviewViewModel.open(feedUrl)
     -> Loading
        -> PodcastSubscriptionsRepo.resolveFeed(feedUrl) [POST /podcasts/resolve]
           -> Error(message) --retry--> resolveFeed(feedUrl)
           -> Ready(podcast, episodes.take(10), subscribed = podcast.isSubscribed)
                -> subscribe() [POST /podcasts/subscriptions {podcastId}]
                   -> OK: subscribed=true, feedback confirmación,
                          repo.list() refresca suscripciones, EpisodesRepo.invalidateHome()
                   -> ERR: subscribed sin cambios, feedback error
                -> play/pause/retry de episodio -> EpisodePlayerViewModel existente
                     -> EpisodeSessionCoordinator -> CurrentEpisodePublisher
                        -> PUT /podcasts/queue/current {episodeId} (flujo existente)
                -> Ver todos -> close() + onOpenShow(podcast.id) -> PodcastShowScreen existente
                -> close() (botón/atrás/gesto/toque fuera) -> Closed + cancelar trabajos
```
