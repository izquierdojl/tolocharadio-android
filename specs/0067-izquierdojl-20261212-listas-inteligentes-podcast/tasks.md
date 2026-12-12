# Tasks: Listas inteligentes de podcast

**Input**: Design documents from `/specs/0067-izquierdojl-20261212-listas-inteligentes-podcast/`

**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/

**Tests**: Obligatorios (constitución III y SC-002 de la spec: 100 % de la aceptación
US1–US3 cubierta). Regla Red-Green: cada test se escribe primero y debe fallar antes
de su implementación.

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., US1, US2, US3)
- Include exact file paths in descriptions

## Path Conventions

- **MAIN**: `app/src/main/java/com/izquierdojl/tolocharadio/`
- **TEST**: `app/src/test/java/com/izquierdojl/tolocharadio/`
- **ATEST**: `app/src/androidTest/java/com/izquierdojl/tolocharadio/`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Línea base verde y forma exacta del contrato en el servidor real antes de tocar código.

- [X] T001 Ejecutar `./gradlew assembleDebug testDebugUnitTest detekt ktlintCheck lintDebug` en la rama `0067-izquierdojl-20261212-listas-inteligentes-podcast` y anotar los fallos preexistentes (si los hay) para no atribuirlos a esta feature — **BUILD SUCCESSFUL sin fallos preexistentes (2026-12-12, mayormente UP-TO-DATE)**
- [X] T002 [P] Verificar contra el servidor v0.49.0 accesible (o su OpenAPI) la forma exacta de `POST /podcasts/lists/preview` (envoltura `{preview}` o cuerpo plano), de `kind`/`rules` en summary/detail y del 400 al cambiar `kind`, y dejarlo anotado en la tarea de implementación T009/T016 que corresponda (contrato en [contracts/api-listas-inteligentes.md](contracts/api-listas-inteligentes.md)) — **sin instancia configurada en `local.properties` (solo SDK/firma): se implementa según el contrato del prompt (cuerpo plano `{totalCount,limit,items}`); reverificar contra servidor real en T036**

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: DTOs, capacidad, caché v11, errores y reglas de dominio que bloquean a las tres historias.

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

### Tests first (Red)

- [X] T003 [P] Ampliar `TEST/data/remote/dto/PodcastCapabilitiesDtoTest.kt`: `podcastSmartLists` presente/ausente en `/config`, helper exige `podcasts && podcastSmartLists`, y `PodcastCapabilities.smartLists` en `TEST/data/repo/SystemRepoTest.kt` (data-model.md `PodcastCapabilities.smartLists`, research D1)
- [X] T004 [P] Ampliar `TEST/data/remote/dto/PodcastListDtosTest.kt` con los ejemplos de [contracts/api-listas-inteligentes.md](contracts/api-listas-inteligentes.md): summary/detail sin `kind`/`rules` ⇒ `PodcastListSummary.kind="manual"` y `PodcastListSummary.rules=null` (FR-010); con `kind="smart"` y `SmartListRules` completo; decodificación de `PodcastListPreview` con `totalCount > limit` y 200 `PodcastListPreview.items`, asertando explícitamente `PodcastListPreview.totalCount` (antes del limit) y `PodcastListPreview.limit` (el aplicado); **serialización del envío de reglas con el objeto completo** (todos los campos, incluidos los default, research D2) para `SmartListRules`
- [X] T005 [P] Crear `ATEST/data/local/PodcastListsSmartMigrationTest.kt` siguiendo el patrón de los tests de migración existentes: base v10 con una fila manual; tras `MIGRATION_10_11` la fila se conserva con `podcast_lists_cache.kind="manual"` y `podcast_lists_cache.rulesJson=null` (data-model.md `CachedPodcastList.kind`, `CachedPodcastList.rulesJson`)
- [X] T006 [P] Ampliar `TEST/domain/podcasts/PodcastListErrorsTest.kt`: `LIST_SMART_READONLY` y `PODCASTS_DISABLED` producen su texto en español sin volcar el `message` del servidor, y `VALIDATION_ERROR` produce el texto genérico nuevo (actualizar la expectativa de 0065 que ataba el mensaje a nombre/descripción; FR-009, research D7)
- [X] T007 [P] Crear `TEST/domain/podcasts/SmartListRulesValidatorTest.kt`: rangos de `SmartListRules.podcastIds` (≤200), `SmartListRules.categories` (≤20, 1–80, parseo por comas con trim y descarte de vacíos), `SmartListRules.q` (≤200), `SmartListRules.publishedWithinDays` (1–365), `SmartListRules.minDurationSec`/`SmartListRules.maxDurationSec` (≥0, min≤max, conversión minutos→segundos desde la UI), `SmartListRules.seasonNumber` (>0), `SmartListRules.limit` (1..200), `SmartListRules.version=1`, `SmartListRules.subscribedOnly` (default true y se conserva tal cual aunque haya `podcastIds`), `SmartListRules.status` (solo all|unplayed|in_progress|completed), `SmartListRules.favoritesOnly` y `SmartListRules.sort` (solo recent|oldest|title|duration_desc|duration_asc); plantillas «Novedades de la semana» (`publishedWithinDays=7`, `sort=recent`) y «Sin escuchar» (solo `status=unplayed` sobre defaults) precargando exactamente el data-model.md
- [X] T008 [P] Crear `TEST/domain/podcasts/SmartListRulesSummaryTest.kt`: `SmartListRulesSummary` genera las partes legibles en español por cada campo presente (podcasts concretos, suscripciones, categorías, texto, ventana, estado, favoritos, duración, temporada, orden, límite), lista vacía sin reglas y resumen estable para el mismo objeto (FR-002, research D8)

### Implementation

- [X] T009 Añadir en `MAIN/data/remote/dto/PodcastListDtos.kt` la definición completa de `SmartListRules` con los defaults y la validación de campos de data-model.md: `SmartListRules.version`, `SmartListRules.subscribedOnly`, `SmartListRules.podcastIds`, `SmartListRules.categories`, `SmartListRules.q`, `SmartListRules.publishedWithinDays`, `SmartListRules.status`, `SmartListRules.favoritesOnly`, `SmartListRules.minDurationSec`, `SmartListRules.maxDurationSec`, `SmartListRules.seasonNumber`, `SmartListRules.sort` (status/sort como `String` con constantes de contrato, research D2) y `SmartListRules.limit`; añadir `PodcastListSummary.kind`, `PodcastListSummary.rules` y propagar el existente `PodcastListSummary.containsEpisode`, `PodcastList.kind` y `PodcastList.rules` (con defaults tolerantes: `kind="manual"`, `rules=null`), propagación en `PodcastList.toSummary()`, y `PodcastListPreview` con `PodcastListPreview.totalCount`, `PodcastListPreview.limit` y `PodcastListPreview.items` más su envoltura según T002; garantizar el envío completo con `@EncodeDefault` (o la alternativa de T004) quedando en verde el test T004 (research D2)
- [X] T010 Añadir `podcastSmartLists` a `PodcastFeaturesDto` y `AppConfigDto.podcastSmartListsEnabled()` en `MAIN/data/remote/dto/AuthDtos.kt`, y `PodcastCapabilities.smartLists` poblado en `MAIN/data/repo/SystemRepo.kt` (research D1)
- [X] T011 Añadir `kind` y `rulesJson` a `CachedPodcastList` y `MIGRATION_10_11` en `MAIN/data/local/PodcastListsCache.kt`; subir `version = 11` en `MAIN/data/local/TolochaDb.kt` y registrar la migración en `MAIN/di/StorageModule.kt` (data-model.md `CachedPodcastList.kind`, `CachedPodcastList.rulesJson`; research D3)
- [X] T012 [P] Ampliar `MAIN/domain/podcasts/PodcastListErrors.kt`: entradas `LIST_SMART_READONLY` y `PODCASTS_DISABLED`, y texto genérico de `VALIDATION_ERROR` válido para nombre/descripción y para reglas (research D7)
- [X] T013 [P] Crear `MAIN/domain/podcasts/SmartListRulesValidation.kt` con la validación espejo (solo UX; el servidor manda), el parseo de categorías por comas, la conversión minutos→segundos y las dos plantillas precargadas de data-model.md, con KDoc
- [X] T014 [P] Crear `MAIN/domain/podcasts/SmartListRulesSummary.kt` con la función pura de resumen legible de `SmartListRules` (research D8)
- [X] T015 Ampliar los bodies en `MAIN/data/remote/api/PodcastsApi.kt`: `CreateListBody(name, description?, kind?, rules?)`, `UpdateListBody(name?, description?, rules?)` y nuevo `PreviewListBody(rules)` con `@POST("podcasts/lists/preview") previewList(...)` (contrato completo en [contracts/api-listas-inteligentes.md](contracts/api-listas-inteligentes.md))
- [X] T016 Ampliar `MAIN/data/repo/PodcastListsRepo.kt`: persistir `kind`/`rulesJson` en la caché (regla D3: smart siempre con `itemsJson=null`, manual como hoy), `toSummary()` desde caché con kind/rules, `createSmart(name, description, rules)` y `updateSmartRules(id, rules)` junto a los `create`/`update` manuales existentes sin cambiar su firma, `preview(rules)`, y detalle offline de smart sin servir episodios cacheados (research D3, D7)

**Checkpoint**: Foundation ready - T003–T008 en verde; los DTOs toleran servidores antiguos y la caché v11 conserva las listas manuales.

---

## Phase 3: User Story 1 - Crear una lista inteligente con vista previa (Priority: P1) 🎯 MVP

**Goal**: El usuario crea su primera lista inteligente desde una plantilla o a mano, ve la vista previa (total + 10 primeros) antes de guardar y la lista aparece en el índice con distintivo y resumen.

**Independent Test**: Con `podcastSmartLists=true`, elegir «Novedades de la semana» y un podcast suscrito: la preview muestra el total correcto, Guardar solo se habilita con preview fresca, y al guardar la lista aparece en el listado.

### Tests for User Story 1 ⚠️

> **NOTE: Write these tests FIRST, ensure they FAIL before implementation**

- [X] T017 [P] [US1] Crear `TEST/feature/podcasts/lists/SmartListEditorViewModelTest.kt` (MockK + Turbine + TestScope): las plantillas precargan `SmartListRules` de T007; al cambiar reglas la preview se llama tras debounce de 400 ms una sola vez (avance de tiempo virtual); Guardar deshabilitado mientras hay debounce/preview en vuelo, con preview en error (400) y con preview obsoleta tras un nuevo cambio, y habilitado solo con preview OK de las reglas actuales (clarification FR-005); el estado expone `totalCount` y como máximo 10 episodios con el resto «+N más»; el buscador filtra suscripciones sin acentos reusando el caso de uso existente, el desplegable se acota a 8 + «y N más», los chips no suscritos preexistentes se conservan como fallback extraíble con aviso «se incluyen aunque no estén suscritos», y la duración en minutos llega en segundos a `SmartListRules.minDurationSec`/`SmartListRules.maxDurationSec`; al guardar se invoca la creación smart con `kind="smart"` y el objeto completo (data-model.md `SmartListRules`)
- [X] T018 [P] [US1] Ampliar `TEST/feature/podcasts/lists/PodcastListsViewModelTest.kt`: con `PodcastCapabilities.smartLists=true` el estado ofrece crear lista inteligente y las filas smart traen distintivo + resumen (`SmartListRulesSummary`) además de `PodcastListSummary.episodeCount`; con el flag false/ausente no se ofrece smart y el flujo manual queda idéntico a 0065
- [X] T019 [P] [US1] Crear `ATEST/feature/podcasts/lists/SmartListEditorScreenTest.kt` (flujo crítico, constitución III): desde el índice, «+» → «Lista inteligente» → plantilla «Novedades de la semana» → buscar y añadir un podcast → la preview muestra el total y los primeros 10 episodios antes de guardar (SC-001); con reglas inválidas el botón Guardar está deshabilitado y se ve el mensaje — **ejecutado en emulador (T035)**

### Implementation for User Story 1

- [X] T020 [US1] Crear `MAIN/feature/podcasts/lists/SmartListEditorViewModel.kt` (`@HiltViewModel`, sin `Context`): borrador `StateFlow<SmartListRules>`, observación con `debounce(400).distinctUntilChanged().flatMapLatest { repo.preview(it) }` guardando las reglas de cada preview para la frescura, validación espejo de T013, buscador sobre `PodcastSubscriptionsRepo` (suscripciones, filtro sin acentos existente, acotado a 8), chips seleccionados con fallback no suscrito, y `save()` de crear que deshabilita Guardar salvo preview OK y fresca (research D4, D5)
- [X] T021 [US1] Crear `MAIN/feature/podcasts/lists/SmartListEditorScreen.kt`: nombre/descripción, selector de plantilla, ámbito `subscribedOnly`, buscador de podcasts con desplegable acotado y chips extraíbles siempre visibles (aviso de no suscritos si aplica), categorías por comas, texto en título, ventana en días, estado, favoritos, duración en minutos, temporada, orden y límite; preview con `totalCount`, primeros 10 episodios y «+N más»; `testTag`s nuevos en `MAIN/core/ui/components/TolochaTestTags.kt`
- [X] T022 [US1] Registrar en `MAIN/core/ui/navigation/Routes.kt` la ruta `PODCAST_SMART_LIST_NEW = "podcasts/lists/smart/new"`, añadirla a `PODCAST_ROUTES` en `MAIN/core/ui/navigation/BottomDest.kt` (con «Listas» seleccionada) y el `composable` en `MAIN/core/ui/navigation/TolochaNavGraph.kt` abriendo `SmartListEditorScreen` en modo crear
- [X] T023 [US1] Ampliar `MAIN/feature/podcasts/lists/PodcastListsViewModel.kt` con el flag `smartLists` (desde `SystemRepo.podcastCapabilities()`) y `MAIN/feature/podcasts/lists/PodcastListsScreen.kt`: el «+» abre chooser Manual/Inteligente solo con flag (sin flag, diálogo manual actual sin cambios), navegación al editor smart, y cada fila con `kind="smart"` muestra chip «Inteligente» + resumen de `SmartListRulesSummary` + `PodcastListSummary.episodeCount`; las manuales intactas

**Checkpoint**: At this point, User Story 1 should be fully functional and testable independently. STOP and VALIDATE with T019 and quickstart.md escenario 1.

---

## Phase 4: User Story 2 - Ver y reproducir listas inteligentes (Priority: P1)

**Goal**: Abrir una smart muestra sus episodios evaluados ahora (solo lectura, resumen visible) y reproducirla llena la cola desde el primer pendiente sin modificarla.

**Independent Test**: Con una smart creada desde la web, abrirla en Android muestra el contenido actual tras sort+limit y reproducir suena el primer pendiente; una vacía muestra el estado vacío diferenciado con Reproducir deshabilitado.

### Tests for User Story 2 ⚠️

- [X] T024 [P] [US2] Ampliar `TEST/feature/podcasts/lists/PodcastListDetailViewModelTest.kt`: con `PodcastList.kind="smart"` el estado no expone quitar/reordenar ni editar nombre/descripción; `play()` publica la cola devuelta y arranca el primer pendiente igual que en manuales; con `PodcastList.items` vacía Reproducir queda deshabilitado y no se llama a play (`LIST_EMPTY`); recargar (`load()`) refleja episodios nuevos con la misma `PodcastListSummary.revision` (sin caché por revisión); `LIST_NOT_FOUND` sale del detalle como en manuales
- [X] T025 [P] [US2] Crear `ATEST/feature/podcasts/lists/PodcastListDetailSmartTest.kt`: el detalle smart no muestra «Quitar de la lista» ni asa de arrastre, muestra el resumen de reglas y el estado vacío «Sin episodios ahora — ninguna regla coincide ahora mismo» cuando no hay resultados — **ejecutado en emulador (T035); la solo-lectura se verifica en T024**

### Implementation for User Story 2

- [X] T026 [US2] Ramificar `MAIN/feature/podcasts/lists/PodcastListDetailViewModel.kt` por `PodcastList.kind`: en smart se suprimen `remove`/`move`/`commitOrder`/edición de nombre-descripción (editar abre el editor smart, tarea T034), `PodcastList.items` se muestra tal cual llega del servidor evaluado, `play()` y `delete()` se reutilizan sin cambio, y `load()` siempre pide detalle fresco al servidor
- [X] T027 [US2] Ramificar `MAIN/feature/podcasts/lists/PodcastListDetailScreen.kt` por `kind`: cabecera con resumen de reglas (`SmartListRulesSummary`), sin acciones de quitar/reordenar en smart, `EmptyState` diferenciado y Reproducir deshabilitado si no hay ítems, pull-to-refresh (Material 3) que llama a `load()`, y recarga en `ON_RESUME` sin duplicar la carga inicial

**Checkpoint**: At this point, User Stories 1 AND 2 should both work independently (validar con quickstart.md escenarios 4 y 5).

---

## Phase 5: User Story 3 - Editar reglas y compatibilidad con servidores antiguos (Priority: P2)

**Goal**: Ajustar solo las reglas de una smart conservando id y subiendo la revisión solo si cambian de verdad; con un servidor viejo la app oculta lo smart y «Añadir a lista» solo ofrece manuales.

**Independent Test**: Editar las reglas de una smart cambia su contenido y conserva el id; contra un servidor sin `kind`/`rules` ninguna lista se ofrece como smart; «Añadir a lista» no enumera smart.

### Tests for User Story 3 ⚠️

- [X] T028 [P] [US3] Ampliar `TEST/feature/podcasts/lists/AddToListViewModelTest.kt`: las filas solo incluyen `PodcastListSummary.kind="manual"` tanto en la respuesta online como en la caché offline (conservando `PodcastListSummary.containsEpisode` de la respuesta con `?episodeId=` en las filas manuales), y alternar/crear sigue funcionando solo sobre manuales (FR-008)
- [X] T029 [P] [US3] Ampliar `TEST/feature/podcasts/lists/SmartListEditorViewModelTest.kt` (modo edición): una smart existente precarga `SmartListRules` y muestra nombre/descripción en solo lectura; guardar envía solo `rules` (sin `kind` ni nombre/descripción) y conserva el id; un 400 deja el detalle sin cambios y muestra el mensaje; la respuesta recargada sustituye el estado (la subida de `revision` la decide el servidor)
- [X] T030 [P] [US3] Ampliar `TEST/data/repo/PodcastListsRepoTest.kt`: `updateSmartRules` y `preview` propagan los errores codificados; `create` manual sigue enviando el body de 0065 (regresión); una respuesta sin `kind`/`rules` se trata como manual en `load`/`detail`/`listsFor` (FR-010); la caché de una smart nunca conserva `itemsJson` entre cargas aunque la `revision` no cambie (research D3)

### Implementation for User Story 3

- [X] T031 [US3] Filtrar `kind="manual"` en `PodcastListsRepo.listsFor(episodeId)` (ruta online y ruta offline desde caché) y, defensivamente, al construir las filas en `MAIN/feature/podcasts/lists/AddToListViewModel.kt` (FR-008)
- [X] T032 [US3] Añadir el modo edición al editor: ruta `PODCAST_SMART_LIST_EDIT = "podcasts/lists/{listId}/smart-edit"` en `MAIN/core/ui/navigation/Routes.kt`, helper `podcastSmartListEdit(listId)` junto al existente `podcastListDetail` en el mismo fichero, registro en `PODCAST_ROUTES` de `MAIN/core/ui/navigation/BottomDest.kt` y `composable` en `MAIN/core/ui/navigation/TolochaNavGraph.kt`; `SmartListEditorViewModel` con `listId != 0` carga el detalle, precarga `PodcastList.rules` y guarda con `updateSmartRules`, y `SmartListEditorScreen` bloquea los campos nombre/descripción en ese modo
- [X] T033 [US3] Ramificar la acción Editar en `MAIN/feature/podcasts/lists/PodcastListDetailScreen.kt` (y el menú del índice en `PodcastListsScreen.kt` si aplica): smart abre `Routes.podcastSmartListEdit(listId)`, manual abre el `ListEditDialog` actual sin cambios

**Checkpoint**: All user stories should now be independently functional (validar con quickstart.md escenarios 6, 7 y 8).

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: Gates, regresión manual completa y validación manual guiada.

- [X] T034 Ejecutar `./gradlew assembleDebug testDebugUnitTest detekt ktlintCheck lintDebug` y corregir todo lo que introduzca esta feature (sin enmascarar fallos preexistentes anotados en T001)
- [X] T035 [P] Ejecutar `./gradlew connectedDebugAndroidTest` en emulador/dispositivo cubriendo T019 y T025, y confirmar en la suite existente de listas (repo, ViewModels, `AddToListSheet`) que no hay regresiones manuales: crear, añadir/quitar, reordenar con revisión, reproducir y favoritos (SC-003) — **ejecutado en emulador Medium_Phone_API_37 (API 37) clase a clase: SmartListEditorScreenTest, PodcastListDetailSmartTest, PodcastListsSmartMigrationTest, PodcastListsMigrationTest, DownloadsMigrationTest, FavoritesMigrationTest, AddToListSheetTest y PodcastListsPerformanceTest en verde; suite instrumentada completa no ejecutada**
- [X] T036 Recorrer los escenarios 1–11 de [quickstart.md](quickstart.md) en dispositivo/emulador contra un servidor v0.49.0 real (incluido modo avión, servidor antiguo sin `podcastSmartLists`, creación de la primera lista desde plantilla cronometrada hasta la vista previa < 2 min — SC-001 — y búsqueda con 200 suscripciones cronometrada < 30 s — SC-004) y anotar el resultado y los tiempos de cada uno — verificado manualmente en emulador por el usuario (2026-12-12), contra https://radio.jlizquierdo.com (v0.49.0, `podcastSmartLists=true`)
- [X] T037 [P] Revisar si el catálogo de endpoints de listas de `.specify/memory/constitution.md` debe ampliarse con `kind`/`rules`/`preview`; si aplica, hacerlo como enmienda separada según el procedimiento de gobernanza (no editar a mano en esta feature)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies - can start immediately
- **Foundational (Phase 2)**: Depends on Setup completion - BLOCKS all user stories
- **User Stories (Phase 3+)**: All depend on Foundational phase completion
  - User stories can then proceed in parallel (if staffed)
  - Recommended order: US1 (MVP) → US2 → US3, because US2/US3 reuse the editor and detail branches built for US1
- **Polish (Final Phase)**: Depends on all desired user stories being complete

### User Story Dependencies

- **User Story 1 (P1)**: Can start after Foundational (Phase 2) - No dependencies on other stories; delivers the MVP (crear + preview + aparecer en el índice)
- **User Story 2 (P1)**: Can start after Foundational; independently testable with a smart created from the web/API, but its detail branch reuses the `kind` plumbing from Phase 2
- **User Story 3 (P2)**: Depends on US1's editor screen/ViewModel to add the edit mode (T032); its filtering/compat tests (T028, T030) are independent

### Within Each User Story

- Tests (if included) MUST be written and FAIL before implementation
- Models before services
- Services before endpoints
- Core implementation before integration
- Story complete before moving to next priority

### Parallel Opportunities

- All Setup tasks marked [P] can run in parallel
- All Foundational tasks marked [P] can run in parallel (within Phase 2); implementations T012–T014 are parallel once their tests exist; T009/T010/T011/T015/T016 are sequential by file (DTOs → caché/API → repo)
- Once Foundational phase completes, all user stories can start in parallel (if team capacity allows)
- All tests for a user story marked [P] can run in parallel
- Models within a story marked [P] can run in parallel
- Different user stories can be worked on in parallel by different team members

---

## Parallel Example: User Story 1

```bash
# Launch all tests for User Story 1 together (if tests requested):
Task: "Crear SmartListEditorViewModelTest.kt (T017)"
Task: "Ampliar PodcastListsViewModelTest.kt flag smartLists (T018)"
Task: "Crear SmartListEditorScreenTest.kt flujo crítico (T019)"

# Launch all models for User Story 1 together:
Task: "Crear SmartListEditorViewModel.kt (T020)"
Task: "Crear SmartListEditorScreen.kt (T021)"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup
2. Complete Phase 2: Foundational (CRITICAL - blocks all stories)
3. Complete Phase 3: User Story 1
4. **STOP and VALIDATE**: Test User Story 1 independently
5. Deploy/demo if ready

### Incremental Delivery

1. Complete Setup + Foundational → Foundation ready
2. Add User Story 1 → Test independently → Deploy/Demo (MVP!)
3. Add User Story 2 → Test independently → Deploy/Demo
4. Add User Story 3 → Test independently → Deploy/Demo
5. Each story adds value without breaking previous stories

### Parallel Team Strategy

With multiple developers:

1. Team completes Setup + Foundational together
2. Once Foundational is done:
   - Developer A: User Story 1
   - Developer B: User Story 2
   - Developer C: User Story 3
3. Stories complete and integrate independently

---

## Notes

- [P] tasks = different files, no dependencies
- [Story] label maps task to specific user story for traceability
- Each user story should be independently completable and testable
- Verify tests fail before implementing
- Commit after each task or logical group — **solo con petición explícita del usuario** (regla del repo)
- Stop at any checkpoint to validate story independently
- Avoid: vague tasks, same file conflicts, cross-story dependencies that break independence
- Every constrained field of data-model.md is cited by its exact `Entity.field` in at least one implementing task above (verified in the 0067 analyze pass): `SmartListRules.version`/`SmartListRules.subscribedOnly`/`SmartListRules.podcastIds`/`SmartListRules.categories`/`SmartListRules.q`/`SmartListRules.publishedWithinDays`/`SmartListRules.status`/`SmartListRules.favoritesOnly`/`SmartListRules.minDurationSec`/`SmartListRules.maxDurationSec`/`SmartListRules.seasonNumber`/`SmartListRules.sort`/`SmartListRules.limit` (T007, T009; duration also T017), `PodcastListSummary.kind`/`PodcastListSummary.rules`/`PodcastListSummary.containsEpisode`/`PodcastListSummary.episodeCount` (T004, T018, T023, T028), `PodcastList.kind`/`PodcastList.rules`/`PodcastList.items` (T024, T026, T032), `PodcastListPreview.totalCount`/`PodcastListPreview.items`/`PodcastListPreview.limit` (T004, T017), `CachedPodcastList.kind`/`CachedPodcastList.rulesJson` (T005, T011, T030), `PodcastCapabilities.smartLists` (T003, T010, T018)
