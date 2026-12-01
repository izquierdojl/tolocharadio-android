# Tasks: episodio en reproducción sincronizado

**Input**: Design documents from `/specs/0063-izquierdojl-20261201-sync-episodio-reproduccion/`

**Prerequisites**: `plan.md`, `spec.md`, `research.md`, `data-model.md`, `contracts/current-episode.md`

**Tests**: obligatorios para `domain`, `data` y `ViewModel` (constitución III,
Red-Green): cada tarea de test se escribe antes de su implementación y debe
fallar (o no compilar) antes de ella.

## Format: `[ID] [P?] [Story] Description`

## Path Conventions

`M/` = `app/src/main/java/com/izquierdojl/tolocharadio/`,
`T/` = `app/src/test/java/com/izquierdojl/tolocharadio/`,
`A/` = `app/src/androidTest/java/com/izquierdojl/tolocharadio/`.

---

## Phase 1: Setup

- [X] T001 Verificar la línea base: `./gradlew testDebugUnitTest` y `./gradlew detekt ktlintCheck lintDebug` en verde antes de tocar código.

---

## Phase 2: Foundational (Blocking Prerequisites)

**Contrato y datos**

- [X] T002 [P] Tests de serialización de `PodcastQueue.current` (ausente = `null`), `PodcastQueueCurrent` y `SetCurrentEpisodeBody` (`data-model.md PodcastQueue.current`, `PodcastQueueCurrent.revision`, `PodcastQueueCurrent.current`, `SetCurrentEpisodeBody.episodeId`) en `T/data/remote/dto/PodcastDtosTest.kt`.
- [X] T003 [P] Tests de `QueueRepo`: publica `current`, `loadCurrent`, `setCurrent`, `releaseCurrent`, `clear` sin parámetro, `reorder` solo con `items` (409 recarga) y `reset` (`data-model.md QueueState.current`) en `T/data/repo/QueueRepoTest.kt`.
- [X] T004 [P] Test de `ProgressRepo.keepalive` devolviendo el progreso con `updatedAt` en `T/data/repo/ProgressRepoTest.kt`.
- [X] T005 Añadir DTO (`data-model.md PodcastQueue.current`, `PodcastQueueCurrent.revision`, `PodcastQueueCurrent.current`, `SetCurrentEpisodeBody.episodeId`) y endpoints en `M/data/remote/dto/PodcastDtos.kt` y `M/data/remote/api/PodcastsApi.kt` (contrato `contracts/current-episode.md`).
- [X] T006 Implementar cambios de `M/data/repo/QueueRepo.kt` (`data-model.md QueueState.current`) y `M/data/repo/ProgressRepo.kt` para que pasen T002–T004.

**Piezas de dominio**

- [X] T007 [P] Tests de `ListenSession`: sin cambios no hay envío; nace confirmado; envío fallido se reintenta; regreso a la posición confirmada con otro envío en vuelo; finalización aunque no cambie la posición; guarda el último `updatedAt` (`data-model.md ListenSession.confirmed`, `ListenSession.knownProgressUpdatedAt`) en `T/domain/podcasts/ListenSessionTest.kt`.
- [X] T008 [P] Tests de `EpisodeWriteQueue`: orden FIFO, `pending`, `awaitIdle`, un fallo no rompe la cadena, `cancelAll` en `T/domain/podcasts/EpisodeWriteQueueTest.kt`.
- [X] T009 [P] Tests del controlador: `cue` suelta la fuente anterior y no carga nada; `seekTo`/`skip`/`setRate`/`positionMs`/`isEpisodeActive` en `Cued`; `stop` desde `Cued` no toca el engine; reanudación, pausa y parada externas; recuperación desde `Error` (`data-model.md EpisodePlaybackController.State`) en `T/domain/podcasts/EpisodePlaybackControllerTest.kt`.
- [X] T010 Implementar `M/domain/podcasts/ListenSession.kt` (`data-model.md ListenSession.confirmed`, `ListenSession.knownProgressUpdatedAt`) y `M/domain/podcasts/EpisodeWriteQueue.kt` (T007, T008).
- [X] T011 Implementar (`data-model.md EpisodePlaybackController.State`) `Cued`, `cue`, `discardFinished`, `StoppedExternally` y el manejo de `playWhenReady`/`isPlaying`/`STATE_IDLE` en `M/domain/podcasts/EpisodePlaybackController.kt`; añadir `Cued` al `when` de `M/feature/player/HeadsetControlsController.kt` (T009).
- [X] T012 Crear puertos `M/domain/podcasts/RadioOccupancy.kt` y `M/domain/servers/ActiveAccountListener.kt`, implementar `RadioOccupancy` en `M/feature/player/ActiveStationHolder.kt` y los bindings en `M/di/EpisodeSessionModule.kt` (`data-model.md RadioOccupancy`, `ActiveAccountListener`).

**Checkpoint**: contrato, repos, sesión y estado `Cued` listos.

---

## Phase 3: User Story 1 - Continuar en el móvil (P1) 🎯 MVP

**Independent Test**: con un `current` en 720 s y reproductor vacío, la consulta
deja el episodio en pausa en 12:00 sin pedir URL ni informar progreso; play continúa.

- [X] T013 [P] [US1] Tests de `restorePositionSec` (exacta en los primeros 5 s y últimos 30 s; 0 solo si >= duración) y de `decide` con reproductor vacío en `T/domain/podcasts/CurrentEpisodeSyncPolicyTest.kt`.
- [X] T014 [US1] Tests del coordinador (restauración): carga en `Cued`, sin resolver fuente, sin progreso ni publicación; play resuelve y continúa desde la posición mostrada; buscar en `Cued` guarda la posición; tocar el mismo episodio en una lista lo reanuda; fallo al resolver lo deja en `Cued` con mensaje; las listas siguen usando `resumePositionSec`; tomar el reproductor libera la radio, en `T/domain/podcasts/EpisodeSessionCoordinatorTest.kt`.
- [X] T015 [US1] Implementar `restorePositionSec` y la política en `M/domain/podcasts/CurrentEpisodeSyncPolicy.kt` (`data-model.md PlayerSnapshot`, `SyncAction`) (T013).
- [X] T016 [US1] Implementar `play`, `resume`, `toggle`, `seekTo`, `restore` y `LoadedEpisode` en `M/domain/podcasts/EpisodeSessionCoordinator.kt` migrando la orquestación del ViewModel (`data-model.md LoadedEpisode`) (T014).
- [X] T017 [US1] Reescribir los tests de `T/feature/podcasts/EpisodePlayerViewModelTest.kt` contra el coordinador (UI en `Cued`, `Error`, recuperación, saltos en `Cued`, velocidad) y adelgazar `M/feature/podcasts/EpisodePlayerViewModel.kt`.

---

## Phase 4: User Story 2 - Publicar sin pisar (P1)

**Independent Test**: reproducir desde cualquier origen registra el actual en
orden; pausar o restaurar y pasar a segundo plano no envía nada.

- [X] T018 [P] [US2] Tests de `CurrentEpisodePublisher`: `PUT` encadenados en orden; 404 `EPISODE_NOT_FOUND` ignorado; 404 distinto marca `UNSUPPORTED` y deja de enviar; fallo transitorio pide reintento (`data-model.md CurrentEpisodeSupport`) en `T/domain/podcasts/CurrentEpisodePublisherTest.kt`.
- [X] T019 [US2] Tests del coordinador (publicación y progreso): publica al iniciar y al reanudar desde mandos externos; pausar no publica; reconexión no republica; reintento cada 30 s solo sonando; progreso del anterior antes del `PUT` nuevo; segundo plano en pausa o restaurado no envía; envío fallido se reintenta; pausa y salto externos guardan posición, en `T/domain/podcasts/EpisodeSessionCoordinatorTest.kt`.
- [X] T020 [US2] Implementar `M/domain/podcasts/CurrentEpisodePublisher.kt` (`data-model.md CurrentEpisodeSupport`), registrando los fallos sin PII (tag + tipo de error + código) (T018).
- [X] T021 [US2] Implementar en `M/domain/podcasts/EpisodeSessionCoordinator.kt` la observación del controlador, el ticker, `flush`, `onBackground` y la publicación (T019).

---

## Phase 5: User Story 3 - Reproductor parado al día (P2)

**Independent Test**: en pausa y en primer plano, un cambio remoto aparece en <= 30 s;
con audio o radio nada cambia.

- [X] T022 [P] [US3] Tests de `canSync`, `isUnchanged` y `decide` (mismo episodio más reciente/antiguo, otro episodio, `null`) en `T/domain/podcasts/CurrentEpisodeSyncPolicyTest.kt`.
- [X] T023 [US3] Tests de `CurrentEpisodeSynchronizer`: al quedar lista la sesión y cada 30 s; nada en segundo plano; sin audio activo ni emisora; descarta respuesta si cambió el reproductor o hay envíos pendientes; reemplaza, actualiza o vacía sin enviar progreso; fallo de red o de datos del programa no cambia nada; servidor antiguo (404) sin errores y vuelve a funcionar tras 200; sin capacidad de podcasts no consulta; recarga la cola si cambia la revisión, en `T/domain/podcasts/CurrentEpisodeSynchronizerTest.kt`.
- [X] T024 [US3] Implementar `canSync`/`isUnchanged`/`decide` (T022) y `M/domain/podcasts/CurrentEpisodeSynchronizer.kt` (T023), integrándolo en `M/domain/podcasts/EpisodeSessionCoordinator.kt`; registrar los fallos de consulta sin PII (tag + tipo de error + código).
- [X] T025 [US3] Conectar `ON_START`, `ON_RESUME` y `ON_STOP` en `M/core/ui/navigation/TolochaNavGraph.kt` a través de `M/feature/podcasts/EpisodePlayerViewModel.kt`.

---

## Phase 6: User Story 4 - Cerrar frente a parar (P2)

**Independent Test**: radio, temporizador y «Stop» conservan el actual; cerrar lo
libera; cambiar de cuenta vacía sin liberar.

- [X] T026 [US4] Tests del coordinador: `removeFromQueue` del cargado guarda, descarga y hace `DELETE queue/{id}` (otro episodio no se descarga); cerrar envía progreso y `DELETE current` (no en servidor antiguo); radio guarda y no libera; `interrupt` y parada externa dejan `Cued` sin liberar; ninguno llama a `queue.remove` aunque el servidor autocomplete; cambio de cuenta guarda antes, vacía y no libera; fallo no vacía; eliminar el activo suspende la sincronización, en `T/domain/podcasts/EpisodeSessionCoordinatorTest.kt`.
- [X] T027 [P] [US4] Tests de `ServerRepository`: avisa antes y después al activar otro, eliminar el activo y cambiar el email; no avisa al eliminar otro ni al cambiar solo la contraseña; login fallido = `UNCHANGED`, en `T/servers/data/repo/ServerRepositoryTest.kt`.
- [X] T028 [P] [US4] Tests de `PlayerViewModel`: `play` entrega el reproductor a la radio, `stop` interrumpe el episodio y un episodio cargado deja la radio en `Idle`, en `T/feature/player/PlayerViewModelTest.kt`.
- [X] T029 [US4] Implementar `dismiss`, `removeFromQueue`, `interrupt`, `handOverToRadio` y `ActiveAccountListener` en `M/domain/podcasts/EpisodeSessionCoordinator.kt` (T026).
- [X] T030 [US4] Invocar el puerto en `M/data/repo/servers/ServerRepository.kt` (T027).
- [X] T031 [US4] Adaptar `M/feature/player/PlayerViewModel.kt` (T028), el temporizador en `M/core/ui/navigation/TolochaNavGraph.kt` y el «Stop» de la notificación en `M/feature/player/RadioPlaybackService.kt`.

---

## Phase 7: User Story 5 - Fin de episodio (P2)

**Independent Test**: al terminar, suena el primero de la cola devuelta por el `DELETE`.

- [X] T032 [P] [US5] Tests de `nextQueueEpisode(items, endedId)` en `T/domain/podcasts/QueueOrderTest.kt`.
- [X] T033 [US5] Tests del coordinador: `completed=true` → `DELETE` → siguiente de la respuesta (no del estado en memoria) reanudado; sin siguiente o con fallo, reproductor vacío; una acción del usuario durante el avance lo cancela, en `T/domain/podcasts/EpisodeSessionCoordinatorTest.kt`.
- [X] T034 [US5] Implementar el avance en `M/domain/podcasts/EpisodeSessionCoordinator.kt` y `M/domain/podcasts/QueueOrder.kt`; eliminar `NextEpisodeUseCase` de `M/domain/podcasts/EpisodePlaybackUseCases.kt` y `nextAfter` de `M/data/repo/QueueRepo.kt` (T032, T033).

---

## Phase 8: User Story 6 - Vista de cola (P3)

**Independent Test**: cabecera «En reproducción», «A continuación» numerada,
acciones e insignia según `contracts/current-episode.md`.

- [X] T035 [P] [US6] Tests de `QueueViewModel`: `current` en cabecera sin ocultar nada; quitar la cabecera pasa por el coordinador; vaciar conserva `current`; arrastre solo `items`; aviso «Ya está en reproducción», en `T/feature/podcasts/queue/QueueViewModelTest.kt`.
- [X] T036 [P] [US6] Tests de insignia = `items.size` en `T/domain/podcasts/QueueBadgeTest.kt` y `T/feature/podcasts/queue/QueueBadgeViewModelTest.kt`.
- [X] T037 [P] [US6] Tests de `EpisodeActionsViewModel`: aviso «Ya está en reproducción» y recarga de la cola al marcar reproducido, en `T/feature/podcasts/EpisodeActionsViewModelTest.kt`.
- [X] T038 [US6] Tests Compose de cabecera, numeración, estados vacíos y acciones en `A/feature/podcasts/queue/QueueScreenTest.kt`.
- [X] T039 [US6] Implementar `M/feature/podcasts/queue/QueueViewModel.kt`, `QueueBadgeViewModel.kt`, `M/domain/podcasts/QueueBadge.kt` y eliminar `mergeQueueOrder`/`applyQueueOrder` (T035, T036).
- [X] T040 [US6] Implementar la vista en `M/feature/podcasts/queue/QueueScreen.kt`, `QueueNowPlayingCard.kt` y tags en `M/core/ui/components/TolochaTestTags.kt` (T038).
- [X] T041 [US6] Implementar los avisos en `M/feature/podcasts/EpisodeActionsViewModel.kt` y retirar `setPlayingId` de `M/core/ui/navigation/TolochaNavGraph.kt` (T037).

---

## Phase 9: Polish & Cross-Cutting

- [X] T042 [P] Documentar la sincronización en `README.md` y actualizar el KDoc afectado.
- [X] T043 Buscar restos de código muerto (`keepEpisodeId` de cola, `setPlayingId`, `hiddenEpisodeId`) y comprobar que auriculares Next/Previous siguen cubiertos por `T/domain/playback/HeadsetControlPolicyTest.kt`.
- [X] T044 Ejecutar los gates: `./gradlew assembleDebug testDebugUnitTest detekt ktlintCheck lintDebug` y compilar los tests instrumentados (`compileDebugAndroidTestKotlin`); ejecutarlos si hay dispositivo.
- [X] T045 Validar el guion de `quickstart.md` contra una instancia >= 0.45.0 y otra anterior.

## Dependencies & Execution Order

Phase 2 bloquea todo. US1 → US2 → US3/US4/US5 (comparten el coordinador, así que
van en serie) → US6 (solo depende de T006 y de `removeFromQueue` de US4).

## Parallel Opportunities

T002–T004, T007–T009, T013, T018, T022, T027–T028, T032, T035–T037 y T042 tocan
ficheros distintos.

## Implementation Strategy

MVP = Phase 2 + US1 + US2 (restaurar y publicar). Después US3, US4, US5 y US6,
ejecutando los tests tras cada fase. Sin commits hasta que el usuario lo pida.
