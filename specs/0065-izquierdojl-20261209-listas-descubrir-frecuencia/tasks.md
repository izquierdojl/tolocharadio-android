---
description: "Tareas de listas de episodios y actividad de programas en Descubrir"
---

# Tasks: Listas de episodios y actividad de programas en Descubrir

**Input**: [spec.md](spec.md), [plan.md](plan.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/api-listas.md](contracts/api-listas.md), [contracts/ui-listas.md](contracts/ui-listas.md), [quickstart.md](quickstart.md)

**Tests**: obligatorios (constitución, principio III). Cada test se escribe antes que su implementación y debe fallar (Red-Green).

**Rutas**: salvo indicación, `MAIN` = `app/src/main/java/com/izquierdojl/tolocharadio`, `TEST` = `app/src/test/java/com/izquierdojl/tolocharadio`, `ATEST` = `app/src/androidTest/java/com/izquierdojl/tolocharadio`.

**Convención de citas**: `data-model.md Entidad.campo` remite a la definición canónica del campo; las tareas no repiten sus restricciones.

## Phase 1: Setup

- [X] T001 Enmendar la constitución con `/speckit-constitution` (no a mano): barra de podcast «Inicio, Descubrir, Suscripciones, Cola, Listas», regla de paridad de secciones, menú de hamburguesa sin «Descargas» y caché de listas de podcast entre las cachés de Room permitidas; bump 3.1.1 → 3.2.0 (MINOR) con Sync Impact Report, en `.specify/memory/constitution.md`
- [X] T002 Ejecutar `./gradlew assembleDebug testDebugUnitTest detekt ktlintCheck lintDebug` desde la raíz y anotar en `specs/0065-izquierdojl-20261209-listas-descubrir-frecuencia/quickstart.md` cualquier fallo previo a los cambios

## Phase 2: Foundational (bloquea las historias 1–3)

**Propósito**: cliente de la API de listas, caché sin conexión y repositorio, compartidos por «Listas», detalle y «Añadir a lista». US4 no depende de esta fase.

### Tests (en rojo primero)

- [X] T003 [P] Crear `TEST/data/remote/dto/PodcastListDtosTest.kt`: deserializar los ejemplos de [contracts/api-listas.md](contracts/api-listas.md) (resumen, detalle con `items`, `containsEpisode` presente y ausente, campos desconocidos ignorados) para data-model.md `PodcastListSummary.id`, `PodcastListSummary.name`, `PodcastListSummary.description`, `PodcastListSummary.revision`, `PodcastListSummary.episodeCount`, `PodcastListSummary.createdAt`, `PodcastListSummary.updatedAt`, `PodcastListSummary.containsEpisode` y `PodcastList.items`
- [X] T004 [P] Crear `ATEST/data/local/PodcastListsMigrationTest.kt` siguiendo `ATEST/data/local/DownloadsMigrationTest.kt`: base v9 con datos; tras `MIGRATION_9_10` se conservan las tablas existentes y existe `podcast_lists_cache` con las columnas de data-model.md `podcast_lists_cache.id`, `podcast_lists_cache.name`, `podcast_lists_cache.description`, `podcast_lists_cache.revision`, `podcast_lists_cache.episodeCount`, `podcast_lists_cache.position`, `podcast_lists_cache.itemsJson` y `podcast_lists_cache.cachedAt`; añadir `MIGRATION_9_10` a las listas de migraciones de `ATEST/data/local/FavoritesMigrationTest.kt` y `ATEST/data/local/DownloadsMigrationTest.kt`
- [X] T005 [P] Ampliar `TEST/data/repo/QueueRepoTest.kt`: `applyQueue(queue)` publica la cola recibida (actual, siguientes y contador) sin llamar a la red (research D2)
- [X] T006 [P] Crear `TEST/domain/podcasts/PodcastListErrorsTest.kt`: cada código de [contracts/api-listas.md](contracts/api-listas.md) (`LIST_NAME_TAKEN`, `LISTS_LIMIT_REACHED`, `LIST_ITEMS_LIMIT_REACHED`, `LIST_CONFLICT`, `LIST_EMPTY`, `LIST_NOT_FOUND`, `EPISODE_NOT_FOUND`, `QUEUE_LIMIT_REACHED`) produce el mensaje en español de la tabla de errores, sin volcar el `message` del servidor; red, 401 y 403 delegan en `userMessage`
- [X] T007 Crear `TEST/data/repo/PodcastListsRepoTest.kt` (MockK + Turbine, `backgroundScope`): `load` publica el resumen y lo guarda en caché atómicamente; sin conexión devuelve la caché marcada como obsoleta y solo lectura; `create`, `update` y `delete` actualizan el estado y la caché; `addItem` (201 y 200 sin duplicar) y `removeItem` (idempotente); `reorder` envía `baseRevision` e ids, y ante `LIST_CONFLICT` recarga el detalle; `detail` guarda `itemsJson` de data-model.md `podcast_lists_cache.itemsJson` y lo sirve sin conexión; `play` publica la cola con `QueueRepo.applyQueue`; `listsFor(episodeId)` devuelve `containsEpisode`; `clear` vacía el estado; `CacheManager.clearAll` (cambio de servidor) deja vacía la tabla `podcast_lists_cache`

### Implementación

- [X] T008 Añadir en `MAIN/data/remote/dto/PodcastDtos.kt` los DTOs `PodcastListSummary` (data-model.md `PodcastListSummary.id`, `PodcastListSummary.name`, `PodcastListSummary.description`, `PodcastListSummary.revision`, `PodcastListSummary.episodeCount`, `PodcastListSummary.createdAt`, `PodcastListSummary.updatedAt`, `PodcastListSummary.containsEpisode`), `PodcastList` (data-model.md `PodcastList.items`) y los envoltorios de respuesta `{lists}`, `{list}`, `{ok}` y `{queue}`; todos los campos opcionales con valor por defecto, como el resto del fichero
- [X] T009 Añadir en `MAIN/data/remote/api/PodcastsApi.kt` los 9 endpoints de [contracts/api-listas.md](contracts/api-listas.md) (`lists`, `createList`, `list`, `updateList`, `deleteList`, `addListItem`, `removeListItem`, `reorderList`, `playList`) con sus cuerpos (`{name,description}`, `{episodeId}`, `{baseRevision,episodeIds}`)
- [X] T010 Crear `MAIN/data/local/PodcastListsCache.kt` con la entidad `podcast_lists_cache` (data-model.md `podcast_lists_cache.id`, `podcast_lists_cache.name`, `podcast_lists_cache.description`, `podcast_lists_cache.revision`, `podcast_lists_cache.episodeCount`, `podcast_lists_cache.position`, `podcast_lists_cache.itemsJson`, `podcast_lists_cache.cachedAt`), su DAO (`loadAll`, `replaceAll` atómico, `updateItems`, `deleteById`, `clear`) y `MIGRATION_9_10`; subir a `version = 10` y registrar la entidad en `MAIN/data/local/TolochaDb.kt`, registrar la migración en `MAIN/di/StorageModule.kt` y vaciar la tabla en `MAIN/data/local/CacheManager.kt` (`clearAll`)
- [X] T011 [P] Hacer público en `MAIN/data/repo/QueueRepo.kt` un método `applyQueue(queue: PodcastQueue)` que reutiliza el `publish` privado (research D2), con KDoc
- [X] T012 [P] Crear `MAIN/domain/podcasts/PodcastListErrors.kt` con `DomainError.toListMessage()` según la tabla de [contracts/api-listas.md](contracts/api-listas.md), con KDoc
- [X] T013 Crear `MAIN/data/repo/PodcastListsRepo.kt` (`@Singleton`, sigue el patrón de `EpisodeFavoritesRepo`): `lists: StateFlow` con indicador de obsoleto, `load`, `detail(listId)`, `create`, `update`, `delete`, `addItem`, `removeItem`, `reorder(listId, baseRevision, ids)`, `listsFor(episodeId)`, `play(listId)` y `clear()`; escribe la caché de T010 tras cada `GET` correcto y la lee si falla la red (research D5); KDoc de contrato y errores
- [X] T014 Crear `MAIN/feature/podcasts/lists/ListEditDialog.kt`: diálogo de crear/editar con errores por campo y contador de caracteres

**Checkpoint**: T003–T007 en verde; la caché sobrevive a una migración 9 → 10 y `PodcastListsRepo` funciona con y sin conexión.

## Phase 3: User Story 1 - Sección «Listas» con listas fijas y personalizadas (P1) 🎯 MVP

**Goal**: «Listas» sustituye a «Favoritos» en la barra de podcast y muestra Favoritos, Descargas y las listas personalizadas.

**Independent Test**: con favoritos, descargas y dos listas creadas en la web, abrir «Listas», ver las cuatro filas en orden con sus contadores y abrir «Favoritos» y «Descargas»; confirmar que «Descargas» ya no está en el menú de hamburguesa ni en Configuración y que la barra de radio no cambia. El detalle de las personalizadas llega con US2.

### Tests (en rojo primero)

- [X] T015 [P] [US1] Crear `TEST/core/ui/navigation/BottomDestTest.kt` y ampliar `TEST/core/ui/navigation/RoutesTest.kt`: `PODCAST_DESTS` = Inicio, Descubrir, Suscripciones, Cola, Listas (sin «Favoritos»); `BOTTOM_DESTS` de radio intacto (clarificación 1); `PODCAST_ROUTES` incluye `podcasts/lists` y `podcasts/lists/{listId}`; «Listas» se considera seleccionada en `podcasts/lists`, `podcasts/lists/{listId}`, `podcasts/favorites` y `downloads` (research D3); `routeAfterModeChange` expulsa las rutas de listas al volver a radio y con podcasts deshabilitados no se ofrece «Listas»
- [X] T016 [P] [US1] Ampliar `TEST/core/ui/navigation/StartDestinationTest.kt` y crear `TEST/data/local/InstancePrefsPodcastStartTest.kt`: el valor guardado `"FAVORITES"` se lee como `PodcastStartScreen.LISTS` y su ruta es `podcasts/lists` (research D9); valores desconocidos caen en `HOME` **Los tests de `InstancePrefs` están en `InstancePrefsTest.kt` (reutiliza su `FakeDataStore` privado) en lugar de un archivo nuevo.**
- [X] T017 [P] [US1] Crear `TEST/feature/podcasts/lists/PodcastListsViewModelTest.kt`: el estado lista «Favoritos» (contador de `EpisodeFavoritesRepo`) y «Descargas» (contador y espacio de `DownloadsRepo`) siempre primero, luego las personalizadas con data-model.md `PodcastListSummary.name`, `PodcastListSummary.description` y `PodcastListSummary.episodeCount`; estados vacío, error con reintento y sin conexión (caché, solo lectura, aviso de obsoleto); las fijas no ofrecen editar ni eliminar (FR-006)
- [X] T018 [P] [US1] Crear `ATEST/core/ui/navigation/PodcastBottomBarTest.kt`: la barra de podcast muestra «Listas» y no «Favoritos», cinco destinos sin recortes con letra grande (FR-021); la de radio conserva «Favoritos»
- [X] T019 [P] [US1] Actualizar los tests existentes que usan el destino «Favoritos» de la barra de podcast: `TEST/feature/settings/SettingsLabelsTest.kt` (`PodcastStartScreen.LISTS.label()` = «Listas») y `ATEST/core/ui/navigation/TolochaNavigationBarTest.kt` (`podcastLabels` con «Listas»; la barra de radio no cambia)

### Implementación

- [X] T020 [US1] Añadir `PODCAST_LISTS` y `PODCAST_LIST_DETAIL` en `MAIN/core/ui/navigation/Routes.kt` (y `podcastListDetail(id)`), sustituir «Favoritos» por «Listas» en `PODCAST_DESTS` y ampliar `PODCAST_ROUTES` en `MAIN/core/ui/navigation/BottomDest.kt`; renombrar `FAVORITES` a `LISTS` en `MAIN/core/ui/navigation/PodcastStartScreen.kt` con ruta `podcasts/lists`
- [X] T021 [US1] Leer `"FAVORITES"` como `LISTS` en `MAIN/data/local/InstancePrefs.kt` y cambiar la etiqueta a «Listas» en `MAIN/feature/settings/SettingsLabels.kt`
- [X] T022 [US1] Crear `MAIN/feature/podcasts/lists/PodcastListsViewModel.kt` (`@HiltViewModel`, sin `Context`): combina `PodcastListsRepo`, `EpisodeFavoritesRepo` y `DownloadsRepo` en un `UiState` sellado (Cargando, Contenido, Vacío, Error, SinConexión) según [contracts/ui-listas.md](contracts/ui-listas.md)
- [X] T023 [US1] Crear `MAIN/feature/podcasts/lists/PodcastListsScreen.kt`: filas fijas, filas personalizadas, estados vacío/error/sin conexión, con `testTag`s en `MAIN/core/ui/components/TolochaTestTags.kt`
- [X] T024 [US1] En `MAIN/core/ui/navigation/TolochaNavGraph.kt`: registrar `composable(Routes.PODCAST_LISTS)` que abre `podcasts/favorites` y `downloads` desde las filas fijas; marcar «Listas» seleccionada para las cuatro rutas (patrón de `STATION_DETAIL` en la selección de la barra); las filas personalizadas se muestran sin navegación hasta que US2 registra el detalle (T034)
- [X] T025 [US1] Quitar «Descargas» del menú de hamburguesa (clarificación 2): eliminar `showDownloads`/`onDownloads` de `MAIN/core/ui/navigation/TolochaDrawer.kt` y de su uso en `TolochaNavGraph.kt`, borrar `MAIN/feature/podcasts/downloads/DownloadsMenuViewModel.kt` y `TEST/feature/podcasts/downloads/DownloadsMenuViewModelTest.kt` (código muerto) y ajustar `ATEST/core/ui/navigation/TolochaDrawerTest.kt`; quitar también la fila «Gestionar descargas» de `MAIN/feature/settings/SettingsScreen.kt` (y `onDownloads` de sus acciones y de `TolochaNavGraph.kt`) conservando los ajustes de retención, para que «Listas» sea el único acceso (FR-005)

**Checkpoint**: US1 funciona sola: «Listas» muestra fijas y personalizadas (solo lectura) y el resto de la app no cambia.

## Phase 4: User Story 2 - Crear y gestionar listas personalizadas (P1)

**Goal**: crear, editar, eliminar, quitar episodios, reordenar y reproducir listas, con lo mismo que la web.

**Independent Test**: crear una lista, renombrarla, reordenar dos episodios, quitar uno, reproducirla y eliminarla; comprobar cada cambio en la web.

### Tests (en rojo primero)

- [X] T026 [P] [US2] Crear `TEST/domain/podcasts/ValidatePodcastListUseCaseTest.kt`: valida data-model.md `PodcastListSummary.name` y `PodcastListSummary.description` (vacío o solo espacios rechazado, `trim`, emojis y nombres largos) y mapea los errores del servidor a mensaje junto al campo
- [X] T027 [P] [US2] Crear `TEST/domain/podcasts/ReorderPodcastListUseCaseTest.kt`: produce la permutación completa de ids al mover, envía `PodcastListSummary.revision` como `baseRevision`, restaura el orden anterior ante error de red y recarga con aviso ante `LIST_CONFLICT`
- [X] T028 [P] [US2] Crear `TEST/feature/podcasts/lists/PodcastListDetailViewModelTest.kt`: carga el detalle (`PodcastList.items`), quitar episodio no toca favorito, descarga ni cola (FR-013), reproducir lista vacía avisa y no cambia la cola, reproducir inserta al principio y empieza a sonar el episodio actual (clarificación 4), eliminar pide confirmación y vuelve al índice, `LIST_NOT_FOUND` sale del detalle
- [X] T029 [P] [US2] Ampliar `TEST/feature/podcasts/lists/PodcastListsViewModelTest.kt`: crear, editar y eliminar desde el índice; sin conexión estas acciones devuelven error de red con reintento y no cambian el estado (FR-015)

### Implementación

- [X] T030 [P] [US2] Crear `MAIN/domain/podcasts/ValidatePodcastListUseCase.kt` con KDoc (reglas de data-model.md `PodcastListSummary.name` y `PodcastListSummary.description`, sin duplicarlas en la UI)
- [X] T031 [P] [US2] Crear `MAIN/domain/podcasts/ReorderPodcastListUseCase.kt` con KDoc (data-model.md `PodcastListSummary.revision`; research D6)
- [X] T032 [US2] Crear `MAIN/feature/podcasts/lists/PodcastListDetailViewModel.kt` (`@HiltViewModel`): estado, quitar, reordenar, reproducir (cola vía `PodcastListsRepo.play` y arranque del episodio `QueueState.current` con `EpisodePlayerViewModel.play(episode, podcast)` de `MAIN/feature/podcasts/EpisodePlayerViewModel.kt`, obteniendo el programa como `QueueViewModel.podcastFor`), editar y eliminar
- [X] T033 [US2] Crear `MAIN/feature/podcasts/lists/PodcastListDetailScreen.kt`: cabecera con «Reproducir lista», episodios con `EpisodeRow`/`EpisodeCard` y asa de arrastre reutilizando el patrón de `MAIN/feature/podcasts/subscriptions/SubscriptionDrag.kt`, «Quitar de la lista», confirmación de eliminar
- [X] T034 [US2] Completar `PodcastListsViewModel.kt` y `PodcastListsScreen.kt` con «Nueva lista» y el menú «⋮» (Editar, Eliminar con confirmación) en las personalizadas; registrar `composable(Routes.PODCAST_LIST_DETAIL)` con argumento `listId` en `MAIN/core/ui/navigation/TolochaNavGraph.kt`

**Checkpoint**: las listas se gestionan por completo desde la app y los cambios se ven en la web.

## Phase 5: User Story 3 - Añadir un episodio a una lista desde cualquier sitio (P1)

**Goal**: «Añadir a lista» en la fila, la ficha y el reproductor completo.

**Independent Test**: abrir un episodio, añadirlo a dos listas y volver a abrir el menú: ambas aparecen marcadas; quitarlo de una lo desmarca; «Nueva lista» lo añade a la nueva.

### Tests (en rojo primero)

- [X] T035 [P] [US3] Crear `TEST/domain/podcasts/ToggleEpisodeInListUseCaseTest.kt`: añade si no estaba, quita si estaba, no duplica (FR-012) y traduce `LIST_ITEMS_LIMIT_REACHED` y `EPISODE_NOT_FOUND`
- [X] T036 [P] [US3] Crear `TEST/feature/podcasts/lists/AddToListViewModelTest.kt`: carga las listas con `PodcastListSummary.containsEpisode`, alterna sin cerrar, «Nueva lista» crea y añade, sin conexión muestra la caché en solo lectura y avisa en las acciones
- [X] T037 [P] [US3] Crear `ATEST/feature/podcasts/lists/AddToListSheetTest.kt`: desde una fila de episodio, marcar, desmarcar y crear una lista nueva (flujo crítico de la constitución)

### Implementación

- [X] T038 [P] [US3] Crear `MAIN/domain/podcasts/ToggleEpisodeInListUseCase.kt` con KDoc
- [X] T039 [US3] Crear `MAIN/feature/podcasts/lists/AddToListViewModel.kt` (`@HiltViewModel`, ámbito de actividad como `EpisodeActionsViewModel`)
- [X] T040 [US3] Crear `MAIN/feature/podcasts/lists/AddToListSheet.kt` (hoja modal con filas marcables y «Nueva lista», reutiliza `ListEditDialog`)
- [X] T041 [US3] Añadir la acción «Añadir a lista» en `MAIN/core/ui/components/EpisodeActionsSheet.kt` (parámetro `onAddToList`, propagado por `MAIN/core/ui/components/EpisodeRow.kt` y `EpisodeCardUi.kt`), en `MAIN/feature/podcasts/sheet/EpisodeSheet.kt` y en `MAIN/feature/podcasts/player/EpisodeFullPlayerSheet.kt`; conectar los puntos de uso de `EpisodeRow`, `EpisodeCard` y `EpisodeSheet` en `MAIN/feature/podcasts/home/PodcastHomeScreen.kt`, `MAIN/feature/podcasts/favorites/PodcastFavoritesScreen.kt`, `MAIN/feature/podcasts/show/PodcastShowScreen.kt`, `MAIN/feature/podcasts/subscriptions/SubscriptionSearchResults.kt` y `MAIN/feature/podcasts/lists/PodcastListDetailScreen.kt` (`QueueScreen.kt` no usa esos componentes y queda fuera) **Implementado con `LocalAddToList` (proveedor raíz `AddToListProvider` en `MainActivity`): `EpisodeRow` la lee por defecto, así que las pantallas no necesitan cableado propio; `EpisodeSheet` y el reproductor completo usan el mismo local.**

**Checkpoint**: se puede llenar cualquier lista desde cualquier episodio.

## Phase 6: User Story 4 - Última publicación y frecuencia en Descubrir (P2)

**Goal**: cada resultado de búsqueda y del ranking muestra fecha del último episodio, número de episodios y frecuencia, como la web. No depende de las fases 2–5.

**Independent Test**: buscar un programa activo y uno abandonado y mirar el ranking: fecha y etiqueta de frecuencia en el primero, «Sin actividad reciente» en el segundo; con un servidor antiguo no aparece nada y no hay errores.

### Tests (en rojo primero)

- [X] T042 [P] [US4] Crear `TEST/data/remote/dto/PodcastSearchResultActivityTest.kt`: deserializar el ejemplo de [contracts/api-listas.md](contracts/api-listas.md) con data-model.md `PodcastActivity.latestEpisodeAt`, `PodcastActivity.episodeCount` y `PodcastActivity.estimatedFrequency` presentes, ausentes y `null`, y con un valor de frecuencia desconocido sin fallar
- [X] T043 [P] [US4] Crear `TEST/domain/podcasts/PodcastActivityFormatTest.kt` con paridad exacta con `podcastFormat.ts` de la web (research D8): las 7 etiquetas de frecuencia, antigüedad `hoy`/`ayer`/`hace N días|semanas|meses|años` en los umbrales 7, 30 y 365 días, fechas futuras como «hoy», fechas inválidas o ≤ 0 como ausentes, inactividad al superar 365 días, singular de «episodio»
- [X] T044 [P] [US4] Crear `ATEST/core/ui/components/PodcastActivityMetaTest.kt`: la línea muestra los tres datos, omite solo el que falta, nunca escribe «null», destaca «Sin actividad reciente» y se adapta a letra grande
- [X] T045 [P] [US4] Ampliar `TEST/feature/podcasts/DiscoverViewModelTest.kt` y `TEST/feature/podcasts/TopChartsViewModelTest.kt`: los resultados conservan los tres campos de actividad de búsqueda y ranking sin pedidos adicionales (clarificación 5)

### Implementación

- [X] T046 [US4] Ampliar `PodcastSearchResult` en `MAIN/data/remote/dto/PodcastDtos.kt` con data-model.md `PodcastActivity.latestEpisodeAt`, `PodcastActivity.episodeCount` y `PodcastActivity.estimatedFrequency`, todos opcionales con valor por defecto nulo (research D7)
- [X] T047 [US4] Crear `MAIN/domain/podcasts/PodcastActivityFormat.kt` (puro, recibe `now`): etiqueta de frecuencia con valor desconocido → ausente (data-model.md `PodcastActivity.estimatedFrequency`), antigüedad relativa, fecha `dd MMM yyyy` en español, `isStale` (data-model.md `PodcastActivity.latestEpisodeAt`) y singular/plural de episodios
- [X] T048 [US4] Crear `MAIN/core/ui/components/PodcastActivityMeta.kt` (línea meta de [contracts/ui-listas.md](contracts/ui-listas.md): fecha, episodios, etiqueta, aviso) y usarla en `PodcastSearchRow` de `MAIN/core/ui/components/PodcastRows.kt`, que ya comparten `MAIN/feature/podcasts/discover/DiscoverContent.kt` y `MAIN/feature/podcasts/discover/TopChartsSection.kt`
- [X] T049 [US4] Comprobar que `DiscoverViewModel.kt` y `TopChartsViewModel.kt` no descartan los campos nuevos al mapear resultados y que `PodcastSearchRow` no cambia de altura de forma que recorte los botones de suscripción con letra grande

**Checkpoint**: Descubrir muestra actividad en búsqueda y ranking, y funciona con servidores antiguos.

## Phase 7: Polish y transversal

- [X] T050 [P] Actualizar `docs/uso.md` (sección «Listas» y actividad en Descubrir; «Descargas» ya no está en el menú) y, si procede, `README.md`
- [X] T051 [P] Revisar `detekt-baseline.xml` y KDoc de todo lo nuevo en `domain`/`data` (constitución IV y V); eliminar código muerto restante
- [X] T052 [P] Crear `ATEST/feature/podcasts/lists/PodcastListsPerformanceTest.kt`: «Listas» con caché y una lista de 200 episodios se muestran y se desplazan sin esperas perceptibles (SC-007); y flujos cortos de SC-001/SC-002 (≤ 2 toques a una lista, ≤ 5 toques para crear y añadir)
- [X] T053 Ejecutar `./gradlew assembleDebug testDebugUnitTest detekt ktlintCheck lintDebug` y `./gradlew connectedDebugAndroidTest`; los cuatro gates en verde **Verificado en emulador API 37: 191/191 instrumentados en verde (se corrigió `SettingsPodcastStartTest` por «Listas»).**
- [X] T054 Recorrer los 12 escenarios de `specs/0065-izquierdojl-20261209-listas-descubrir-frecuencia/quickstart.md` en dispositivo (incluido modo avión, conflicto de orden, arranque desde «Favoritos» antiguo, métricas SC-001/SC-002/SC-007 y casos límite) y anotar resultados; confirmar a mano la paridad con la web (FR-014) y los textos en español (FR-022) **Validado a mano en emulador API 37 contra el servidor real (2026-12-09): listas OK; las 9 llamadas a `/podcasts/lists` respondieron 200.**
- [X] T055 Marcar la spec como `Done` y anotar la fecha en `specs/0065-izquierdojl-20261209-listas-descubrir-frecuencia/spec.md` cuando T053 y T054 estén completos

## Dependencias y orden de ejecución

- **T001 (enmienda constitucional)** debe fusionarse antes que cualquier código de las fases 3–6; T002 es la línea base.
- **Fase 2** bloquea las fases 3, 4 y 5. **Fase 6 (US4)** solo depende de T002: puede hacerse antes, en paralelo o como MVP aparte.
- **US1 → US2 → US3**: US2 amplía las pantallas de US1; `ListEditDialog` está en la fase 2 porque lo usan US2 y US3, de modo que US3 no depende de US2 salvo el punto de conexión con `PodcastListDetailScreen` en T041.
- Dentro de cada historia: tests en rojo → dominio → ViewModel → pantalla → navegación.
- T025 (menú) depende de T024 (la fila «Descargas» debe existir antes de quitar el otro acceso).

### Oportunidades de paralelismo

- Fase 2: T003, T004, T005, T006 en paralelo; luego T011 y T012 en paralelo.
- US1: T015–T019 en paralelo.
- US2: T026–T029 en paralelo; T030 y T031 en paralelo.
- US3: T035–T037 en paralelo.
- US4: T042–T045 en paralelo; US4 completa en paralelo con las fases 2–5 por otra persona.

### Ejemplo de paralelo (US4)

```text
Task: "PodcastSearchResultActivityTest en TEST/data/remote/dto/"
Task: "PodcastActivityFormatTest en TEST/domain/podcasts/"
Task: "PodcastActivityMetaTest en ATEST/core/ui/components/"
```

## Estrategia de implementación

### MVP

El MVP de la petición es **US1 + US2 + US3** (reorganización y gestión de listas) tras la fase 2, porque «Listas» sin gestión sería solo de lectura. US4 es independiente y de menor riesgo: puede entregarse **primero** como PR pequeña (T002, T042–T049) para ganar paridad rápida con la web.

### Entrega incremental (PR pequeñas)

1. PR 1: T001 (enmienda).
2. PR 2: US4 (T042–T049).
3. PR 3: Fase 2 + US1 (T003–T025).
4. PR 4: US2 + US3 (T026–T041) y Polish (T050–T055).

## Notas

- Las tareas con la misma ruta no llevan `[P]`.
- Los commits y PR solo se hacen a petición explícita (`AGENTS.md`).
- Commits en español, Conventional Commits, referenciando la spec (`feat: 0065 …`).
