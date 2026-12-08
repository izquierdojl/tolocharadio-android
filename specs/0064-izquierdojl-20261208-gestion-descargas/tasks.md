---
description: "Tareas del apartado de gestión de descargas"
---

# Tasks: Apartado de gestión de descargas

**Input**: [spec.md](spec.md), [plan.md](plan.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/ui-descargas.md](contracts/ui-descargas.md), [quickstart.md](quickstart.md)

**Tests**: obligatorios (constitución, principio III). Cada test se escribe antes que su implementación y debe fallar.

**Rutas**: salvo indicación, `MAIN` = `app/src/main/java/com/izquierdojl/tolocharadio`, `TEST` = `app/src/test/java/com/izquierdojl/tolocharadio`, `ATEST` = `app/src/androidTest/java/com/izquierdojl/tolocharadio`.

## Phase 1: Setup

- [X] T001 Ejecutar `./gradlew assembleDebug testDebugUnitTest detekt ktlintCheck lintDebug` desde la raíz y anotar en `specs/0064-izquierdojl-20261208-gestion-descargas/quickstart.md` cualquier fallo previo a los cambios

## Phase 2: Foundational (bloquea todas las historias)

**Propósito**: cada descarga pertenece a un servidor, guarda datos para mostrarse sin conexión y refleja el estado real del archivo.

### Datos

- [X] T002 [P] Ampliar `TEST/data/local/podcasts/EpisodeDownloadMappingTest.kt`: ida y vuelta entidad↔registro de todos los campos de `EpisodeDownloadEntity` en data-model.md, con los opcionales nulos y con valor
- [X] T003 [P] Crear `ATEST/data/local/DownloadsMigrationTest.kt` siguiendo `ATEST/data/local/FavoritesMigrationTest.kt`: base v8 con dos filas; tras migrar se conservan y reciben el `serverId` del servidor activo; casos sin activo (predeterminado) y sin servidores (`""`), según data-model.md «Migración 8 → 9»
- [X] T004 Actualizar `EpisodeDownloadEntity` y `DownloadRecord` en `MAIN/data/local/podcasts/EpisodeDownloadEntity.kt` con clave primaria compuesta y los campos data-model.md `EpisodeDownloadEntity.serverId`, `EpisodeDownloadEntity.episodeId`, `EpisodeDownloadEntity.downloadManagerId`, `EpisodeDownloadEntity.status`, `EpisodeDownloadEntity.localUri`, `EpisodeDownloadEntity.updatedAt`, `EpisodeDownloadEntity.podcastId`, `EpisodeDownloadEntity.title`, `EpisodeDownloadEntity.podcastTitle`, `EpisodeDownloadEntity.imageUrl`, `EpisodeDownloadEntity.durationSec`, `EpisodeDownloadEntity.sizeBytes`; en el DAO, `byEpisode(serverId, episodeId)`, `deleteByEpisode(serverId, episodeId)` y `observeAll(): Flow<List<EpisodeDownloadEntity>>`
- [X] T005 Añadir `MIGRATION_8_9` y subir a `version = 9` en `MAIN/data/local/TolochaDb.kt`, registrarla en `MAIN/di/StorageModule.kt` y añadirla a las listas de migraciones de `ATEST/data/local/FavoritesMigrationTest.kt`; revisar `ATEST/data/local/servers/ServerMigrationTest.kt` y completar su lista si abre `TolochaDb`

### Repositorio

- [X] T006 Escribir en `TEST/data/repo/DownloadsRepoTest.kt` los casos nuevos y adaptar los existentes (el repositorio recibe además `ServerDao` y `EpisodesRepo`; usar `backgroundScope` para que los `Flow` emitan): `localUriFor` ignora la fila de otro servidor; `records` y `progress` solo muestran el servidor activo y cambian al cambiar de servidor; `all` muestra todos; `download` guarda servidor y metadatos, y sigue si `EpisodesRepo.detail` falla; destino en el directorio de la app; `refresh` marca `FAILED` lo desconocido por el sistema o ilegible, no cambia nada si la consulta devuelve `null` y rellena `title`/`sizeBytes` de filas antiguas sin cambiar `updatedAt`; toda fila `FAILED` queda sin `localUri`; `delete(DownloadKey)` retira transferencia y fila; `cleanupExpired` solo conserva el episodio en curso del servidor activo
- [X] T007 En `MAIN/data/repo/DownloadsRepo.kt`, separar por servidor (research D2, D4): `data class DownloadKey(serverId, episodeId)`; `records` y `progress` indexados por `episodeId` y filtrados al activo, derivados de `observeAll()` y `ServerDao.getAll()` en `@ApplicationScope`; nuevos `all: StateFlow<List<DownloadRecord>>` y `allProgress: StateFlow<Map<DownloadKey, DownloadProgress>>`; `localUriFor(episodeId)` sobre el activo; `delete(key: DownloadKey)`; adaptar `monitor`, `syncRunning` y `cleanupExpired`; toda transición a `FAILED` deja `localUri` a nulo (data-model.md `EpisodeDownloadEntity.localUri`)
- [X] T008 En `MAIN/data/repo/DownloadsRepo.kt`, completar `download` (research D1, D3): guardar data-model.md `EpisodeDownloadEntity.podcastId`, `EpisodeDownloadEntity.title`, `EpisodeDownloadEntity.imageUrl`, `EpisodeDownloadEntity.durationSec` y `EpisodeDownloadEntity.podcastTitle` (vía `EpisodesRepo.detail`, a mejor esfuerzo, conservando el valor anterior si falla); fijar `setDestinationInExternalFilesDir(context, Environment.DIRECTORY_PODCASTS, "<serverId>-<episodeId>")`; convertir las excepciones de destino o `enqueue` en `ApiResult.Err` sin registrar la URL
- [X] T009 En `MAIN/data/repo/DownloadsRepo.kt`, reconciliar en `refresh()` (research D5) con una sola consulta `setFilterById(ids)` en `Dispatchers.IO`: aplicar las transiciones de data-model.md a `EpisodeDownloadEntity.status` y `EpisodeDownloadEntity.localUri`, y rellenar `EpisodeDownloadEntity.sizeBytes` y `EpisodeDownloadEntity.title` (desde `COLUMN_TITLE`); `monitor` guarda también el tamaño al terminar; completar datos antiguos no modifica data-model.md `EpisodeDownloadEntity.updatedAt`
- [X] T010 Ejecutar en dispositivo el escenario 8 de `specs/0064-izquierdojl-20261208-gestion-descargas/quickstart.md` con una descarga hecha desde un programa y anotar el resultado en `specs/0064-izquierdojl-20261208-gestion-descargas/research.md` (D1); si el archivo se borra, parar y replantear el destino antes de US1

**Checkpoint**: T002 y T006 en verde; descargar y reproducir desde un programa funciona como antes.

### Archivos a salvo (añadido tras el resultado de T010)

- [X] T040 Crear `TEST/data/local/podcasts/DownloadFilesTest.kt` y ampliar `TEST/data/repo/DownloadsRepoTest.kt` según research D10: renombrado, copia de descargas anteriores, copia fallida sin pérdida, fila sin transferencia (data-model.md `EpisodeDownloadEntity.downloadManagerId`), archivo borrado y eliminación
- [X] T041 Crear `MAIN/data/local/podcasts/DownloadFiles.kt` y usarlo en `MAIN/data/repo/DownloadsRepo.kt` (research D10)
- [X] T042 Crear `MAIN/data/repo/DownloadCompleteReceiver.kt`, declararlo en `app/src/main/AndroidManifest.xml`, llamar a `refresh()` al arrancar en `MAIN/TolochaApp.kt` y excluir `Podcasts/` en `app/src/main/res/xml/backup_rules.xml` y `app/src/main/res/xml/data_extraction_rules.xml`
- [X] T043 Verificar en emulador, con la app cerrada, que el archivo se pone a salvo al terminar y sobrevive a la limpieza del sistema; anotarlo en `specs/0064-izquierdojl-20261208-gestion-descargas/research.md`

## Phase 3: User Story 1 - Ver lo descargado y cuánto ocupa (P1) 🎯 MVP

**Goal**: apartado «Descargas» con lista, estados y espacio total.

**Independent Test**: descargar dos episodios de programas distintos, abrir «Descargas» y comprobar datos y total, también en modo avión.

### Tests

- [X] T011 [P] [US1] Crear `TEST/domain/podcasts/DownloadLibraryUseCasesTest.kt`: orden, total, nombre genérico, «Servidor eliminado», servidor activo y progreso, según data-model.md «DownloadItem»
- [X] T012 [P] [US1] Crear `TEST/feature/podcasts/downloads/DownloadsViewModelTest.kt` con Turbine: `Loading`, `Empty`, `Content`, actualización al cambiar el progreso, desaparición de un elemento borrado por la retención con la pantalla abierta y llamada a `refresh()` al iniciar
- [X] T013 [P] [US1] Crear `ATEST/feature/podcasts/downloads/DownloadsScreenTest.kt`: filas con título, programa, tamaño y estado, subtítulo con total y estado vacío, según contracts/ui-descargas.md; con 100 elementos, la primera fila aparece en menos de 1 s desde `setContent` (SC-004) y se puede desplazar hasta la última
- [X] T014 [P] [US1] Ampliar `ATEST/core/ui/navigation/TolochaDrawerTest.kt` (entrada «Descargas» visible u oculta según `showDownloads`, y pulsable) y `TEST/core/ui/navigation/RoutesTest.kt` (cambiar de modo en `downloads` no navega)
- [X] T015 [P] [US1] Crear `TEST/feature/podcasts/downloads/DownloadsMenuViewModelTest.kt` con Turbine: `hasDownloads` es falso sin descargas, verdadero con alguna de cualquier servidor y vuelve a falso al eliminar la última

### Implementación

- [X] T016 [US1] Crear `MAIN/domain/podcasts/DownloadLibraryUseCases.kt` con `ObserveDownloadLibraryUseCase`, que combina `DownloadsRepo.all`, `allProgress` y `ServerRepository.servers` en data-model.md `DownloadItem.record`, `DownloadItem.title`, `DownloadItem.serverName`, `DownloadItem.onActiveServer`, `DownloadItem.progress`, `DownloadLibrary.items` y `DownloadLibrary.totalBytes`; incluir KDoc
- [X] T017 [US1] Crear `MAIN/feature/podcasts/downloads/DownloadsViewModel.kt` (Hilt) con `UiState` sellado `Loading`/`Empty`/`Content(library)`, que llama a `DownloadsRepo.refresh()` al iniciar
- [X] T018 [US1] Crear `MAIN/feature/podcasts/downloads/DownloadsScreen.kt` según contracts/ui-descargas.md (cabecera con `SectionHeader`, `LazyColumn` con clave `serverId`+`episodeId`, progreso determinado o indeterminado, tamaño con `Formatter.formatShortFileSize`, estado vacío con `EmptyState`) y añadir sus etiquetas a `MAIN/core/ui/components/TolochaTestTags.kt`
- [X] T019 [P] [US1] Crear `MAIN/feature/podcasts/downloads/DownloadsMenuViewModel.kt` que expone `hasDownloads: StateFlow<Boolean>` a partir de `DownloadsRepo.all`
- [X] T020 [US1] Añadir la entrada «Descargas» en `MAIN/core/ui/navigation/TolochaDrawer.kt` (parámetros `showDownloads` y `onDownloads`, entre el temporizador y «Servidores») y `menu_downloads` en `app/src/main/res/values/strings.xml`
- [X] T021 [US1] Añadir `Routes.DOWNLOADS = "downloads"` en `MAIN/core/ui/navigation/Routes.kt`, fuera de `PODCAST_ROUTES`, y en `MAIN/core/ui/navigation/TolochaNavGraph.kt` registrar la pantalla y conectar el cajón con `showDownloads = modeUi.podcastsEnabled || hasDownloads`
- [X] T022 [US1] Añadir «Gestionar descargas» a `DownloadSettingsSection` en `MAIN/feature/settings/SettingsScreen.kt` (callback `onDownloads`) y conectarlo en `MAIN/core/ui/navigation/TolochaNavGraph.kt`

**Checkpoint**: US1 se puede probar sola.

## Phase 4: User Story 2 - Eliminar descargas (P1)

**Goal**: eliminar una, varias o todas con confirmación.

**Independent Test**: con tres descargas, eliminar una, después las otras dos por selección, y comprobar que baja el total.

### Tests

- [X] T023 [P] [US2] Ampliar `TEST/domain/podcasts/DownloadLibraryUseCasesTest.kt` con `DeleteDownloadsUseCase`: borra solo las claves dadas; llama a `EpisodeSessionCoordinator.interrupt()` antes de borrar únicamente si el episodio está cargado desde el archivo local, sonando o en pausa, y pertenece al servidor activo
- [X] T024 [P] [US2] Ampliar `TEST/feature/podcasts/downloads/DownloadsViewModelTest.kt`: selección, petición de confirmación con número, bytes y aviso de reproducción, cancelar sin borrar, eliminar todas, mensajes de contracts/ui-descargas.md y limpieza de la selección cuando desaparece un elemento
- [X] T025 [P] [US2] Ampliar `ATEST/feature/podcasts/downloads/DownloadsScreenTest.kt`: borrado individual, selección por pulsación larga, «Eliminar todas», confirmar y cancelar

### Implementación

- [X] T026 [US2] Añadir `DeleteDownloadsUseCase(keys: Set<DownloadKey>)` en `MAIN/domain/podcasts/DownloadLibraryUseCases.kt` (research D6), ejecutando `interrupt()` en el hilo principal tanto si el episodio local suena como si está en pausa
- [X] T027 [US2] Añadir selección, confirmación pendiente, eliminar una/seleccionadas/todas y mensajes en `MAIN/feature/podcasts/downloads/DownloadsViewModel.kt`
- [X] T028 [US2] Añadir en `MAIN/feature/podcasts/downloads/DownloadsScreen.kt` la acción por fila, el modo selección (con `BackHandler`), «Eliminar todas», el diálogo de confirmación y el snackbar, según contracts/ui-descargas.md; pasar `snackbar` desde `MAIN/core/ui/navigation/TolochaNavGraph.kt`

**Checkpoint**: US1 y US2 cubren la petición principal.

## Phase 5: User Story 3 - Reproducir y reintentar (P2)

**Goal**: reproducir descargas del servidor activo y reintentar las fallidas.

**Independent Test**: en modo avión, reproducir desde «Descargas»; con conexión, reintentar una fallida.

### Tests

- [X] T029 [P] [US3] Ampliar `TEST/data/repo/DownloadsRepoTest.kt`: el reintento retira la transferencia anterior solo tras obtener la URL; si la emisión falla, la fila se conserva (research D7)
- [X] T030 [P] [US3] Ampliar `TEST/domain/podcasts/DownloadLibraryUseCasesTest.kt` (conversión de `DownloadItem` a `PodcastEpisode` y `PodcastSummary?`, incluidas filas antiguas) y `TEST/feature/podcasts/downloads/DownloadsViewModelTest.kt` (reintento correcto y con error, y mensaje cuando una descarga pasa de `RUNNING` a `FAILED`, por ejemplo por falta de espacio)
- [X] T031 [P] [US3] Ampliar `ATEST/feature/podcasts/downloads/DownloadsScreenTest.kt`: reproducir o reintentar según la tabla «Acciones permitidas» de data-model.md, sin ninguna de las dos en descargas de otro servidor
- [X] T032 [P] [US3] Ampliar `TEST/domain/podcasts/EpisodeSessionCoordinatorTest.kt` (research D9): con fuente local, `loadProgress` en error y sin progreso embebido no se envía ningún informe (periódico, pausa, salto, segundo plano ni final); con `Ok(null)`, con progreso embebido o con fuente remota se informa como antes; cargar otro episodio restablece el envío

### Implementación

- [X] T033 [US3] En `download` de `MAIN/data/repo/DownloadsRepo.kt`, retirar la transferencia anterior de la misma clave después de emitir la URL y antes de encolar
- [X] T034 [US3] Añadir en `MAIN/domain/podcasts/DownloadLibraryUseCases.kt` la conversión de `DownloadItem` a `PodcastEpisode` (`podcastId` 0 si se desconoce) y `PodcastSummary?` (solo con `podcastId` y `podcastTitle`; `feedUrl` vacío), y en `MAIN/feature/podcasts/downloads/DownloadsViewModel.kt` el reintento con `DownloadsRepo.download` y el mensaje de contracts/ui-descargas.md cuando una descarga pasa de `RUNNING` a `FAILED`
- [X] T035 [US3] En `MAIN/domain/podcasts/EpisodeSessionCoordinator.kt`, marcar la sesión como sin informes según research D9 y respetarlo en todos los envíos de progreso, incluido `onEnded`, sin cambiar la gestión de la cola (FR-015)
- [X] T036 [US3] En `MAIN/feature/podcasts/downloads/DownloadsScreen.kt`, reproducir o pausar con `EpisodePlayerViewModel` de ámbito de actividad (como `MAIN/feature/podcasts/home/PodcastHomeScreen.kt`) y añadir la acción de reintento

**Checkpoint**: las tres historias funcionan.

## Phase 6: Polish

- [X] T037 [P] Documentar el apartado «Descargas» en `README.md`
- [X] T038 Ejecutar `./gradlew assembleDebug testDebugUnitTest detekt ktlintCheck lintDebug` y corregir los fallos
- [X] T039 Ejecutar `./gradlew connectedDebugAndroidTest` y los escenarios 1–7, 9 y 10 de `specs/0064-izquierdojl-20261208-gestion-descargas/quickstart.md` en dispositivo — verificado manualmente en emulador por el usuario (2026-12-08)

## Dependencies & Execution Order

```text
Setup → Foundational → US1 → US2 ─┐
                          └─ US3 ─┴→ Polish
```

- US2 y US3 necesitan la pantalla de US1 y son independientes entre sí, pero editan los mismos archivos: conviene hacerlas en orden.
- Dentro de Foundational: T002/T003 → T004 → T005 → T006 → T007 → T008 → T009 → T010.
- En cada historia: tests en rojo → dominio → ViewModel → pantalla.

## Parallel Examples

- **Foundational**: T002 y T003.
- **US1**: T011, T012, T013, T014 y T015; después T019 junto a T016–T018.
- **US2**: T023, T024 y T025.
- **US3**: T029, T030, T031 y T032.

## Implementation Strategy

1. **MVP**: Setup + Foundational + US1. Validar la migración antes de seguir.
2. **Primera entrega útil**: añadir US2, que es lo que se pidió (eliminar y gestionar).
3. Añadir US3 y cerrar con Polish.
