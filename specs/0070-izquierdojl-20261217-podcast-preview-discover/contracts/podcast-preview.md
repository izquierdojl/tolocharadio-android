# Contrato: Previsualización de podcasts desde Descubrir

**Feature**: `0070-izquierdojl-20261217-podcast-preview-discover`
**Fecha**: 2026-12-17
**Fuentes**: [spec.md](../spec.md), OpenAPI del servidor existente y paridad con
`apps/web/src/components/podcasts/PodcastPreviewDialog.tsx`.

## 1. API consumida (sin cambios en servidor ni DTOs nuevos)

Base `{baseUrl}/api/v1`, autenticación Bearer existente; errores
`{error:{code,message,status,details?}}` mapeados con `DomainError.userMessage()`
a español, sin volcar mensajes técnicos crudos ni PII.

| Método y ruta | Entrada | Respuesta | Uso |
|---|---|---|---|
| `POST /podcasts/resolve` | `{ "feedUrl": string }` | `{ "podcast": PodcastSummary, "episodes": { "items": PodcastEpisode[], "pagination": { offset, limit, hasMore } } }` | Abrir/Reintentar previsualización; no crea suscripción; `episodes.items` ordenado por fecha descendente y limitado a 20 por servidor; UI consume solo `items.take(10)`. |
| `POST /podcasts/subscriptions` | `{ "podcastId": <id> }` (se admite `{ "feedUrl": string }` en el contrato) | `{ "podcast": PodcastSummary }` | Botón «Suscribirse»; la app usa `podcastId` por paridad web; el repo relanza `GET /podcasts/subscriptions` (`list()`) y publica flujos. |
| `PUT /podcasts/queue/current` | `{ "episodeId": <id> }` (sin `previous`; clarificación 2026-12-17) | `{ "queue": PodcastQueue }` | Se reutiliza el flujo existente del reproductor; el servidor aplica `previous: "next"` por defecto y mueve el anterior no completado al inicio de «A continuación». No se modifica `SetCurrentEpisodeBody` ni `QueueRepo`. |

Reglas de red:
- No se añaden endpoints, campos, parámetros nuevos ni cambios en backend.
- `POST /podcasts/resolve` se repite en cada apertura/reintento desde la tarjeta
  (no se añade caché de previsualización).
- Al cerrar la hoja se cancelan las peticiones de resolución/suscripción en
  curso y las respuestas tardías no actualizan la UI ni reabren la hoja.
- Suscripción correcta: `subscribed = true`, confirmación visible, refresh de
  `PodcastSubscriptionsRepo` y `EpisodesRepo.invalidateHome()`. Suscripción
  fallida: `subscribed` conserva estado anterior, feedback de error y sin
  invalidar la portada.

## 2. Contrato de interacción de Descubrir

- Tocar la tarjeta (`PodcastSearchRow`) o su título abre la previsualización
  del `feedUrl` de esa tarjeta, en resultados de búsqueda y en el ranking de
  populares, sin abandonar Descubrir.
- Tocar el botón/icono de suscripción de la tarjeta ejecuta únicamente el
  toggle de suscripción existente (`DiscoverViewModel.toggleSubscribe`), con su
  comportamiento actual (incluida la baja si ya estaba suscrito) y sus cachés,
  y NO abre la previsualización.
- La previsualización se presenta como `ModalBottomSheet` con etiqueta
  `PODCAST_PREVIEW_SHEET` y contenido desplazable; Descubrir permanece montado
  detrás para conservar el scroll/estado de la tarjeta de origen.

## 3. Contrato de UI de la previsualización

### Estados

| Estado | Elementos obligatorios | Acciones |
|---|---|---|
| `Loading` | Indicador de progreso (`PODCAST_PREVIEW_LOADING`), texto «Cargando podcast…» | Cerrar siempre disponible |
| `Error` | Contenedor `PODCAST_PREVIEW_ERROR`, título «No se pudo cargar el podcast», mensaje en español | «Reintentar» relanza `resolve` con el mismo `feedUrl`; «Cerrar» cierra la hoja; nunca cierre automático |
| `Ready` | Portada, título, autor, descripción breve (máx. 3 líneas), botón de suscripción, «Ver todos», sección «Últimos episodios» y lista de hasta 10 filas (o «Todavía no hay episodios disponibles.») | Suscribirse/Suscrito (sin baja), «Ver todos», reproducir/pausar/reintentar por episodio |

### Botón de suscripción y feedback

- `podcast.isSubscribed == false` y sin petición: «Suscribirse», habilitado.
- Petición en curso: «Suscribiendo…», deshabilitado; pulsaciones repetidas no
  lanzan peticiones duplicadas.
- Éxito: «Suscrito», deshabilitado; confirmación visible en la hoja
  («Te has suscrito a <título>.»).
- Error: conserva «Suscribirse» (estado anterior), feedback de error en español
  en la hoja; no se pierde la previsualización ni la portada.
- `podcast.isSubscribed == true` (o ya suscrito en esta sesión): «Suscrito»,
  deshabilitado; nunca ejecuta baja.

### «Ver todos»

- `TextButton` visible en estado `Ready`; al pulsarlo invoca
  `onOpenShow(podcast.id)` y `DiscoverScreen` cierra la previsualización
  (`previewViewModel.close()`) y navega a `Routes.podcastShow(podcast.id)`
  (pantalla existente `PodcastShowScreen`). No modifica la ficha ni su
  comportamiento y no toca el reproductor.

### Filas de episodio (máximo 10, `PODCAST_PREVIEW_EPISODE`)

Cada fila muestra:
- título (máx. 2 líneas),
- fecha de publicación formateada (`d MMM yyyy`)
- duración formateada (`formatEpisodeDuration`, con fallback
  `episode.durationSec ?: episode.progress?.durationSec`),
- progreso si existe (barra si no completado con `positionSec > 0` y duración >
  0; etiqueta «Completado» si `progress.completed`),
- un único botón de acción con nombre accesible:
  - «Reproducir» (icono Play) cuando el episodio no es el actual o está en pausa,
  - «Pausar» (icono Pause) cuando es el episodio actual y está sonando,
  - «Reintentar» (icono reintento) cuando es el episodio actual y
    `EpisodePlayerUi.failed == true`.

Prohibido en la fila/hoja: favorito, cola manual, listas, descarga, apertura de
ficha de episodio, pulsación larga con acciones o cualquier otro control. Tocar
la fila fuera del botón no ejecuta ninguna acción.

### Cierre, foco y accesibilidad

- Botón de cierre con `contentDescription = "Cerrar previsualización"` y
  objetivo táctil ≥ 48 dp.
- Cierre alternativo por gesto/atrás y toque fuera mediante
  `ModalBottomSheet(onDismissRequest = ...)`.
- Al cerrar se vuelve a Descubrir con la tarjeta de origen visible/enfocada y
  su estado conservado; se cancelan peticiones en curso.
- La apertura/cierre no invoca ningún método de reproducción ni de cola.

## 4. Contrato de reproducción y cola

- Reutiliza `EpisodePlayerViewModel` a ámbito de Activity; no crea player,
  cola ni ViewModel de reproducción nuevos.
- Acción de episodio:
  - mismo episodio cargado → `toggle()` (pausa/reanuda; en error reintenta),
  - episodio distinto → `play(episode, podcast)` con el podcast de la
    previsualización, aunque el usuario no esté suscrito.
- La reproducción iniciada se registra con el flujo existente
  `EpisodeSessionCoordinator` → `CurrentEpisodePublisher` →
  `PUT /podcasts/queue/current {episodeId}`; el episodio aparece «En
  reproducción» y el anterior no completado pasa al principio de «A
  continuación».
- Abrir/cerrar la previsualización o pulsar «Ver todos» no interrumpe, pausa,
  reinicia ni reordena la reproducción/cola.
- No se modifica `SetCurrentEpisodeBody`, `QueueRepo`, `CurrentEpisodePublisher`
  ni `EpisodeSessionCoordinator` más allá de exponer `failed` en
  `EpisodePlayerUi`.

## 5. Etiquetas de test y textos estables

| Etiqueta / texto | Uso |
|---|---|
| `PODCAST_SEARCH_ROW` | Tarjeta de búsqueda/ranking clicable |
| `PODCAST_PREVIEW_SHEET` | Contenedor de la hoja |
| `PODCAST_PREVIEW_LOADING` | Indicador de carga (aplicado en la fila/estado de carga) |
| `PODCAST_PREVIEW_ERROR` | Contenedor de error |
| `PODCAST_PREVIEW_EPISODE` | Fila de episodio (aplicado en cada fila de la lista) |
| «Cerrar previsualización» | `contentDescription` del botón de cierre |
| «Reproducir» / «Pausar» / «Reintentar» | `contentDescription` de la acción de episodio |
| «Suscribirse» / «Suscribiendo…» / «Suscrito» | Estado visible del botón de suscripción |
| «Ver todos» | Enlace a la ficha |
| «No se pudo cargar el podcast» / «Reintentar» / «Cerrar» | Estado de error |

No se añaden cadenas a recursos de Android si se mantiene el patrón actual de
textos en español en el composable; deben ser idénticas en tests y UI.
