# Data Model: Insignia de episodios reproducidos y filtro por defecto en Inicio y Suscripciones

**Feature**: `0071-izquierdojl-20261218-played-badge-default-filter`
**Input**: [spec.md](spec.md) · [research.md](research.md)

## Entidades y valores

### Episodio (existente, sin cambios de contrato)

`PodcastEpisode` sigue siendo la fuente de datos de la UI (`app/src/main/java/.../data/remote/dto/PodcastDtos.kt`):

| Campo relevante | Tipo | Uso en la feature |
|---|---|---|
| `id` | `Long` | Identidad del episodio y clave de listas |
| `podcastId` | `Long` | Asociación con el programa |
| `title`, `description`, `publishedAt`, `durationSec`, `imageUrl` | existentes | Presentación existente |
| `progress` | `PodcastEpisodeProgress?` | Fuente del estado de escucha; `null` = sin empezar |
| `isFavorite` | `Boolean` | Sin cambios |

`PodcastEpisodeProgress` (existente):

| Campo | Tipo | Regla |
|---|---|---|
| `positionSec` | `Long` | Posición conocida; se usa si `completed` es falso |
| `durationSec` | `Long?` | Duración conocida para barra de progreso/restante |
| `completed` | `Boolean` | `true` = reproducido/completado; manda sobre `positionSec` |
| `completedAt` | `Long?` | Sin cambios |

`PodcastHome` (respuesta existente de `GET /podcasts/home`): `continueListening`,
`latestEpisodes`, `subscriptions`, `queue`. La feature no añade campos ni
endpoints.

### EpisodeProgressState / EstadoDeEscucha (dominio)

Valores de `EpisodeProgressState` existentes (`domain/podcasts/EpisodeProgressState.kt`):

| Valor | Condición |
|---|---|
| `NOT_STARTED` | `progress == null`, o `positionSec <= 0` y `completed == false` |
| `IN_PROGRESS` | `positionSec > 0` y `completed == false` |
| `COMPLETED` | `completed == true` (independiente de `positionSec` o duración) |

Derivación canónica: `progressState(positionSec = progress?.positionSec ?: 0L, completed = progress?.completed == true)`.

### EpisodeFilter (dominio, movido desde la ficha)

Enum puro de dominio, conservando los valores que entiende la API:

| Valor | `apiValue` | Etiqueta UI (definida en `EpisodeFilterChips`) | Predicado sobre `EpisodeProgressState` |
|---|---|---|---|
| `ALL` | `all` | «Todos» | siempre verdadero |
| `UNPLAYED` | `unplayed` | «Sin empezar» | `NOT_STARTED` |
| `IN_PROGRESS` | `in_progress` | «En progreso» | `IN_PROGRESS` |
| `COMPLETED` | `completed` | «Completados» | `COMPLETED` |

Reglas de transición al marcar/desmarcar (acciones existentes de la app, sin
cambios de contrato):
- Marcar como reproducido: `completed = true` → badge visible; pasa a
  `COMPLETED`.
- Marcar como pendiente: `completed = false` y posición 0 → badge oculto;
  pasa a `NOT_STARTED`.
- Progreso parcial: `positionSec > 0`, `completed = false` → sin badge; pasa
  a `IN_PROGRESS`.
- Completar reproducción: `completed = true` → badge visible; pasa a
  `COMPLETED`.

### PreferenciaDeFiltroPorDefecto (nueva, local)

Persistida en `InstancePrefs` (DataStore `tolocha_prefs`):

| Aspecto | Valor |
|---|---|
| Clave | `default_episode_filter` (`stringPreferencesKey`) |
| Valor guardado | `EpisodeFilter.name` (`ALL`, `UNPLAYED`, `IN_PROGRESS`, `COMPLETED`) |
| Valor por defecto | `EpisodeFilter.ALL` |
| Valores desconocidos/corruptos | fallback a `EpisodeFilter.ALL` sin error |
| Ámbito | local al dispositivo; una única preferencia compartida por Inicio y Suscripciones |
| Lectura | `Flow<EpisodeFilter>` en `InstancePrefs` |
| Escritura | `setDefaultEpisodeFilter(filter)` solo desde Configuración |

No se persiste el filtro manual de una visita: cambiar el filtro en Inicio,
Ficha o búsqueda de Suscripciones solo modifica el estado en memoria de esa
vista; al volver a acceder se lee de nuevo la preferencia.

### InsigniaDeReproducido (presentación)

Derivada de `EpisodeProgressState.COMPLETED`:

| Campo | Contrato |
|---|---|
| `Visible` | Se muestra cuando `PodcastEpisodeProgress.completed == true` |
| `Ausente` | No se muestra en `NOT_STARTED` ni `IN_PROGRESS`; `PodcastEpisodeProgress.completedAt` no decide la visibilidad |
| `Descripción accesible` | «Reproducido» |
| `Componente reutilizable` | `EpisodePlayedBadge` con tag `TolochaTestTags.EPISODE_PLAYED_BADGE` |
| `Superficies` | `EpisodeRow`, `EpisodeCard`, `PreviewEpisodeRow`, `QueueCard`, `QueueNowPlayingCard` |

### EventoDeCambioDeProgreso (nuevo, datos)

Permite que las listas visibles actualicen el badge y el filtro cuando una
reproducción termina, sin recargar manualmente:

| Aspecto | Valor |
|---|---|
| `Fuente` | `ProgressRepo.progressChanged: SharedFlow<Long>` en `data/repo/ProgressRepo.kt` |
| `Cuándo emite` | Tras un `report` exitoso con `completed != null` (completar reproducción o marcar/desmarcar reproducido); no emite en cada keepalive periódico |
| `Consumidor` | `EpisodeActionsViewModel.progressChanged` reenvía el id a las pantallas que ya observan progreso y a las nuevas suscripciones de detalle de lista/cola |
| `Alcance` | Solo notificación de lectura para refrescar estado; no cambia reproducción, cola ni contrato de red |

## Estados de UI afectados

### Inicio (`PodcastHomeUi`)

- `Content` conserva `home: PodcastHome` y añade el filtro activo y las
  listas visibles:
  - `filter: EpisodeFilter`
  - `continueListeningVisible = home.continueListening.filter { filter.matches(it) }`
  - `latestEpisodesVisible = home.latestEpisodes.filter { filter.matches(it) }`
- `subscriptions` y `queue` no se filtran.
- Cambio de filtro: actualiza en memoria, sin petición de red; no escribe la
  preferencia.
- Vacío filtrado: si `home` tiene episodios y ambas listas visibles quedan
  vacías, la UI muestra mensaje y acción «Ver todos» (`setFilter(ALL)`).

### Ficha del programa (`PodcastShowUi`)

- `filter` se inicializa con `prefs.defaultEpisodeFilter` en la primera
  apertura; los chips modifican `filter` y recargan con `filter.apiValue`
  (contrato server-side existente).
- El filtro manual no modifica la preferencia.
- Resultado vacío con filtro activo: mensaje y «Ver todos» → `ALL`.

### Búsqueda de episodios de Suscripciones (`SubscriptionSearchUi`)

- `filter: EpisodeFilter` inicializado desde `prefs.defaultEpisodeFilter`.
- `visibleResults = results.filter { filter.matches(it.episode) }` (o campo
  equivalente calculado en el ViewModel con el predicado de dominio).
- `results` y `hasMore` conservan la paginación existente; cambiar el filtro
  no lanza peticiones.
- Si `results` no está vacío y `visibleResults` sí: mensaje de vacío filtrado y
  «Ver todos» → `ALL`; se conserva `term`/`submittedTerm`.
- `onEpisodeProgressChanged` actualiza el progreso y recalcula la vista.

### Configuración (`SettingsUi`)

- `defaultEpisodeFilter: EpisodeFilter = EpisodeFilter.ALL`.
- Al cambiarlo: se actualiza `SettingsUi` y se persiste con
  `prefs.setDefaultEpisodeFilter`.

## Validaciones

- No se añaden validaciones de red ni de backend.
- `InstancePrefs` debe tolerar ausencia de clave y valores corruptos sin
  lanzar excepción.
- Un episodio sin `progress` nunca muestra badge y pertenece a `UNPLAYED` /
  `ALL`.
- El filtro debe aplicarse igual en lista y cuadrícula para el mismo episodio.
- El filtro nunca debe modificar cola, suscripciones, listas, progreso ni
  preferencia guardada.
