# Tasks: Compartir episodios y podcasts

**Input**: `specs/0076-izquierdojl-20261231-compartir-episodio-podcast/` (plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md)

**Tests**: obligatorios en `domain` y `ViewModel` (constitución, principio III). Escribirlos antes y verlos fallar.

Rutas abreviadas: `SRC/` = `app/src/main/java/com/izquierdojl/tolocharadio/`, `TEST/` = `app/src/test/java/com/izquierdojl/tolocharadio/`.

## Phase 1: Setup

Sin tareas: no hay dependencias ni configuración nuevas.

## Phase 2: Foundational

- [X] T001 Escribir en `TEST/domain/podcasts/ShareContentTest.kt` los tests del filtro de enlace de research.md («Filtro del enlace»): nulo, en blanco, mal formado, no http/https, sin host, con usuario, igual a `feedUrl`, mismo host que el servidor (sin distinguir mayúsculas) y casos válidos.
- [X] T002 Crear `SRC/domain/podcasts/ShareContent.kt` con `ShareContent` (`data-model.md`: `ShareContent.kind`, `ShareContent.subject`, `ShareContent.text`) y `publicWebLink(podcast, serverUrl)` hasta que pase T001; solo Kotlin/JVM, con KDoc.
- [X] T003 [P] Crear `SRC/core/ui/components/ShareLocal.kt` con `ShareTarget` (`data-model.md`: `ShareTarget.Episode.episode`, `ShareTarget.Episode.podcast` (puede ser nulo), `ShareTarget.Podcast.podcast`) y `LocalShare` (`staticCompositionLocalOf`, nulo por defecto), siguiendo `AddToListLocal.kt`.

**Checkpoint**: filtro probado y punto de entrada de interfaz definido.

## Phase 3: User Story 1 - Compartir un episodio (P1) 🎯 MVP

**Goal**: compartir un episodio desde su menú de acciones, su ficha y el reproductor.

**Independent Test**: enviar un episodio a una app de mensajería desde los tres puntos; el texto cumple el contrato y el audio sigue.

### Tests

- [X] T004 [US1] Añadir a `TEST/domain/podcasts/ShareContentTest.kt` los casos de episodio de `contracts/share-content.md`, incluidos valores en blanco y títulos largos.
- [X] T005 [P] [US1] Escribir `TEST/domain/podcasts/ResolveSharePodcastUseCaseTest.kt` (research.md, «Programa desconocido o incompleto»): resumen completo sin consultas; `null` o `feedUrl` vacío usa la suscripción en memoria; si no está, `detail`; error o más de 2 s devuelve el resumen recibido o `null`; la cancelación se propaga.
- [X] T006 [P] [US1] Escribir `TEST/feature/podcasts/share/ShareViewModelTest.kt` para episodios: emite un `ShareContent` una sola vez, no incluye el host del servidor activo y una pulsación nueva cancela la anterior.

### Implementation

- [X] T007 [US1] Añadir `buildEpisodeShare(title, podcast, serverUrl)` en `SRC/domain/podcasts/ShareContent.kt` hasta que pase T004.
- [X] T008 [US1] Crear `SRC/domain/podcasts/ResolveSharePodcastUseCase.kt` usando `PodcastSubscriptionsRepo.subscriptions` y `EpisodesRepo.detail`, hasta que pase T005.
- [X] T009 [US1] Crear `SRC/feature/podcasts/share/ShareViewModel.kt` (Hilt): `share(ShareTarget)`, eventos de un solo uso y URL del servidor desde `InstancePrefs.baseUrl`, hasta que pase T006.
- [X] T010 [US1] Crear `SRC/feature/podcasts/share/ShareProvider.kt`: provee `LocalShare`, recoge los eventos y abre el chooser según `contracts/share-content.md`, capturando solo `ActivityNotFoundException`: registrarla (etiqueta y causa, sin el texto compartido) y mostrar el aviso «No se pudo abrir el panel para compartir».
- [X] T011 [US1] Montar `ShareProvider` en `SRC/MainActivity.kt`, envolviendo `AddToListProvider` para que alcance listas, hojas y reproductor.
- [X] T012 [P] [US1] En `SRC/core/ui/components/EpisodeActionsSheet.kt`, añadir la fila «Compartir» (si `LocalShare` no es nulo), que cierra la hoja y comparte; hacer el contenido desplazable.
- [X] T013 [P] [US1] En `SRC/feature/podcasts/sheet/EpisodeSheet.kt`, añadir un icono «Compartir» junto al título, no en la fila de acciones.
- [X] T014 [P] [US1] En `SRC/feature/podcasts/player/EpisodeFullPlayerSheet.kt`, añadir «Compartir» a `EpisodeFullPlayerActions`, pasando `episode` y `ui.podcast`, sin tocar la reproducción. El nuevo parámetro es opcional y nulo por defecto, para no romper `EpisodeFullPlayerSheetTest.kt`.

**Checkpoint**: MVP entregable.

## Phase 4: User Story 2 - Compartir un podcast (P2)

**Goal**: compartir un programa desde su ficha y desde la vista previa.

**Independent Test**: compartir desde ambas pantallas, en la vista previa sin suscribirse.

### Tests

- [X] T015 [US2] Añadir a `TEST/domain/podcasts/ShareContentTest.kt` los casos de podcast de `contracts/share-content.md`.
- [X] T016 [P] [US2] Añadir a `TEST/feature/podcasts/share/ShareViewModelTest.kt` el caso `ShareTarget.Podcast`.

### Implementation

- [X] T017 [US2] Añadir `buildPodcastShare(podcast, serverUrl)` en `SRC/domain/podcasts/ShareContent.kt` hasta que pase T015.
- [X] T018 [US2] Atender `ShareTarget.Podcast` en `SRC/feature/podcasts/share/ShareViewModel.kt` hasta que pase T016.
- [X] T019 [P] [US2] Añadir «Compartir» en `ShowHeader` de `SRC/feature/podcasts/show/PodcastShowScreen.kt`, junto a la suscripción.
- [X] T020 [P] [US2] Añadir «Compartir» en `ReadyContent` de `SRC/feature/podcasts/preview/PodcastPreviewSheet.kt`, sin que la fila se recorte en 360 dp.

**Checkpoint**: las dos historias funcionan.

## Phase 5: Polish

- [X] T021 Ejecutar `./gradlew testDebugUnitTest detekt ktlintCheck lintDebug assembleDebug` y corregir lo que falle.
- [X] T022 Recorrer `specs/0076-izquierdojl-20261231-compartir-episodio-podcast/quickstart.md` en dispositivo o emulador y anotar el resultado en ese archivo. — verificado manualmente en emulador por el usuario (2026-12-31)

## Dependencies & Execution Order

- T001 → T002. T003 es independiente.
- **US1**: T004-T006 tras Fase 2; T007, T008 → T009 → T010 → T011; T012-T014 tras T003 (se ven al completar T011).
- **US2**: depende de T009-T011 (US1); T015 → T017; T016 → T018; T019 y T020 tras T003.
- T021 y T022 al final.

## Parallel Examples

- **US1**: T005 y T006; después T012, T013 y T014.
- **US2**: T019 y T020.

## Implementation Strategy

1. Fases 2 y 3, validar US1 (MVP).
2. Fase 4.
3. Fase 5. Sin commits salvo petición expresa.
