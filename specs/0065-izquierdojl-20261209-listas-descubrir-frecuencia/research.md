# Research: Listas de episodios y actividad de programas en Descubrir

Spec: [spec.md](spec.md) · Plan: [plan.md](plan.md)

No quedan dudas sin resolver. Las decisiones siguientes resuelven las dudas técnicas del plan.

## D1 — Contrato de listas: se consume el del servidor tal cual

- **Decisión**: la app usa `GET/POST /podcasts/lists`, `GET/PATCH/DELETE /podcasts/lists/{id}`, `POST /podcasts/lists/{id}/items`, `DELETE …/items/{episodeId}`, `PUT …/order` y `POST …/play`. Detalle en [contracts/api-listas.md](contracts/api-listas.md).
- **Razón**: el servicio ya lo implementa (verificado en `apps/api/src/routes/podcastLists.ts` y `openapi.ts`); no hay que tocar el backend (FR-014, SC-004).
- **Alternativas**: listas locales sincronizadas (rechazado: duplica lógica del servidor, contra el principio V).
- **Notas del contrato**: nombre 1–100 caracteres, descripción ≤ 500; `LIST_NAME_TAKEN` (409), `LISTS_LIMIT_REACHED`, `LIST_ITEMS_LIMIT_REACHED`, `LIST_CONFLICT` (409, revisión obsoleta al reordenar), `LIST_EMPTY` (400, reproducir lista vacía), `EPISODE_NOT_FOUND`, `QUEUE_LIMIT_REACHED`. Añadir un episodio ya presente devuelve 200 sin cambios (no duplica, FR-012).

## D2 — «Reproducir lista» usa la respuesta del servidor

- **Decisión**: `POST /podcasts/lists/{id}/play` devuelve la cola completa; se publica en `QueueRepo` y se empieza a reproducir el episodio `current`.
- **Razón**: el servidor inserta la lista al principio, pone el primer episodio no terminado como actual y conserva detrás el que sonaba y la cola anterior (clarificación 4). No hay que recomponer la cola en el cliente.
- **Alternativas**: encolar episodio a episodio con la API de cola (rechazado: N peticiones, estados intermedios y orden frágil).
- **Requisito de código**: `QueueRepo` necesita un método público que acepte un `PodcastQueue` ya calculado (hoy `publish` es privado).

## D3 — Navegación: «Listas» es un destino con hijos

- **Decisión**: nueva ruta `podcasts/lists` (destino de la barra) y `podcasts/lists/{listId}` (detalle). Las listas fijas abren las rutas existentes `podcasts/favorites` y `downloads`. «Listas» aparece seleccionada en la barra para cualquiera de ellas.
- **Razón**: reutiliza sin cambios las pantallas de favoritos y descargas (FR-004, FR-005), conserva el comportamiento de `downloads` fuera de las rutas de podcast (abre sin conexión, spec 0064) y no obliga a reescribir sus pruebas.
- **Alternativas**: pantalla única con pestañas Favoritos/Descargas/Mis listas (rechazado: duplica estado y rompe el acceso de `downloads` sin podcasts activos); mover favoritos a `podcasts/lists/favorites` (rechazado: renombra rutas ya enlazadas por atajos y ajustes).
- **Detalles**: `PODCAST_ROUTES` incluye `podcasts/lists` y `podcasts/lists/{listId}`; `routeAfterModeChange` ya expulsa de rutas de podcast al volver a radio. La selección de la barra se amplía en `TolochaNavGraph.kt` (patrón existente para `STATION_DETAIL` y `PODCAST_SHOW`).

## D4 — «Descargas» fuera del menú de hamburguesa (clarificación 2)

- **Decisión**: se elimina `showDownloads`/`onDownloads` del menú y la fila «Gestionar descargas» de `SettingsScreen`. El único acceso es la fila fija de «Listas» (FR-005). Los ajustes de retención de descargas permanecen en Configuración.
- **Razón**: único acceso de contenido, menú alineado con la constitución.
- **Riesgo**: hoy `showDownloads = podcastsEnabled || hasDownloads`; con el cambio, quien tenga descargas pero el servidor activo no ofrezca podcasts deja de tener acceso a ellas hasta que vuelva a haber podcasts. Se acepta porque las descargas son de episodios de podcast; se anota en [quickstart.md](quickstart.md). Si se quisiera evitar, bastaría volver a añadir el atajo en Configuración sin tocar el resto.

## D5 — Caché sin conexión (clarificación 3)

- **Decisión**: una sola tabla Room `podcast_lists_cache` con una fila por lista: resumen (`id, name, description, revision, episodeCount, position`) y `itemsJson` (episodios serializados con `kotlinx.serialization`, nulo si el detalle nunca se abrió). Se reemplaza de forma atómica tras cada `GET` correcto y se vacía en `CacheManager.clearAll()` al cambiar de servidor.
- **Razón**: patrón idéntico a `custom_stations_cache`; una tabla sin relaciones evita un esquema de dos tablas y su migración (V). `PodcastEpisode` ya es `@Serializable`.
- **Alternativas**: tabla de episodios aparte con claves foráneas (rechazado: sin segundo consumidor, YAGNI); DataStore con JSON completo (rechazado: la constitución reserva DataStore a ajustes).
- **Migración**: `MIGRATION_9_10` crea la tabla; test instrumentado de migración (principio III).
- **Escrituras sin conexión**: no se encolan (opción A): error de red con reintento.

## D6 — Orden al reordenar y conflicto

- **Decisión**: reordenar envía `baseRevision` + la lista completa de ids; ante `LIST_CONFLICT` se recarga la lista desde el servidor, se avisa y se descarta el orden local. El arrastre reutiliza el patrón de `SubscriptionDrag`.
- **Razón**: contrato del servidor (revisión optimista) y regla de conflicto de la spec (Edge Cases).
- **Alternativas**: reintentar automáticamente con la revisión nueva (rechazado: puede pisar el orden de otro dispositivo sin avisar).

## D7 — Datos de actividad en Descubrir

- **Decisión**: ampliar `PodcastSearchResult` con `latestEpisodeAt: Long?`, `episodeCount: Int?` y `estimatedFrequency: String?` (todos con valor por defecto nulo). La frecuencia se guarda como texto y se traduce con `PodcastActivityFormat`; un valor desconocido se trata como ausente.
- **Razón**: la convención de `PodcastDtos.kt` es tolerar ampliaciones del contrato; un `enum` con `@SerialName` rompería la deserialización con un valor nuevo. Los valores nulos por defecto mantienen compatibilidad con servidores antiguos (FR-020).
- **Fuente**: `GET /podcasts/search` y `GET /podcasts/top` devuelven el mismo objeto (verificado en `discovery.ts` y `openapi.ts`); sin pedidos adicionales (clarificación 5). La frecuencia puede ser nula si hay menos de dos fechas.
- **Alternativas**: `enum class` con `coerceInputValues` (rechazado: configuración global del `Json` que afecta a otros DTO).

## D8 — Redacción, antigüedad e inactividad

- **Decisión**: `PodcastActivityFormat` replica `podcastFormat.ts` de la web: etiquetas `~diario`, `~varias veces por semana`, `~semanal`, `~quincenal`, `~mensual`, `~trimestral`, `~esporádico`; antigüedad `hoy`, `ayer`, `hace N días/semanas/meses/años` con los mismos umbrales (7, 30 y 365 días); inactividad si el último episodio supera 365 días; fecha `dd MMM yyyy` en español. Recibe `now` por parámetro.
- **Razón**: paridad exacta con la web (FR-018, SC-006) y pureza para tests deterministas.
- **Alternativas**: `DateUtils.getRelativeTimeSpanString` (rechazado: redacción distinta de la web).

## D9 — Pantalla de arranque persistida

- **Decisión**: `PodcastStartScreen.FAVORITES` se renombra a `LISTS` (etiqueta «Listas», ruta `podcasts/lists`). `InstancePrefs` lee el valor guardado `"FAVORITES"` como `LISTS`.
- **Razón**: quien tenía «Favoritos» como arranque no debe caer en «Inicio» por sorpresa (SC-005).
- **Alternativas**: mantener `FAVORITES` y cambiar solo la etiqueta (rechazado: nombre interno engañoso).

## D10 — «Añadir a lista»

- **Decisión**: hoja modal única `AddToListSheet(episodeId)` abierta desde `EpisodeActionsSheet`, la ficha (`EpisodeSheet`) y el reproductor completo (`EpisodeFullPlayerSheet`). Consulta `GET /podcasts/lists?episodeId=` (el servidor devuelve `containsEpisode`), alterna con `POST items`/`DELETE items` y permite «Nueva lista» sin cerrar. El estado vive en `PodcastListsRepo`.
- **Razón**: misma API que usa `AddToListMenu` en la web (verificado).
- **Alternativas**: submenú dentro de `EpisodeActionsSheet` (rechazado: ya es una hoja; el anidado empeora la accesibilidad con letra grande).
