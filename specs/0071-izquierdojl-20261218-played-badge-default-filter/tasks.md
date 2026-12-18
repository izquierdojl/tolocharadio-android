# Tasks: Insignia de episodios reproducidos y filtro por defecto en Inicio y Suscripciones

**Input**: Design documents from `/specs/0071-izquierdojl-20261218-played-badge-default-filter/`

**Prerequisites**: `plan.md` (required), `spec.md` (required), `research.md`, `data-model.md`, `contracts/ui-contracts.md`, `quickstart.md`

**Tests**: Incluidas y obligatorias (constitución III: tests obligatorios para `domain`/`data`/`ViewModel`; Compose UI para componentes y flujos críticos de esta feature; regla Red-Green).

**Organization**: Tareas agrupadas por historia de usuario (US1–US3) para implementación y prueba independientes por incremento. Las citas a `data-model.md → Entidad.campo` identifican campos/restricciones canónicos.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: puede ejecutarse en paralelo (archivos distintos, sin dependencias pendientes)
- **[Story]**: historia de usuario asociada (US1–US3); Setup/Foundational/Polish no llevan etiqueta
- Incluir rutas de archivo exactas en cada descripción

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Etiquetas estables compartidas por los tests de UI de badge, filtros y preferencia.

- [X] T001 [P] Añadir a `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/components/TolochaTestTags.kt` las constantes `EPISODE_PLAYED_BADGE`, `EPISODE_FILTER_CHIPS`, `EPISODE_FILTER_EMPTY` y `DEFAULT_EPISODE_FILTER` (contrato `contracts/ui-contracts.md` §1–§3; sin dependencias nuevas).

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Base compartida de dominio (`EpisodeFilter` y clasificación de estados), preferencia local en `InstancePrefs` y componente de filtro reutilizable. La consume US2 y la preferencia también US3.

**⚠️ CRITICAL**: US2 y US3 no pueden completarse sin esta fase; US1 usa la clasificación de estados para el badge.

### Tests for Foundational

> **NOTE**: Escribir primero los tests y comprobar que fallan (Red-Green).

- [X] T002 [P] Crear `app/src/test/java/com/izquierdojl/tolocharadio/domain/podcasts/EpisodeFilterTest.kt` con tests JUnit 4 Red-Green de clasificación y filtrado: `EpisodeProgressState.NOT_STARTED/IN_PROGRESS/COMPLETED` y `EpisodeFilter.matches` para `ALL`, `UNPLAYED`, `IN_PROGRESS`, `COMPLETED`; cubrir `PodcastEpisode.progress` nulo, `PodcastEpisodeProgress.positionSec` cero con `PodcastEpisodeProgress.completed` falso, posición parcial y `PodcastEpisodeProgress.completed` verdadero con posición cero (`completed` manda), y comprobar que `EpisodeFilter.apiValue` conserva `all/unplayed/in_progress/completed` (`data-model.md → EpisodeProgressState.NOT_STARTED/IN_PROGRESS/COMPLETED`, `EpisodeFilter.ALL/UNPLAYED/IN_PROGRESS/COMPLETED`, `EpisodeFilter.apiValue`, `PodcastEpisode.progress`, `PodcastEpisodeProgress.positionSec`, `PodcastEpisodeProgress.completed`).
- [X] T003 [P] Extender `app/src/test/java/com/izquierdojl/tolocharadio/data/local/InstancePrefsTest.kt` con tests Red-Green de `defaultEpisodeFilter`: valor por defecto `ALL` sin clave, round-trip con `setDefaultEpisodeFilter`, values de los cuatro estados y fallback a `ALL` ante valor desconocido/corrupto (`data-model.md → PreferenciaDeFiltroPorDefecto.Clave` (`default_episode_filter`), `.Valor guardado`, `.Valor por defecto`, `.Valores desconocidos/corruptos`, `.Ámbito`, `.Lectura`, `.Escritura`).
- [X] T004 [P] Crear `app/src/androidTest/java/com/izquierdojl/tolocharadio/core/ui/components/EpisodeFilterChipsTest.kt` con tests Compose Red-Green del componente de filtro compartido: opciones en orden `Todos`, `Sin empezar`, `En progreso`, `Completados`, callback único al seleccionar, estado seleccionado anunciado y `EpisodeFilterEmptyState` con texto «No hay episodios para este filtro» y acción «Ver todos» (contrato `contracts/ui-contracts.md` §2; `data-model.md → EpisodeFilter.ALL/UNPLAYED/IN_PROGRESS/COMPLETED`).

### Implementation for Foundational

- [X] T005 Crear `app/src/main/java/com/izquierdojl/tolocharadio/domain/podcasts/EpisodeFilter.kt` con el enum `EpisodeFilter` movido desde `PodcastShowViewModel.kt` (conservando `apiValue`) y el predicado de dominio `matches` basado en `EpisodeProgressState`/`progressState`; actualizar imports en `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/show/PodcastShowViewModel.kt`, `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/show/PodcastShowScreen.kt` y `app/src/test/java/com/izquierdojl/tolocharadio/feature/podcasts/HomeShowViewModelTest.kt` hasta poner T002 en verde (`data-model.md → EpisodeFilter.apiValue/matches`, `EpisodeProgressState.NOT_STARTED/IN_PROGRESS/COMPLETED`, `PodcastEpisode.progress`, `PodcastEpisodeProgress.positionSec`, `PodcastEpisodeProgress.completed`).
- [X] T006 Implementar en `app/src/main/java/com/izquierdojl/tolocharadio/data/local/InstancePrefs.kt` la clave `default_episode_filter`, `defaultEpisodeFilter: Flow<EpisodeFilter>` con lectura tolerante y `setDefaultEpisodeFilter(filter)` con KDoc, según `data-model.md → PreferenciaDeFiltroPorDefecto.Clave/Valor guardado/Valor por defecto/Valores desconocidos/corruptos/Ámbito/Lectura/Escritura`, hasta poner T003 en verde.
- [X] T007 Crear `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/components/EpisodeFilterChips.kt` con el control reutilizable de cuatro opciones (`EpisodeFilterChips`), las etiquetas compartidas de `EpisodeFilter` y `EpisodeFilterEmptyState(onShowAll)` con los tags `EPISODE_FILTER_CHIPS`/`EPISODE_FILTER_EMPTY` y accesibilidad de selección (`contracts/ui-contracts.md` §2; `data-model.md → EpisodeFilter.ALL/UNPLAYED/IN_PROGRESS/COMPLETED`) hasta poner T004 en verde.
- [X] T008 Ejecutar `./gradlew testDebugUnitTest --tests "*EpisodeFilterTest" --tests "*InstancePrefsTest"` y, si hay dispositivo/emulador, `./gradlew connectedDebugAndroidTest --tests "*EpisodeFilterChipsTest"` para dejar la base en verde (`app/src/test/java/com/izquierdojl/tolocharadio/domain/podcasts/EpisodeFilterTest.kt`, `app/src/test/java/com/izquierdojl/tolocharadio/data/local/InstancePrefsTest.kt`, `app/src/androidTest/java/com/izquierdojl/tolocharadio/core/ui/components/EpisodeFilterChipsTest.kt`).

**Checkpoint**: dominio, preferencia y control de filtro listos; US1/US2/US3 pueden empezar.

---

## Phase 3: User Story 1 - Ver de un vistazo qué episodios están reproducidos (Priority: P1) 🎯 MVP

**Goal**: Todo episodio reproducido/completado muestra una insignia de check visible y accesible en filas, tarjetas, previsualización y cola, sin depender del texto de metadatos y actualizándose al cambiar el estado, incluido el fin natural de la reproducción.

**Independent Test**: Con episodios sin empezar, en progreso y completados, comprobar que solo los completados muestran la insignia en `EpisodeRow`, `EpisodeCard`, `PreviewEpisodeRow`, `QueueCard` y `QueueNowPlayingCard`, que TalkBack anuncia «Reproducido» y que marcar/desmarcar o completar la reproducción actualiza la vista sin recargar.

### Tests for User Story 1

- [X] T009 [P] [US1] Extender `app/src/androidTest/java/com/izquierdojl/tolocharadio/core/ui/components/PodcastCardsTest.kt` con tests Compose Red-Green: `EpisodeRow` y `EpisodeCard` muestran el nodo `EPISODE_PLAYED_BADGE` con `contentDescription = "Reproducido"` solo cuando `PodcastEpisodeProgress.completed` es verdadero; no lo muestran con `PodcastEpisode.progress` nulo o progreso parcial; los controles «Reproducir», favorito y descarga siguen visibles y la meta ya no depende del texto «Completado» (`data-model.md → InsigniaDeReproducido.Visible/Ausente/Descripción accesible/Componente reutilizable`, `PodcastEpisode.progress`, `PodcastEpisodeProgress.completed`; contrato `contracts/ui-contracts.md` §1).
- [X] T010 [P] [US1] Extender `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewSheetTest.kt`: el episodio completado muestra la insignia `EPISODE_PLAYED_BADGE` con descripción accesible «Reproducido» y el test deja de depender de `onNodeWithText("Completado")`; un episodio sin empezar o en progreso no muestra insignia; el resto de campos/acciones únicas se mantienen (`data-model.md → InsigniaDeReproducido.Visible/Ausente/Descripción accesible/Componente reutilizable`, `PodcastEpisodeProgress.completed`).
- [X] T011 [P] [US1] Extender `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/queue/QueueScreenTest.kt`: la tarjeta de cola (`QueueCard`) y la tarjeta de episodio en reproducción (`QueueNowPlayingCard`) muestran `EPISODE_PLAYED_BADGE` cuando `PodcastEpisodeProgress.completed = true`; sin completar no la muestran; se conserva el comportamiento de duración/restante (`PodcastEpisodeProgress.durationSec`, `PodcastEpisodeProgress.completed`; `contracts/ui-contracts.md` §1).
- [X] T012 [P] [US1] Extender `app/src/test/java/com/izquierdojl/tolocharadio/data/repo/ProgressRepoTest.kt` y `app/src/test/java/com/izquierdojl/tolocharadio/feature/podcasts/EpisodeActionsViewModelTest.kt` con tests JUnit 4 + `kotlinx-coroutines-test` + Turbine + MockK Red-Green: `ProgressRepo.report` exitoso con `completed != null` emite el id del episodio en `ProgressRepo.progressChanged`; un `keepalive` o un `report` con `completed == null` no emite; error de red no emite; `EpisodeActionsViewModel.progressChanged` reenvía los eventos de `ProgressRepo.progressChanged` y conserva la emisión del marcado manual (`data-model.md → EventoDeCambioDeProgreso.Fuente/Cuándo emite/Consumidor/Alcance`, `PodcastEpisodeProgress.completed`).
- [X] T013 [P] [US1] Extender `app/src/test/java/com/izquierdojl/tolocharadio/feature/podcasts/lists/PodcastListDetailViewModelTest.kt` con tests Red-Green del refresco silencioso de detalle de lista: conserva los elementos visibles mientras recarga y aplica el progreso actualizado (incluido `completed`) sin pasar por `Loading` (`data-model.md → InsigniaDeReproducido.Visible/Ausente`, `PodcastEpisodeProgress.completed`, `EventoDeCambioDeProgreso.Consumidor`).

### Implementation for User Story 1

- [X] T014 [US1] Crear `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/components/EpisodePlayedBadge.kt` con el composable reutilizable sin estado `EpisodePlayedBadge` (check visible con contraste del tema, `contentDescription = "Reproducido"`, tag `EPISODE_PLAYED_BADGE`, sin interceptar clics) según `data-model.md → InsigniaDeReproducido.Visible/Ausente/Descripción accesible/Componente reutilizable`, `PodcastEpisodeProgress.completed` (no depende de `PodcastEpisodeProgress.completedAt`) y el contrato `contracts/ui-contracts.md` §1.
- [X] T015 [P] [US1] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/components/EpisodeRow.kt`: colocar `EpisodePlayedBadge` en la cabecera junto al título con peso para no desplazar play/favorito/descarga, retirar el token «Completado» de la línea de metadatos y renderizar solo si `PodcastEpisodeProgress.completed` es verdadero (`data-model.md → InsigniaDeReproducido.Visible/Ausente/Descripción accesible/Componente reutilizable`, `PodcastEpisode.progress`, `PodcastEpisodeProgress.completed`; contrato §1).
- [X] T016 [P] [US1] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/components/EpisodeCardUi.kt`: sustituir el icono desnudo de completado por `EpisodePlayedBadge` en la fila de metadatos/acciones de la tarjeta, manteniendo descarga, duración y favorito sin solapamientos (`data-model.md → InsigniaDeReproducido.Visible/Ausente/Descripción accesible/Componente reutilizable`, `PodcastEpisodeProgress.completed`; contrato §1).
- [X] T017 [P] [US1] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewSheet.kt`: añadir `EpisodePlayedBadge` en `PreviewEpisodeRow` junto al título/meta cuando `PodcastEpisodeProgress.completed` sea verdadero y retirar «Completado» de `previewEpisodeMeta`, conservando la fecha, duración y progreso (`data-model.md → InsigniaDeReproducido.Visible/Ausente/Descripción accesible/Componente reutilizable`, `PodcastEpisodeProgress.completed`, `PodcastEpisodeProgress.durationSec`; contrato §1).
- [X] T018 [P] [US1] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/queue/QueueScreen.kt`: añadir `EpisodePlayedBadge` junto al título de `QueueCard` y de `QueueNowPlayingCard` cuando `PodcastEpisodeProgress.completed` sea verdadero, sin alterar la línea de duración/restante (`data-model.md → InsigniaDeReproducido.Visible/Componente reutilizable/Superficies`, `PodcastEpisodeProgress.completed`, `PodcastEpisodeProgress.durationSec`; contrato §1).
- [X] T019 [P] [US1] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/data/repo/ProgressRepo.kt` y `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/EpisodeActionsViewModel.kt`: añadir `ProgressRepo.progressChanged: SharedFlow<Long>` que emite el id tras un `report` exitoso con `completed != null` (no en `keepalive` ni errores) y reenviar esos eventos en `EpisodeActionsViewModel.progressChanged` junto al marcado manual, sin alterar reproducción/cola (`data-model.md → EventoDeCambioDeProgreso.Fuente/Cuándo emite/Consumidor/Alcance`, `PodcastEpisodeProgress.completed`) hasta poner T012 en verde.
- [X] T020 [US1] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/lists/PodcastListDetailViewModel.kt` y `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/lists/PodcastListDetailScreen.kt`: añadir un refresco silencioso que conserve los elementos visibles y colectar `EpisodeActionsViewModel.progressChanged` para que el badge se actualice al marcar/desmarcar o completar sin recarga manual (`data-model.md → InsigniaDeReproducido.Visible/Ausente`, `EventoDeCambioDeProgreso.Consumidor`, `PodcastEpisodeProgress.completed`; FR-004) hasta poner T013 en verde.
- [X] T021 [US1] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/queue/QueueScreen.kt`: obtener `EpisodeActionsViewModel` y colectar `progressChanged` para invocar `QueueViewModel.refreshSilently()` y actualizar el badge de la cola sin recarga manual (depende de T018) (`data-model.md → EventoDeCambioDeProgreso.Consumidor`, `InsigniaDeReproducido.Visible/Ausente`, `PodcastEpisodeProgress.completed`; FR-004).
- [X] T022 [US1] Poner US1 en verde ejecutando `./gradlew testDebugUnitTest --tests "*ProgressRepoTest" --tests "*EpisodeActionsViewModelTest" --tests "*PodcastListDetailViewModelTest"` y, si hay dispositivo/emulador, `./gradlew connectedDebugAndroidTest --tests "*PodcastCardsTest" --tests "*PodcastPreviewSheetTest" --tests "*QueueScreenTest"`; adaptar aserciones existentes que dependan del texto «Completado» y verificar que el badge aparece en Inicio/Suscripciones/Listas/Favoritos vía los componentes compartidos (`app/src/androidTest/java/com/izquierdojl/tolocharadio/core/ui/components/PodcastCardsTest.kt`, `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewSheetTest.kt`, `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/queue/QueueScreenTest.kt`).

**Checkpoint**: insignia visible y accesible en todas las superficies, con actualización por marcado y por fin de reproducción; US1 es el MVP.

---

## Phase 4: User Story 2 - Filtrar episodios por estado en Inicio y Suscripciones (Priority: P1)

**Goal**: Inicio y las listas de episodios de Suscripciones (ficha y resultados de Episodios) ofrecen filtro `Todos`/`Sin empezar`/`En progreso`/`Completados`, inicializado con la preferencia compartida; el cambio manual es temporal y no altera reproducción, cola ni suscripciones.

**Independent Test**: En Inicio y en la ficha/búsqueda de Suscripciones, cambiar entre las cuatro opciones y comprobar que se filtran los episodios correctos, que la sección Tus podcasts/cola y la lista de podcasts permanecen intactas, que el vacío filtrado ofrece «Ver todos» solo con filtros distintos de Todos y que el filtro manual no cambia `InstancePrefs`.

### Tests for User Story 2

- [X] T023 [P] [US2] Extender `app/src/test/java/com/izquierdojl/tolocharadio/feature/podcasts/home/PodcastHomeViewModelTest.kt` con JUnit 4 + `kotlinx-coroutines-test` + Turbine + MockK: el ViewModel lee `InstancePrefs.defaultEpisodeFilter` al iniciar y construye `PodcastHomeUi.Content.filter`, `PodcastHomeUi.Content.continueListeningVisible` y `PodcastHomeUi.Content.latestEpisodesVisible` filtrando ambas secciones; `PodcastHomeUi.Content.subscriptions` y `PodcastHomeUi.Content.queue` quedan intactos; `setFilter` cambia solo la visita actual y no llama a `setDefaultEpisodeFilter`; un filtro sin coincidencias deja las listas visibles vacías conservando el `PodcastHome` original (`data-model.md → PodcastHomeUi.Content.home/filter/continueListeningVisible/latestEpisodesVisible/subscriptions/queue`, `PreferenciaDeFiltroPorDefecto.Lectura`, `EpisodeFilter.ALL/UNPLAYED/IN_PROGRESS/COMPLETED`); actualizar los stubs del constructor con `InstancePrefs`.
- [X] T024 [P] [US2] Extender `app/src/test/java/com/izquierdojl/tolocharadio/feature/podcasts/HomeShowViewModelTest.kt`: `PodcastShowViewModel` inicia `PodcastShowUi.filter` con el valor de `InstancePrefs.defaultEpisodeFilter` al abrir el podcast y recarga con `EpisodeFilter.apiValue`; cambiar el filtro en la ficha actualiza solo la vista y no persiste la preferencia; actualizar constructor/stubs de `InstancePrefs` y conservar el test existente de `setFilter` (`data-model.md → PodcastShowUi.filter`, `EpisodeFilter.apiValue`, `PreferenciaDeFiltroPorDefecto.Lectura`).
- [X] T025 [P] [US2] Extender `app/src/test/java/com/izquierdojl/tolocharadio/feature/podcasts/SubscriptionsViewModelTest.kt`: el filtro inicial de `SubscriptionSearchUi.filter` viene de `InstancePrefs.defaultEpisodeFilter`; `SubscriptionSearchUi.visibleResults` filtra `SubscriptionSearchUi.results` con el predicado de dominio; cambiar el filtro no lanza nuevas búsquedas y conserva `SubscriptionSearchUi.hasMore`, `SubscriptionSearchUi.term` y `SubscriptionSearchUi.submittedTerm`; `onEpisodeProgressChanged` recalcula la visibilidad; actualizar stubs de `InstancePrefs` (`data-model.md → SubscriptionSearchUi.filter/visibleResults/results/hasMore/term/submittedTerm`).
- [X] T026 [P] [US2] Extender `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/subscriptions/SubscriptionSearchResultsTest.kt`: los resultados del ámbito Episodios muestran `EPISODE_FILTER_CHIPS` con las cuatro opciones y el estado seleccionado; seleccionar una opción invoca el callback y muestra solo `visibleResults`; si hay resultados de origen pero ninguno cumple un filtro distinto de `ALL` aparece `EPISODE_FILTER_EMPTY` con «No hay episodios para este filtro» y «Ver todos»; con `ALL` y sin resultados se conserva el estado vacío existente; la paginación y el término no se pierden (`contracts/ui-contracts.md` §2; `data-model.md → SubscriptionSearchUi.filter/visibleResults/results/hasMore/term/submittedTerm`, `EpisodeFilter.ALL`).

### Implementation for User Story 2

- [X] T027 [P] [US2] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/home/PodcastHomeViewModel.kt`: inyectar `InstancePrefs`, leer `defaultEpisodeFilter` una vez en `init` como filtro inicial, añadir `setFilter`/`showAll` y derivar `PodcastHomeUi.Content.continueListeningVisible` y `PodcastHomeUi.Content.latestEpisodesVisible` con el predicado de dominio conservando `PodcastHomeUi.Content.subscriptions` y `PodcastHomeUi.Content.queue` (`data-model.md → PodcastHomeUi.Content.home/filter/continueListeningVisible/latestEpisodesVisible/subscriptions/queue`, `PreferenciaDeFiltroPorDefecto.Lectura`; D3/D4).
- [X] T028 [US2] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/home/PodcastHomeScreen.kt`: mostrar `EpisodeFilterChips` en `PodcastHomeUi.Content` (list y grid), renderizar `continueListeningVisible`/`latestEpisodesVisible`, mostrar `EpisodeFilterEmptyState` con acción «Ver todos» solo cuando haya episodios de origen, el filtro sea distinto de `EpisodeFilter.ALL` y las listas visibles queden vacías, y mantener Tus podcasts, cola y acciones existentes (`data-model.md → PodcastHomeUi.Content.home/filter/continueListeningVisible/latestEpisodesVisible/subscriptions/queue`, `EpisodeFilter.ALL`, `contracts/ui-contracts.md` §2; D4/D9).
- [X] T029 [P] [US2] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/show/PodcastShowViewModel.kt`: inyectar `InstancePrefs`, inicializar `PodcastShowUi.filter` con la preferencia en la primera apertura sin pisar un cambio manual ya hecho, mantener la recarga server-side con `filter.apiValue` y añadir la acción de «Ver todos» (`EpisodeFilter.ALL` solo en la visita) (`data-model.md → PodcastShowUi.filter`, `EpisodeFilter.apiValue`, `PreferenciaDeFiltroPorDefecto.Lectura`; D3/D5).
- [X] T030 [US2] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/show/PodcastShowScreen.kt`: sustituir los chips locales por `EpisodeFilterChips`, usar las etiquetas compartidas y mostrar `EpisodeFilterEmptyState` con «Ver todos» solo cuando el filtro activo sea distinto de `EpisodeFilter.ALL` y deje la lista vacía habiendo episodios de origen; con `ALL` y sin episodios conservar el mensaje vacío existente (`contracts/ui-contracts.md` §2; `data-model.md → PodcastShowUi.filter`, `EpisodeFilter.ALL`; D5/D9).
- [X] T031 [P] [US2] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/SubscriptionsViewModel.kt`: inicializar `SubscriptionSearchUi.filter` desde `prefs.defaultEpisodeFilter` en `init`, añadir `setEpisodeFilter`, exponer `visibleResults` filtrado sobre `results` con el predicado de dominio y mantener `loadMoreEpisodes`/`hasMore`/`term`/`submittedTerm` y la actualización por progreso (`data-model.md → SubscriptionSearchUi.filter/visibleResults/results/hasMore/term/submittedTerm`, `PreferenciaDeFiltroPorDefecto.Lectura`; D5).
- [X] T032 [US2] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/subscriptions/SubscriptionsScreen.kt` y `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/subscriptions/SubscriptionSearchResults.kt`: cablear `filter`/`onEpisodeFilterChange` al host de resultados, mostrar `EpisodeFilterChips` solo en resultados del ámbito Episodios, listar `SubscriptionSearchUi.visibleResults`, y mostrar `EpisodeFilterEmptyState` con «Ver todos» solo cuando `results` no esté vacío, el filtro sea distinto de `EpisodeFilter.ALL` y `visibleResults` sí esté vacío (sin borrar el término); no tocar la lista de podcasts (`contracts/ui-contracts.md` §2; `data-model.md → SubscriptionSearchUi.filter/visibleResults/results/hasMore/term/submittedTerm`, `EpisodeFilter.ALL`; D5/D9).
- [X] T033 [US2] Poner US2 en verde ejecutando `./gradlew testDebugUnitTest --tests "*PodcastHomeViewModelTest" --tests "*HomeShowViewModelTest" --tests "*SubscriptionsViewModelTest"` y, si hay dispositivo/emulador, `./gradlew connectedDebugAndroidTest --tests "*EpisodeFilterChipsTest" --tests "*SubscriptionSearchResultsTest"`; verificar que el filtro manual no altera `InstancePrefs` y que la reproducción/cola no se tocan (`app/src/test/java/com/izquierdojl/tolocharadio/feature/podcasts/home/PodcastHomeViewModelTest.kt`, `app/src/test/java/com/izquierdojl/tolocharadio/feature/podcasts/HomeShowViewModelTest.kt`, `app/src/test/java/com/izquierdojl/tolocharadio/feature/podcasts/SubscriptionsViewModelTest.kt`).

**Checkpoint**: filtro operativo en Inicio y Suscripciones y testeable de forma independiente de US3 (con `ALL` por defecto).

---

## Phase 5: User Story 3 - Elegir el filtro por defecto en Configuración (Priority: P2)

**Goal**: Configuración ofrece la preferencia «Filtro de episodios por defecto» con las cuatro opciones, persiste en DataStore y se aplica al acceder a Inicio y Suscripciones; su valor inicial es `Todos`.

**Independent Test**: En Configuración, cambiar a `Sin empezar`, reiniciar y comprobar persistencia y aplicación al acceder a Inicio y Suscripciones; cambiar el filtro manualmente en una vista no modifica la preferencia.

### Tests for User Story 3

- [X] T034 [P] [US3] Extender `app/src/test/java/com/izquierdojl/tolocharadio/feature/settings/SettingsViewModelTest.kt` con tests JUnit 4 Red-Green: `SettingsUi.defaultEpisodeFilter` refleja el valor de `InstancePrefs.defaultEpisodeFilter` (incluido `ALL` por defecto) y `onDefaultEpisodeFilterChange` actualiza la UI y llama a `setDefaultEpisodeFilter`; actualizar `vm()` con el stub `prefs.defaultEpisodeFilter = flowOf(EpisodeFilter.ALL)` (`data-model.md → SettingsUi.defaultEpisodeFilter`, `PreferenciaDeFiltroPorDefecto.Escritura/Lectura`).
- [X] T035 [P] [US3] Extender `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/settings/SettingsContentTest.kt` con tests Compose: existe la sección «Filtro de episodios por defecto» con tag `DEFAULT_EPISODE_FILTER`, las opciones `Todos`/`Sin empezar`/`En progreso`/`Completados` en orden, la opción seleccionada es la de `SettingsUi.defaultEpisodeFilter`, el clic invoca `onDefaultEpisodeFilterChange` y se muestra el texto de ayuda (`contracts/ui-contracts.md` §3; `data-model.md → SettingsUi.defaultEpisodeFilter`).

### Implementation for User Story 3

- [X] T036 [US3] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/settings/SettingsViewModel.kt`: añadir `defaultEpisodeFilter: EpisodeFilter = EpisodeFilter.ALL` a `SettingsUi`, colectar `prefs.defaultEpisodeFilter` en `init`, añadir `onDefaultEpisodeFilterChange(filter)` que actualiza la UI y persiste con `prefs.setDefaultEpisodeFilter(filter)` (`data-model.md → SettingsUi.defaultEpisodeFilter`, `PreferenciaDeFiltroPorDefecto.Valor por defecto/Lectura/Escritura`; D3/D8) hasta poner T034 en verde.
- [X] T037 [US3] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/settings/SettingsScreen.kt`: añadir `onDefaultEpisodeFilterChange` a `SettingsActions` y la sección `DefaultEpisodeFilterSection` dentro de `SettingsContent` con dos filas de `SingleChoiceSegmentedButtonRow` (patrón de `PodcastStartSettings`), etiquetas compartidas de `EpisodeFilter`, texto de ayuda y tag `DEFAULT_EPISODE_FILTER` (`contracts/ui-contracts.md` §3; `data-model.md → SettingsUi.defaultEpisodeFilter`, `EpisodeFilter.ALL/UNPLAYED/IN_PROGRESS/COMPLETED`; D8) hasta poner T035 en verde.
- [X] T038 [US3] Poner US3 en verde ejecutando `./gradlew testDebugUnitTest --tests "*SettingsViewModelTest" --tests "*InstancePrefsTest"` y, si hay dispositivo/emulador, `./gradlew connectedDebugAndroidTest --tests "*SettingsContentTest"`; verificar que la preferencia persiste entre reinicios y que no altera listas inteligentes ni la lista de podcasts de Suscripciones (`app/src/test/java/com/izquierdojl/tolocharadio/feature/settings/SettingsViewModelTest.kt`, `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/settings/SettingsContentTest.kt`).

**Checkpoint**: las tres historias son independientes y funcionales; la preferencia de US3 alimenta el valor inicial de US2.

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: Verificación de restricciones duras, gates y validación end-to-end.

- [X] T039 [P] Revisar el diff completo contra las restricciones: sin cambios en `app/src/main/java/com/izquierdojl/tolocharadio/data/remote/api/PodcastsApi.kt`, `app/src/main/java/com/izquierdojl/tolocharadio/data/remote/dto/PodcastDtos.kt`, backend, `app/build.gradle.kts` ni `gradle/libs.versions.toml`; confirmar que no se tocan las reglas de listas inteligentes, la lista de podcasts de Suscripciones, `PodcastEpisodeProgress.completedAt` ni el comportamiento de reproducción/cola (`EventoDeCambioDeProgreso.Alcance` solo notifica progreso), y que no hay `Context` de Activity en ViewModels ni PII en logs (`data-model.md → PodcastEpisodeProgress.completedAt`, `EventoDeCambioDeProgreso.Alcance`, `EpisodeFilter.ALL/UNPLAYED/IN_PROGRESS/COMPLETED`, `EpisodeFilter.apiValue`, `PreferenciaDeFiltroPorDefecto.Clave/Valor guardado/Valor por defecto/Valores desconocidos/corruptos/Ámbito/Lectura/Escritura`; FR-010–FR-014).
- [X] T040 [P] Ejecutar los gates obligatorios `./gradlew assembleDebug`, `./gradlew testDebugUnitTest` y `./gradlew detekt ktlintCheck lintDebug`; corregir errores/warnings nuevos sin añadir dependencias ni desactivar reglas (`app/src/main/java/com/izquierdojl/tolocharadio/core/ui/components/EpisodePlayedBadge.kt`, `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/components/EpisodeFilterChips.kt`, `app/src/main/java/com/izquierdojl/tolocharadio/data/repo/ProgressRepo.kt`, ViewModels y tests modificados).
- [X] T041 [P] Validar en dispositivo/emulador el `specs/0071-izquierdojl-20261218-played-badge-default-filter/quickstart.md`: insignia en Inicio/Suscripciones/Listas/Favoritos/Cola/Previsualización, actualización al marcar/desmarcar y al completar la reproducción, filtro en Inicio y Suscripciones, persistencia de la preferencia, vacío filtrado con «Ver todos» solo con filtro distinto de Todos, TalkBack, paginación y ausencia de regresiones; verificado visualmente en emulador por el usuario (2026-12-18); `./gradlew connectedDebugAndroidTest` queda pendiente de ejecución manual.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 Setup (T001)**: sin dependencias; puede iniciarse de inmediato.
- **Phase 2 Foundational (T002–T008)**: depende de T001 para los tags; bloquea US1 (clasificación), US2 (filtro y chips) y US3 (preferencia).
- **Fases US1–US3**: todas dependen de Foundational para compilar; US1 es el MVP y puede entregarse solo; US2 y US3 comparten la preferencia pero pueden implementarse en paralelo tras Foundational si se coordinan archivos (`Settings*` vs `home/show/subscriptions`).
- **Polish (T039–T041)**: depende de todas las historias deseadas.

### User Story Dependencies

- **US1 (P1)**: depende de Foundational (predicado/estado) y T001 (tags); no depende de US2/US3.
- **US2 (P1)**: depende de Foundational (EpisodeFilter, InstancePrefs, EpisodeFilterChips); integra la preferencia que US3 expone en Configuración, usando `ALL` cuando no existe valor guardado.
- **US3 (P2)**: depende de Foundational (InstancePrefs); la sección de Configuración puede implementarse y testearse aunque US2 no esté pulido; US2 consume el valor persistido.
- **Polish (T039–T041)**: depende de US1–US3 deseadas.

### Within Each User Story

- Tests primero y en rojo (Red), luego implementación hasta verde (Green).
- En US1: componente de badge antes de integrarlo en `EpisodeRow`/`EpisodeCard`/preview/queue; evento de progreso en `ProgressRepo`/`EpisodeActionsViewModel` antes del refresco de detalle de lista y cola.
- En US2: dominio/preferencia/chips (Foundational) antes que ViewModels; ViewModels antes que pantallas; resultados de búsqueda después del ViewModel.
- En US3: `SettingsViewModel` antes o en paralelo con `SettingsScreen`; el screen depende del callback del VM.
- No se modifica el contrato de API/DTOs ni la lógica de listas inteligentes.

### Parallel Opportunities

- T001 puede ejecutarse en paralelo con la lectura de documentos de diseño.
- T002, T003 y T004 son tests en archivos distintos; pueden escribirse en paralelo antes de T005–T007.
- US1: T009, T010, T011, T012 y T013 en paralelo (archivos distintos); T015, T016, T017, T018 y T019 en paralelo tras T014; T020 depende de T013/T015/T019 y T021 de T018/T019; T022 al final.
- US2: T023, T024, T025 y T026 en paralelo; T027, T029 y T031 en archivos distintos; T028/T030/T032 tras sus ViewModels; T033 al final.
- US3: T034 y T035 en paralelo; T036/T037 en archivos distintos (coordinando `SettingsUi`/`SettingsActions`); T038 al final.
- Polish: T039, T040 y T041 en paralelo salvo que T040 deba ejecutarse después de completar US1–US3.

## Parallel Example: User Story 1

```bash
# Tests Red en paralelo (archivos distintos):
Task: "T009 Extender PodcastCardsTest con badge en EpisodeRow/EpisodeCard"
Task: "T010 Extender PodcastPreviewSheetTest con badge en PreviewEpisodeRow"
Task: "T011 Extender QueueScreenTest con badge en QueueCard/QueueNowPlayingCard"
Task: "T012 Extender ProgressRepoTest/EpisodeActionsViewModelTest con evento de progreso"
Task: "T013 Extender PodcastListDetailViewModelTest con refresco silencioso"

# Implementación en paralelo tras T014 (EpisodePlayedBadge):
Task: "T015 Integrar badge en EpisodeRow"
Task: "T016 Integrar badge en EpisodeCard"
Task: "T017 Integrar badge en PreviewEpisodeRow"
Task: "T018 Integrar badge en QueueCard/QueueNowPlayingCard"
Task: "T019 Emitir y reenviar ProgressRepo.progressChanged"
```

## Parallel Example: User Story 2

```bash
# Tests Red en paralelo (archivos distintos):
Task: "T023 PodcastHomeViewModelTest: filtro inicial y listas visibles"
Task: "T024 HomeShowViewModelTest: filtro inicial de ficha"
Task: "T025 SubscriptionsViewModelTest: filtro y visibleResults"
Task: "T026 SubscriptionSearchResultsTest: chips y vacío filtrado"
```

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Completar Phase 1 Setup y Phase 2 Foundational (base de dominio, preferencia y chips).
2. Completar Phase 3 US1 (badge en todas las superficies y actualización por marcado/fin de reproducción).
3. **STOP and VALIDATE**: ejecutar tests de US1 y comprobar la insignia en fila/tarjeta/previsualización/cola.
4. Entregar US1 como MVP, sin depender de filtros ni Configuración.

### Incremental Delivery

1. Setup + Foundational → base lista (dominio, `InstancePrefs.defaultEpisodeFilter`, `EpisodeFilterChips`).
2. US1 → badge visible/accesible y refresco por progreso → validar y demostrar (MVP).
3. US2 → filtros en Inicio y Suscripciones con valor por defecto `Todos` → validar y demostrar.
4. US3 → preferencia en Configuración y persistencia → validar flujo completo y aplicar al siguiente acceso.
5. Polish → gates, revisión de restricciones y quickstart.

## Notes

- [P] tasks = archivos distintos, sin dependencias pendientes.
- [Story] label mapea cada tarea a US1/US2/US3; Setup/Foundational/Polish no llevan etiqueta.
- Cada historia debe quedar completable y testeable de forma independiente; US1 no depende funcionalmente de US2/US3.
- Regla Red-Green: los tests de T002/T003/T004, T009–T013, T023–T026 y T034–T035 deben fallar antes de implementar.
- Las citas `data-model.md → Entidad.campo` son la referencia canónica de campos y restricciones; no se duplican aquí salvo aclaraciones propias de la tarea.
- No se añaden endpoints, DTOs, dependencias ni módulos; no se modifica la ficha existente más allá del filtro inicial y los chips compartidos.
- El evento `ProgressRepo.progressChanged` es solo notificación de lectura; no modifica el comportamiento de reproducción ni de cola.

---

## Phase 7: Convergence

- [X] T042 Ajustar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/show/PodcastShowScreen.kt` para mostrar `EpisodeFilterEmptyState` solo cuando el filtro sea distinto de `EpisodeFilter.ALL` y el podcast tenga episodios de origen (`podcast.episodeCount > 0`), conservando el mensaje vacío existente cuando el filtro sea `ALL`, per FR-009 / T030 (partial)
