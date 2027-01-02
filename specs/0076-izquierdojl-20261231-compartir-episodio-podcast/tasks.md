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

---

# Entrega 2: enlaces compartidos

Historias 3 a 5 de spec.md. Diseño en las secciones «Entrega 2» de plan.md, research.md, data-model.md y quickstart.md, y en `contracts/share-links-api.md` y `contracts/share-link-content.md`. Mismas abreviaturas `SRC/` y `TEST/`. Tests antes de implementar, vistos en rojo.

## Phase 6: Setup

Sin tareas: no hay dependencias nuevas.

## Phase 7: Foundational (bloquea US3 a US5)

- [X] T023 [P] Añadir a `TEST/data/remote/dto/PodcastCapabilitiesDtoTest.kt` y `TEST/data/repo/SystemRepoTest.kt` los casos de `features.podcastSharing`: `true`, `false`, ausente y `features` ausente (FR-009).
- [X] T024 Añadir `podcastSharing: Boolean = false` a `PodcastFeaturesDto` en `SRC/data/remote/dto/AuthDtos.kt` y `sharing` a `PodcastCapabilities` en `SRC/data/repo/SystemRepo.kt`, hasta que pase T023.
- [X] T025 [P] Escribir `TEST/data/remote/dto/ShareDtosTest.kt` con los ejemplos de `contracts/share-links-api.md`: episodio, podcast con `episodeId` y `episodeTitle` nulos, lista, y petición que serializa exactamente uno de `episodeId` o `podcastId`.
- [X] T026 Crear `SRC/data/remote/dto/ShareDtos.kt` y `SRC/data/remote/api/SharesApi.kt` (`POST` y `GET podcasts/shares`, `DELETE podcasts/shares/{id}`) hasta que pase T025; campos `data-model.md`: `SharedLink.id`, `SharedLink.kind`, `SharedLink.podcastId`, `SharedLink.podcastTitle`, `SharedLink.episodeId`, `SharedLink.episodeTitle`, `SharedLink.createdAt`, `SharedLink.expiresAt`.
- [X] T027 Añadir a `TEST/core/network/ApiErrorMapperTest.kt` la variante que conserva el mensaje (research.md, «Errores»): 403, 404 y 409 con cuerpo → `DomainError.Rejected(code, message)`; 422 sigue siendo `Validation` y 401 `Unauthorized`; cuerpo ilegible usa el mapeo habitual; el mapeo por defecto no cambia.
- [X] T028 Añadir la variante (`safeMessageCall`) en `SRC/core/network/ApiResult.kt` hasta que pase T027.
- [X] T029 Escribir primero `TEST/data/repo/SharesRepoTest.kt` (crear, listar, retirar), verlo fallar, y después crear `SRC/data/repo/SharesRepo.kt` con `safeMessageCall` y KDoc; proveer `SharesApi` en `SRC/di/NetworkModule.kt`. Crear además `SRC/feature/podcasts/share/ShareErrorLogger.kt`, como `feature/stats/StatsErrorLogger.kt`: etiqueta, tipo, `code` y causa, sin URL, clave, títulos ni mensaje del servidor (FR-019).
- [X] T030 Declarar `ServerBaseUrl` en `SRC/data/repo/SharesRepo.kt` y proveerlo en `SRC/di/NetworkModule.kt`: la base del `Retrofit` sin `api/v1/` (research.md, «Base de la URL»).

**Checkpoint**: capacidad y API disponibles; la app se comporta igual que antes.

## Phase 8: User Story 3 - Compartir un enlace compartido (P1) 🎯 MVP

**Goal**: crear un enlace con caducidad y enviarlo o copiarlo.

**Independent Test**: crear, enviar por mensajería y abrir sin sesión; con un servidor sin la función sigue el texto.

- [X] T031 [P] [US3] Escribir `TEST/domain/podcasts/ShareLinkTest.kt`: URL y texto de `contracts/share-link-content.md` (base con subdirectorio y barra final) y los hosts de research.md, «Red privada», incluidos límites de 172.16/12 y un dominio público.
- [X] T032 [US3] Crear `SRC/domain/podcasts/ShareLink.kt` (URL, asunto y texto, `isPrivateServer`), solo Kotlin/JVM, hasta que pase T031.
- [X] T033 [US3] Ampliar `TEST/feature/podcasts/share/ShareViewModelTest.kt` con el estado de `data-model.md`, «Estado del diálogo»: sin capacidad, con error o tras 2 s → texto de la entrega 1; con capacidad → `Eligiendo` con `Eligiendo.días` = 30; un doble confirmar crea un solo enlace; `Creando` no se cierra; error → `Eligiendo` con el mensaje y una llamada a `ShareErrorLogger`; 422 → texto genérico; `Unauthorized` → ofrece «Revisar servidor» y emite una sola petición de edición; éxito → `Creado` y un único evento de panel.
- [X] T034 [US3] Implementar ese estado en `SRC/feature/podcasts/share/ShareViewModel.kt` hasta que pase T033; ni la URL ni la clave se guardan en disco, `SavedStateHandle` o logs (FR-019).
- [X] T035 [US3] Crear `SRC/feature/podcasts/share/ShareLinkDialog.kt`: caducidades (`data-model.md`: `Eligiendo.días`), aviso, aviso de red privada, progreso, error y, si es de credenciales, «Revisar servidor»; en `Creado`, «Compartir», «Copiar enlace» y «Cerrar». Textos según `contracts/share-link-content.md`.
- [X] T036 [US3] En `SRC/feature/podcasts/share/ShareProvider.kt`, mostrar `ShareLinkDialog`, abrir el panel con el evento de enlace y copiar al portapapeles según research.md, «Copiar». En `SRC/core/ui/navigation/TolochaNavGraph.kt`, atender la petición de «Revisar servidor» cerrando las hojas abiertas (episodio y reproductor) y llamando a `editActiveServer`.

**Checkpoint**: MVP de la entrega 2.

## Phase 9: User Story 4 - Gestionar y retirar enlaces (P2)

**Goal**: ver los enlaces activos y retirarlos.

**Independent Test**: retirar un enlace y comprobar en un navegador sin sesión que deja de funcionar.

- [X] T037 [P] [US4] Escribir `TEST/feature/settings/SharedLinksViewModelTest.kt` según `data-model.md`, «Estado de Enlaces compartidos»: carga, vacío, error de red con reintento, error de credenciales marcado como tal, 422 con texto genérico, registro de cada fallo con `ShareErrorLogger`, retirar con confirmación y cancelación, y recarga tras `SHARE_NOT_FOUND` mostrando su mensaje.
- [X] T038 [US4] Crear `SRC/feature/settings/SharedLinksViewModel.kt` hasta que pase T037.
- [X] T039 [US4] Crear `SRC/feature/settings/SharedLinksScreen.kt`: lista en el orden del servidor, título (`SharedLink.episodeTitle` con `SharedLink.podcastTitle`, o solo este) y caducidad (`SharedLink.expiresAt`) en español, «Retirar» con diálogo, estados vacío y de error (ante credenciales, la acción llama a `onEditServer`, como `StatsScreen`); sin opción de copiar (FR-015).
- [X] T040 [US4] Añadir a `TEST/feature/settings/SettingsViewModelTest.kt` la visibilidad según `sharing` y exponerla en `SRC/feature/settings/SettingsViewModel.kt`.
- [X] T041 [US4] Añadir la entrada «Enlaces compartidos» en `SRC/feature/settings/SettingsScreen.kt` (oculta sin capacidad) y la ruta `SHARED_LINKS` en `SRC/core/ui/navigation/Routes.kt` y `TolochaNavGraph.kt`, pasando `editActiveServer`. Los parámetros nuevos de `SettingsContent` y `SettingsActions` tienen valor por defecto, para no romper los tests instrumentados.

**Checkpoint**: crear y retirar funcionan de extremo a extremo.

## Phase 10: User Story 5 - Empezar en un momento concreto (P3)

**Goal**: «Empezar en mm:ss» para el episodio del reproductor.

**Independent Test**: el enlace abre en el punto elegido y el audio de la app no se detiene.

- [X] T042 [US5] Escribir primero en `TEST/domain/podcasts/EpisodeSessionCoordinatorTest.kt` los casos de `positionSecOf(episodeId)`, verlos fallar, y después implementarlo en `SRC/domain/podcasts/EpisodeSessionCoordinator.kt`: segundos enteros del episodio cargado; sonando, la del controlador; restaurado en pausa (`State.Cued`), la de ese estado; con una emisora en el reproductor, la última de la sesión, nunca la de la radio; otro episodio o 0, `null`.
- [X] T043 [US5] Añadir a `TEST/domain/podcasts/ShareLinkTest.kt` y `TEST/feature/podcasts/share/ShareViewModelTest.kt` los casos de `?t=` y formato `mm:ss`/`h:mm:ss`: desmarcada por defecto, posición fijada al abrir, ausente en podcasts; implementarlos en `ShareLink.kt` y `ShareViewModel.kt`.
- [X] T044 [US5] Añadir la casilla «Empezar en mm:ss» en `SRC/feature/podcasts/share/ShareLinkDialog.kt`.

## Phase 11: Polish

- [X] T045 Ejecutar `./gradlew testDebugUnitTest detekt ktlintCheck lintDebug assembleDebug compileDebugAndroidTestKotlin` y corregir lo que falle.
- [ ] T046 Recorrer la sección «Entrega 2» de `specs/0076-izquierdojl-20261231-compartir-episodio-podcast/quickstart.md` en un móvil real con el servidor por HTTPS, anotar el resultado y actualizar el estado de `spec.md`.

## Dependencies & Execution Order

- Fase 7: T023 → T024; T025 → T026; T027 → T028; T026 y T028 → T029 → T030.
- US3: tras la Fase 7; T031 → T032; T033 → T034 (necesita T032) → T035 → T036.
- US4: tras la Fase 7, independiente de US3.
- US5: tras US3.
- T045 y T046 al final.

## Parallel Examples

- Fase 7: T023, T025 y T027.
- US3 y US4: T031 y T037.
- US5 y US4: pueden avanzar a la vez una vez terminada US3.

## Implementation Strategy

1. Fases 7 y 8, validar US3 en el móvil (MVP).
2. Fase 9, para poder retirar antes de publicar.
3. Fase 10 y Fase 11. Sin commits salvo petición expresa.
