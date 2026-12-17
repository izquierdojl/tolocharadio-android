# Tasks: Previsualización de podcasts desde Descubrir

**Input**: Design documents from `/specs/0070-izquierdojl-20261217-podcast-preview-discover/`

**Prerequisites**: `plan.md` (required), `spec.md` (required), `research.md`, `data-model.md`, `contracts/podcast-preview.md`, `quickstart.md`

**Tests**: Incluidas y obligatorias (FR-012 exige pruebas unitarias y Compose UI/estado; constitución III Red-Green).

**Organization**: Tareas agrupadas por historia de usuario (US1–US5) para implementación y prueba independientes por incremento.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: puede ejecutarse en paralelo (archivos distintos, sin dependencias pendientes)
- **[Story]**: historia de usuario asociada (US1–US5); Setup/Foundational/Polish no llevan etiqueta
- Incluir rutas de archivo exactas en cada descripción
- Las citas a `data-model.md → Entidad.campo` identifican campos/restricciones canónicos

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Etiquetas estables compartidas por los tests de UI de tarjetas y previsualización.

- [X] T001 [P] Añadir a `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/components/TolochaTestTags.kt` las constantes `PODCAST_SEARCH_ROW`, `PODCAST_PREVIEW_SHEET`, `PODCAST_PREVIEW_LOADING`, `PODCAST_PREVIEW_ERROR` y `PODCAST_PREVIEW_EPISODE` (contrato `contracts/podcast-preview.md` §5; sin dependencias nuevas).

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Evento de invalidación del inicio en `EpisodesRepo` y su consumo en `PodcastHomeViewModel`; lo necesita el ViewModel de previsualización y la invalidación tras suscribirse.

**⚠️ CRITICAL**: Ninguna historia puede completarse sin esta base.

### Tests for Foundational

> **NOTE**: Escribir primero los tests y comprobar que fallan (Red-Green).

- [X] T002 [P] Crear `app/src/test/java/com/izquierdojl/tolocharadio/data/repo/EpisodesRepoTest.kt` con el test Red-Green de que `EpisodesRepo.invalidateHome()` emite en `EpisodesRepo.homeInvalidated` (`data-model.md → EpisodesRepo.homeInvalidated / invalidateHome()`), usando JUnit 4 + `kotlinx-coroutines-test` + Turbine.
- [X] T003 [P] Actualizar los stubs de `homeInvalidated` en `app/src/test/java/com/izquierdojl/tolocharadio/feature/podcasts/home/PodcastHomeViewModelTest.kt` y `app/src/test/java/com/izquierdojl/tolocharadio/feature/podcasts/HomeShowViewModelTest.kt` (el mock de `EpisodesRepo` devuelve un `MutableSharedFlow`), y añadir en `PodcastHomeViewModelTest.kt` (JUnit 4 + `kotlinx-coroutines-test` + Turbine) el test de que una emisión de `EpisodesRepo.homeInvalidated` provoca recarga silenciosa de la portada (`data-model.md → EpisodesRepo.homeInvalidated`, `PodcastHomeViewModel` consumidor).

### Implementation for Foundational

- [X] T004 Implementar en `app/src/main/java/com/izquierdojl/tolocharadio/data/repo/EpisodesRepo.kt` `homeInvalidated: SharedFlow<Unit>` (buffer 1, sin replay) y `invalidateHome()` con KDoc en ambos miembros públicos (`data-model.md → EpisodesRepo.homeInvalidated / invalidateHome()`) hasta poner T002 en verde.
- [X] T005 Implementar en `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/home/PodcastHomeViewModel.kt` la colección de `repo.homeInvalidated` en `init` y la llamada a `refreshSilently()` conservando el contenido visible (`data-model.md → EpisodesRepo.homeInvalidated`, `PodcastHomeViewModel` consumidor) hasta poner T003 en verde.

**Checkpoint**: `EpisodesRepo.homeInvalidated` funciona y la portada se refresca al invalidarse.

---

## Phase 3: User Story 1 - Abrir y explorar la previsualización de un podcast desde Descubrir (Priority: P1) 🎯 MVP

**Goal**: Tocar una tarjeta o título de búsqueda/ranking abre una hoja de previsualización sin abandonar Descubrir, con carga, metadatos y como máximo 10 episodios; el botón Suscribirse no la abre.

**Independent Test**: En Descubrir, tocar tarjeta/título abre la hoja con `Loading`→`Ready`, metadatos y ≤10 filas; pulsar Suscribirse solo ejecuta la suscripción existente.

### Tests for User Story 1

- [X] T006 [P] [US1] Crear `app/src/test/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewViewModelTest.kt` con tests Red-Green: `open(feedUrl)` publica `Loading` y después `Ready`; `Ready.podcast` conserva los metadatos; `Ready.episodes` contiene solo los 10 primeros episodios de una respuesta de 20 y en el orden original (`data-model.md → PodcastPreviewUi.Ready.episodes`, límite 10); `Ready.subscribed` nace de `podcast.isSubscribed` (`data-model.md → PodcastPreviewUi.Ready.subscribed`); usar JUnit 4 + `kotlinx-coroutines-test` + Turbine + MockK sobre `PodcastSubscriptionsRepo.resolveFeed`.
- [X] T007 [P] [US1] Extender `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/discover/DiscoverContentTest.kt`: tocar la tarjeta/título de un resultado de búsqueda invoca `onOpenPreview(result)`; tocar el icono de suscripción invoca `onToggleSubscribe` y NO `onOpenPreview` (contrato §2).
- [X] T008 [P] [US1] Extender `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/discover/TopChartsSectionTest.kt`: tocar la tarjeta/título del ranking invoca `onPreview(result)`; tocar el icono de suscripción NO invoca `onPreview` y sí `onToggleSubscribe` (contrato §2).
- [X] T009 [P] [US1] Crear `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewSheetTest.kt` con tests Compose del contenido sin estado: `Loading` muestra indicador `PODCAST_PREVIEW_LOADING` y «Cargando podcast…»; `Ready` muestra portada, título, autor, descripción, sección «Últimos episodios», máximo 10 filas con tag `PODCAST_PREVIEW_EPISODE` (`data-model.md → PodcastPreviewUi.Ready.episodes`), campos `PodcastPreviewEpisode.id/title/publishedAt/durationSec/progress` (título, fecha, duración, progreso/completado) y estado vacío; no hay acciones prohibidas ni fila clicable (FR-003/FR-004, contrato §3).
- [X] T010 [P] [US1] Crear `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewFlowTest.kt` con el flujo inicial: tarjeta de Descubrir → hoja de previsualización → cierre devuelve la tarjeta de origen visible; tocar Suscribirse no abre la hoja (FR-001/FR-010).

### Implementation for User Story 1

- [X] T011 [P] [US1] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/components/PodcastRows.kt`: añadir `onOpen: () -> Unit = {}` a `PodcastSearchRow`, aplicar `Modifier.testTag(TolochaTestTags.PODCAST_SEARCH_ROW)` y `Modifier.clickable(onClick = onOpen)` al `ListItem` raíz con el título dentro; conservar `SubscribeIconButton` y su `onToggleSubscribe` sin cambios para que consuma el clic y no abra la previsualización (contrato §2).
- [X] T012 [P] [US1] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/discover/DiscoverContent.kt`: añadir `onOpenPreview: (PodcastSearchResult) -> Unit = {}` y pasarlo a `PodcastSearchRow.onOpen` y a `topChartsItems` (contrato §2).
- [X] T013 [P] [US1] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/discover/TopChartsSection.kt`: añadir `onPreview: (PodcastSearchResult) -> Unit = {}` a `TopChartsSection` y `topChartsItems` y pasarlo a `PodcastSearchRow.onOpen` (contrato §2).
- [X] T014 [US1] Crear `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewViewModel.kt` con `@HiltViewModel` y constructor con `PodcastSubscriptionsRepo`, `SubscribePodcastUseCase` y `EpisodesRepo` (D2/D3/D4), `StateFlow<PodcastPreviewUi>` y estados `Closed`, `Loading(feedUrl)`, `Error(feedUrl, message)`, `Ready(feedUrl, podcast, episodes, subscribed, subscribing, feedback)` más `PreviewFeedback` según `data-model.md` (`PodcastPreviewUi.Loading.feedUrl` capturado tal cual de la tarjeta, aunque sea vacío/inválido: `resolveFeed` lo valida y lo convierte en `Error`; `PodcastPreviewUi.Ready.feedUrl` capturado; `PodcastPreviewUi.Ready.episodes` = `items.take(10)` en orden recibido; `PodcastPreviewUi.Ready.subscribed` = `podcast.isSubscribed`; `PodcastPreviewUi.Ready.subscribing` inicial `false`; `PodcastPreviewUi.Ready.feedback` inicial `null`); KDoc en la clase y estados públicos; implementar `open(feedUrl)` usando `PodcastSubscriptionsRepo.resolveFeed` y `close()` base; sin `Context` (D2/D3/D4).
- [X] T015 [US1] Crear `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewSheet.kt` con `ModalBottomSheet` (`skipPartiallyExpanded = true`, tag `PODCAST_PREVIEW_SHEET`, cabecera «Previsualización» y cierre), `PodcastPreviewContent` interno sin estado y `PreviewEpisodeRow` compacta; renderizar `Loading` (tag `PODCAST_PREVIEW_LOADING`) y `Ready` (portada, título, autor, descripción, «Últimos episodios», máximo 10 filas con tag `PODCAST_PREVIEW_EPISODE` y los campos de la proyección `PodcastPreviewEpisode.id/title/publishedAt/durationSec/progress` sobre `PodcastEpisode` existente, sin DTO nuevo, según `data-model.md → PodcastPreviewEpisode`, estado vacío «Todavía no hay episodios disponibles.») y aplicar `take(10)` defensivo (`data-model.md → PodcastPreviewUi.Ready.episodes`); declarar callbacks con valores por defecto `{}` para que US2–US5 los conecten; textos en español y sin acciones prohibidas (D1/D6, contrato §3/§5).
- [X] T016 [US1] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/discover/DiscoverScreen.kt`: obtener `PodcastPreviewViewModel` y `EpisodePlayerViewModel` a ámbito Activity (`LocalContext.current as ComponentActivity`), observar `previewUi`, pasar `onOpenPreview = { previewVm.open(it.feedUrl) }` a `DiscoverContent` y mostrar `PodcastPreviewSheet` cuando `previewUi !is Closed` con `onDismiss = previewVm::close` (D2/D5/D9); dejar preparados los callbacks que completan US2–US5.
- [X] T017 [US1] Poner US1 en verde ejecutando `./gradlew testDebugUnitTest --tests "*PodcastPreviewViewModelTest"` y, si hay dispositivo/emulador, `./gradlew connectedDebugAndroidTest`; adaptar tests existentes de `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/discover/DiscoverContentTest.kt` y `TopChartsSectionTest.kt` por los nuevos parámetros con default (FR-001–FR-004).

**Checkpoint**: US1 operativa y testeable de forma independiente; las demás historias extienden la misma hoja/VM.

---

## Phase 4: User Story 2 - Reproducir y pausar episodios desde la previsualización con el reproductor existente (Priority: P1)

**Goal**: Reproducir/pausar/reintentar episodios desde la hoja con el reproductor existente; el episodio queda «En reproducción» en la cola sincronizada mediante el flujo actual, sin interrumpir la reproducción al abrir/cerrar ni alterar la cola más allá de la regla normal.

**Independent Test**: Abrir la hoja de un podcast no suscrito, pulsar reproducir/pausar/reintentar y verificar reproducción y cola; abrir/cerrar no interrumpe.

### Tests for User Story 2

- [X] T018 [P] [US2] Extender `app/src/test/java/com/izquierdojl/tolocharadio/feature/podcasts/EpisodePlayerViewModelTest.kt` con JUnit 4 + `kotlinx-coroutines-test` + Turbine + MockK: `EpisodePlayerUi.failed` es `true` con `State.Error` del episodio cargado y con fallo de resolución sin episodio actual, y `false` en estados activos/éxito (`data-model.md → EpisodePlayerUi.failed`); `toggle()` en error mantiene el reintento existente; no modificar `SetCurrentEpisodeBody`/`QueueRepo` (clarificación 2026-12-17).
- [X] T019 [P] [US2] Extender `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewSheetTest.kt`: cada fila muestra una única acción según `PreviewEpisodeActionState` (`data-model.md → PreviewEpisodeActionState`): «Reproducir», «Pausar» o «Reintentar», invoca `onEpisodeAction(episode)`, y tocar la fila fuera del botón no ejecuta nada; no aparecen favorito/cola/listas/descarga/ficha.
- [X] T020 [P] [US2] Extender `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewFlowTest.kt`: con un episodio en reproducción en el estado del reproductor, abrir y cerrar la hoja no invoca callbacks de reproducción/pausa/stop y mantiene el estado «Pausar» visible; verificar que la acción de fila delega en el callback del reproductor y que la regresión de cola (`EpisodeSessionCoordinatorTest`, `CurrentEpisodePublisherTest`) mantiene el registro actual y «A continuación».

### Implementation for User Story 2

- [X] T021 [US2] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/EpisodePlayerViewModel.kt`: añadir `failed: Boolean = false` a `EpisodePlayerUi` y derivarlo en `uiFor` exactamente según `data-model.md → EpisodePlayerUi.failed` (`State.Error` del episodio cargado o fallo de resolución sin episodio actual; `false` en el resto); no tocar `EpisodePlaybackController`, `EpisodeSessionCoordinator`, `CurrentEpisodePublisher`, `QueueRepo` ni `SetCurrentEpisodeBody`; el reintento sigue usando `toggle()`/`resume()`.
- [X] T022 [US2] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewSheet.kt`: conectar `PreviewEpisodeRow` con `EpisodePlayerUi` y `PreviewEpisodeActionState` (`data-model.md → PreviewEpisodeActionState`, `EpisodePlayerUi.failed`, `PodcastPreviewEpisode.id/title/publishedAt/durationSec/progress`) mostrando «Reproducir»/«Pausar»/«Reintentar» con iconos y `contentDescription` accesibles; única acción `onEpisodeAction(episode)`, fila no clicable, sin acciones extra; mantener `take(10)` y el tag `PODCAST_PREVIEW_EPISODE` en cada fila.
- [X] T023 [US2] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/discover/DiscoverScreen.kt`: observar `playerUi` del `EpisodePlayerViewModel` compartido, pasarlo a la hoja junto al `podcast` de `Ready`, cablear `onEpisodeAction`: si `playerUi.episode?.id == episode.id` llamar `player.toggle()`, si no `player.play(episode, previewPodcast)` (permitido sin suscripción); mostrar/limpiar `playerUi.message` por snackbar como el resto de pantallas; abrir/cerrar la hoja no debe llamar al reproductor ni a la cola (D7).
- [X] T024 [US2] Poner US2 en verde ejecutando `./gradlew testDebugUnitTest --tests "*EpisodePlayerViewModelTest" --tests "*EpisodeSessionCoordinatorTest" --tests "*CurrentEpisodePublisherTest" --tests "*QueueRepoTest" --tests "*PodcastDtosTest"` y los tests de UI de `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewSheetTest.kt` y `PodcastPreviewFlowTest.kt`; comprobar en el diff que `PUT /podcasts/queue/current` sigue enviando `{episodeId}` sin `previous`.

**Checkpoint**: Reproducción y cola reutilizadas; abrir/cerrar no interrumpe ni reordena.

---

## Phase 5: User Story 3 - Suscribirse desde la previsualización (Priority: P1)

**Goal**: Botón Suscribirse/Suscrito según estado; alta correcta actualiza estado, confirma e invalida suscripciones e inicio; fallo conserva estado anterior y muestra error.

**Independent Test**: Suscribirse desde la hoja actualiza «Suscrito», confirma y refresca suscripciones/inicio; con error conserva «Suscribirse»; ya suscrito no repite alta.

### Tests for User Story 3

- [X] T025 [P] [US3] Extender `app/src/test/java/com/izquierdojl/tolocharadio/data/repo/PodcastSubscriptionsRepoTest.kt` con JUnit 4 + `kotlinx-coroutines-test` + Turbine + MockK: `resolveFeed` valida URL y devuelve `PodcastResolveResult` con `podcast`/`episodes`; `subscribe(podcastId)` envía `SubscribePodcastBody(podcastId)` y refresca `list()` publicando `subscriptions`/`subscribedIds`/`subscribedFeedUrls` en éxito (sin refrescar en error) (`data-model.md` contrato de red y D4).
- [X] T026 [P] [US3] Extender `app/src/test/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewViewModelTest.kt` con JUnit 4 + `kotlinx-coroutines-test` + Turbine + MockK: `subscribe()` correcto llama a `SubscribePodcastUseCase(podcast.id)`, cambia `PodcastPreviewUi.Ready.subscribed` a `true`, publica `PreviewFeedback.message` de confirmación con `PreviewFeedback.isError=false` y llama a `EpisodesRepo.invalidateHome()`; fallo conserva `PodcastPreviewUi.Ready.subscribed`, publica `PreviewFeedback.message` de error con `PreviewFeedback.isError=true` y no invalida inicio; `PodcastPreviewUi.Ready.subscribing` ignora llamadas duplicadas y un podcast ya suscrito no llama a red (`data-model.md → PodcastPreviewUi.Ready.subscribed/subscribing/feedback`, `PreviewFeedback.message/isError`).
- [X] T027 [P] [US3] Extender `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewSheetTest.kt`: botón muestra «Suscribirse» habilitado, «Suscribiendo…» deshabilitado y «Suscrito» deshabilitado (sin baja); clic en «Suscribirse» invoca `onSubscribe`; feedback de confirmación/error visible en la hoja; «Suscrito» no invoca callback (contrato §3).

### Implementation for User Story 3

- [X] T028 [US3] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewViewModel.kt`: implementar `subscribe()` con `SubscribePodcastUseCase(podcastId)` (D3), `PodcastPreviewUi.Ready.subscribing`, `PodcastPreviewUi.Ready.feedback` (`PreviewFeedback.message`/`PreviewFeedback.isError`) y conservación de `PodcastPreviewUi.Ready.subscribed` según `data-model.md → PodcastPreviewUi.Ready.subscribed/subscribing/feedback`, `PreviewFeedback.message/isError`; en éxito llamar a `EpisodesRepo.invalidateHome()` (las suscripciones ya se refrescan con `repo.subscribe -> list()`); en error no invalidar y mantener la hoja; ignorar pulsaciones duplicadas/ya suscrito; KDoc en acciones públicas.
- [X] T029 [US3] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewSheet.kt`: añadir botón de suscripción con etiquetas «Suscribirse»/«Suscribiendo…»/«Suscrito», estados habilitado/deshabilitado y callback `onSubscribe`; renderizar `PreviewFeedback` inline (`PreviewFeedback.message`, color de error si `PreviewFeedback.isError`) dentro de la hoja (contrato §3, `data-model.md → PreviewFeedback.message/isError`).
- [X] T030 [US3] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/discover/DiscoverScreen.kt`: pasar `onSubscribe = previewVm::subscribe` a la hoja; confirmar que la tarjeta de origen se actualiza al refrescar `PodcastSubscriptionsRepo.subscribedFeedUrls` sin modificar `DiscoverViewModel.toggleSubscribe` ni el comportamiento de sus cachés.
- [X] T031 [US3] Poner US3 en verde ejecutando `./gradlew testDebugUnitTest --tests "*PodcastSubscriptionsRepoTest" --tests "*PodcastPreviewViewModelTest" --tests "*PodcastHomeViewModelTest" --tests "*HomeShowViewModelTest"` y los tests UI de `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewSheetTest.kt`; comprobar que no se añadió endpoint/DTO.

**Checkpoint**: Suscripción desde la hoja completa, con invalidación de suscripciones e inicio.

---

## Phase 6: User Story 4 - Ir a la ficha completa del podcast con «Ver todos» (Priority: P2)

**Goal**: El enlace «Ver todos» cierra la hoja y navega a la ficha existente del podcast sin cambiar su comportamiento ni interrumpir la reproducción.

**Independent Test**: Pulsar «Ver todos» en la hoja navega a `PodcastShowScreen` con el id del podcast; la ficha conserva todas sus acciones aunque no haya suscripción.

### Tests for User Story 4

- [X] T032 [P] [US4] Extender `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewSheetTest.kt`: en `Ready` se muestra «Ver todos» y su pulsación invoca `onOpenShow(podcast.id)`; no se muestra en `Loading`/`Error` (contrato §3).
- [X] T033 [P] [US4] Extender `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewFlowTest.kt`: en el flujo con estado local, pulsar «Ver todos» cierra la hoja y notifica el `podcast.id` al callback de navegación; mantener una regresión que confirme que `PodcastShowScreen`/`PodcastShowViewModel` no se modifican (FR-006).

### Implementation for User Story 4

- [X] T034 [US4] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewSheet.kt`: añadir `TextButton` «Ver todos» en estado `Ready` que llama a `onOpenShow(podcast.id)` (contrato §3).
- [X] T035 [US4] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/discover/DiscoverScreen.kt`: añadir parámetro `onOpenShow: (Long) -> Unit` y pasar a la hoja `onOpenShow = { id -> previewVm.close(); onOpenShow(id) }` para cerrar antes de navegar (D8).
- [X] T036 [US4] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/navigation/TolochaNavGraph.kt`: en `Routes.PODCAST_DISCOVER` pasar `onOpenShow = { navController.navigate(Routes.podcastShow(it)) }` a `DiscoverScreen`; no tocar `PodcastShowScreen.kt` ni `PodcastShowViewModel.kt`.
- [X] T037 [US4] Poner US4 en verde ejecutando los tests UI de `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewSheetTest.kt` y `PodcastPreviewFlowTest.kt` (con dispositivo/emulador) y `./gradlew testDebugUnitTest` como regresión; comprobar en el diff que `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/show/PodcastShowScreen.kt` y `PodcastShowViewModel.kt` no tienen cambios.

**Checkpoint**: «Ver todos» navega a la ficha existente sin alterarla.

---

## Phase 7: User Story 5 - Gestionar errores de resolución y cierre accesible (Priority: P2)

**Goal**: Estados de carga/error con reintento y cierre sin autocierre; cancelación y descarte de respuestas tardías; cierre accesible por botón/gesto/atrás/toque fuera devolviendo foco/estado a la tarjeta de origen.

**Independent Test**: Feed inválido/caído muestra error con Reintentar y Cerrar; reintento correcto muestra contenido; cierre accesible devuelve a Descubrir; respuestas tardías no reabren.

### Tests for User Story 5

- [X] T038 [P] [US5] Extender `app/src/test/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewViewModelTest.kt` con JUnit 4 + `kotlinx-coroutines-test` + Turbine + MockK: fallo de `resolveFeed` publica `PodcastPreviewUi.Error(feedUrl, message)` con mensaje mapeado en español (`data-model.md → PodcastPreviewUi.Error.feedUrl`, `PodcastPreviewUi.Error.message`); `retry()` vuelve a `Loading` con el mismo `feedUrl` y luego `Ready`; `close()` en carga/error/suscripción cancela trabajos y deja `Closed` (`data-model.md → PodcastPreviewUi.Closed`); respuesta tardía tras cerrar no reabre ni actualiza `Ready`; cerrar/error no emite invalidación de inicio (`data-model.md → PodcastPreviewUi.Ready.feedback`).
- [X] T039 [P] [US5] Extender `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewSheetTest.kt`: estado `Error` muestra contenedor `PODCAST_PREVIEW_ERROR`, «No se pudo cargar el podcast», mensaje, botones «Reintentar» y «Cerrar» con callbacks; `Loading` mantiene cierre disponible; botón de cierre con `contentDescription = "Cerrar previsualización"` invoca `onDismiss`; el error no autocierra la hoja (contrato §3, FR-009/FR-010).
- [X] T040 [P] [US5] Extender `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewFlowTest.kt`: cerrar con el botón accesible (y con `onDismissRequest` de `ModalBottomSheet` para atrás/gesto/toque fuera) devuelve la tarjeta de origen visible y operable en Descubrir; cerrar durante carga/error no deja estado obsoleto ni reabre la vista (`data-model.md → PodcastPreviewUi.Closed`).

### Implementation for User Story 5

- [X] T041 [US5] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewViewModel.kt`: implementar `Error` y `retry()` con el `feedUrl` guardado y `DomainError.userMessage()` (sin mensaje técnico crudo), cancelar `resolveJob`/`subscribeJob` en `close()`/nueva apertura y comprobar el estado/feed activo antes de publicar resultados para ignorar respuestas tardías; mantener `PodcastPreviewUi.Closed`, `PodcastPreviewUi.Loading.feedUrl`, `PodcastPreviewUi.Error.feedUrl/message` y `PodcastPreviewUi.Ready` según `data-model.md` (D9, contrato §1/§3).
- [X] T042 [US5] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewSheet.kt`: añadir UI de `Error` con tag `PODCAST_PREVIEW_ERROR`, título «No se pudo cargar el podcast», mensaje, «Reintentar» y «Cerrar»; mantener `Loading` con tag `PODCAST_PREVIEW_LOADING` y texto «Cargando podcast…»; botón de cierre con `contentDescription = "Cerrar previsualización"` y área táctil ≥48 dp; `ModalBottomSheet(onDismissRequest = onDismiss)` para botón/atrás/gesto/toque fuera (D1/D9, contrato §3/§5).
- [X] T043 [US5] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/discover/DiscoverScreen.kt`: pasar `onRetry = previewVm::retry` y `onDismiss = previewVm::close` a la hoja; asegurar que cerrar no navega ni toca el reproductor y que Descubrir conserva el estado/foco de la tarjeta de origen.
- [X] T044 [US5] Poner US5 en verde ejecutando `./gradlew testDebugUnitTest --tests "*PodcastPreviewViewModelTest"` y los tests UI de `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewSheetTest.kt` y `PodcastPreviewFlowTest.kt`; validar en emulador los estados de carga/error/reintento/cierre (si no hay emulador, dejar documentado `./gradlew connectedDebugAndroidTest` como pendiente).

**Checkpoint**: Errores, reintento, cancelación y cierre accesible completos.

---

## Phase 8: Polish & Cross-Cutting Concerns

**Purpose**: Verificación de restricciones duras, gates y validación end-to-end.

- [X] T045 [P] Revisar el diff completo contra restricciones duras: sin cambios en `app/src/main/java/com/izquierdojl/tolocharadio/data/remote/api/PodcastsApi.kt`, DTOs de red (`PodcastDtos.kt`), `SetCurrentEpisodeBody`, `app/src/main/java/com/izquierdojl/tolocharadio/data/repo/QueueRepo.kt`, `PodcastShowScreen.kt`, `PodcastShowViewModel.kt`, backend ni dependencias/módulos (`app/build.gradle.kts`, `gradle/libs.versions.toml`); confirmar que `PUT /podcasts/queue/current` sigue enviando `{episodeId}` sin `previous` (clarificación 2026-12-17, FR-011).
- [X] T046 [P] Ejecutar gates obligatorios: `./gradlew assembleDebug`, `./gradlew testDebugUnitTest`, `./gradlew detekt ktlintCheck lintDebug` sobre `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/preview/PodcastPreviewViewModel.kt` y el resto de cambios, sin modificar `app/build.gradle.kts` ni `gradle/libs.versions.toml`; corregir errores/warnings nuevos y verificar que `PodcastPreviewViewModel` no usa `Context` ni se registran credenciales/PII.
- [X] T047 [P] Validar `specs/0070-izquierdojl-20261217-podcast-preview-discover/quickstart.md` en dispositivo/emulador si está disponible: escenarios 1–5 (apertura desde búsqueda/ranking, máximo 10, reproducción/pausa/reintento y cola «En reproducción»/«A continuación» sin interrupción al abrir/cerrar, suscripción/invalidación, «Ver todos», error con reintento y cierre accesible por botón/atrás/gesto/toque fuera) y anotar cualquier incidencia.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 Setup (T001)**: sin dependencias; puede iniciarse de inmediato.
- **Phase 2 Foundational (T002–T005)**: depende de T001 para tests de UI; bloquea la construcción del ViewModel de previsualización (US1 inyecta `EpisodesRepo`) y la invalidación del inicio de US3.
- **Fases US1–US5**: todas dependen de Foundational; US1 es el MVP y crea el ViewModel/hoja base que las demás extienden.
- **US1 (P1)**: base de la hoja/estado; sin ella no compilan las pruebas de US2–US5.
- **US2 (P1)**: depende de US1 (hoja/VM); añade reproducción y `failed`.
- **US3 (P1)**: depende de US1 (hoja/VM) y Foundational (invalidación); es independiente de US2 en lógica, pero comparte archivos de hoja/VM.
- **US4 (P2)**: depende de US1; añade «Ver todos» y navegación.
- **US5 (P2)**: depende de US1; añade error/reintento/cierre y endurece cancelación.
- **Polish (T045–T047)**: depende de todas las historias deseadas.

### Within Each User Story

- Tests primero y en rojo (Red), luego implementación hasta verde (Green).
- En cada fase, modelos/estado antes que UI/wiring; archivos distintos pueden ir en paralelo.
- No se modifica el contrato de cola (`SetCurrentEpisodeBody`/`QueueRepo`) ni la ficha existente.

### Parallel Opportunities

- T001 puede ejecutarse en paralelo con la lectura de setup inicial.
- T002 y T003 son tests en archivos distintos; pueden escribirse en paralelo antes de T004/T005.
- US1: T007, T008, T009, T010 en paralelo (archivos distintos); T011, T012, T013 en paralelo; T006 puede escribirse en paralelo con los tests UI.
- US2: T018, T019, T020 en paralelo (archivos distintos).
- US3: T025, T026, T027 en paralelo.
- US4: T032 y T033 en paralelo.
- US5: T038, T039 y T040 en paralelo.
- Polish: T045, T046 y T047 en paralelo (verificaciones con archivos independientes, salvo que los gates se ejecuten tras los cambios).

## Parallel Example: User Story 1

```bash
# Tests en rojo (archivos distintos):
Task: "T007 Extender DiscoverContentTest con toque tarjeta/título vs Suscribirse"
Task: "T008 Extender TopChartsSectionTest con toque ranking vs Suscribirse"
Task: "T009 Crear PodcastPreviewSheetTest (Loading/Ready/máx 10/filas)"
Task: "T010 Crear PodcastPreviewFlowTest (tarjeta→hoja→cierre)"

# Implementación base en paralelo (archivos distintos):
Task: "T011 PodcastSearchRow clicable con onOpen y testTag"
Task: "T012 DiscoverContent.onOpenPreview"
Task: "T013 TopChartsSection.onPreview"
```

## Implementation Strategy

### MVP First (User Story 1)

1. Completar Phase 1 Setup y Phase 2 Foundational.
2. Implementar US1 (T006–T017): abrir hoja desde tarjeta/título, carga, metadatos, máximo 10 episodios y cierre básico.
3. **STOP and VALIDATE**: ejecutar T017 y validar con `quickstart.md` escenario 1.
4. Continuar con US2–US5 en orden de prioridad.

### Incremental Delivery

- **US1**: previsualización navegable y contenida (MVP).
- **US2**: reproducción/pausa/reintento con reproductor y cola existentes.
- **US3**: suscripción desde la hoja con invalidación de suscripciones e inicio.
- **US4**: «Ver todos» hacia la ficha existente.
- **US5**: estados de error con reintento/cierre accesible y respuestas tardías seguras.
- **Polish**: restricciones duras + gates + quickstart.

## Notes

- [P] = archivos diferentes y sin dependencias pendientes.
- Las pruebas de UI usan contenido/estado sin Hilt ni red; las unitarias cubren ViewModel/repos con MockK y corrutinas test.
- Mantener los textos/etiquetas del contrato (`contracts/podcast-preview.md` §5) sincronizados entre UI y tests.
- No añadir dependencias, módulos, endpoints, DTOs ni campos nuevos.
- Implementación validada: `assembleDebug`, `testDebugUnitTest`, `detekt ktlintCheck lintDebug` y tests instrumentados de Descubrir/previsualización en `Medium_Phone_API_37.0` en verde; revisión visual en emulador por el usuario (2026-12-17).
