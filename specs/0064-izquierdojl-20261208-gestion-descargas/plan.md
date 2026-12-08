# Implementation Plan: Apartado de gestión de descargas

**Branch**: `0064-izquierdojl-20261208-gestion-descargas` | **Date**: 2026-12-08 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/0064-izquierdojl-20261208-gestion-descargas/spec.md`

## Summary

Pantalla «Descargas» para ver, eliminar, reproducir y reintentar episodios descargados. Requiere ampliar la tabla de descargas con el servidor de origen y los datos para mostrar sin conexión (Room 8 → 9), reconciliarla con `DownloadManager` y mover cada archivo completado a una carpeta propia fuera del alcance de la limpieza del sistema (research D10). Decisiones en [research.md](research.md).

## Technical Context

**Language/Version**: Kotlin, JVM 17

**Primary Dependencies**: Compose Material 3, Hilt, Room 2.7.2, Media3, `DownloadManager` del sistema. Ninguna nueva.

**Storage**: Room (`episode_downloads`); archivos en `getExternalFilesDir(DIRECTORY_PODCASTS)`

**Testing**: JUnit + coroutines-test + Turbine + MockK; pruebas instrumentadas para la migración y la pantalla

**Target Platform**: Android, minSdk 26, targetSdk 37

**Project Type**: mobile-app (módulo único `app`)

**Performance Goals**: 100 descargas visibles en menos de 1 s (SC-004)

**Constraints**: funciona sin conexión; sin URLs firmadas ni credenciales en logs

**Scale/Scope**: una pantalla nueva y una migración

## Constitution Check

| Principio | Cumplimiento | Antes | Tras diseño |
|-----------|--------------|-------|-------------|
| I. MVVM + Clean | Reglas en casos de uso; ViewModel sin `Context`; Hilt | ✅ | ✅ |
| II. Compose M3 y Media3 | Pantalla Compose; reproducción con el coordinador actual | ✅ | ✅ |
| III. Test-first | Tests en rojo antes de repo, casos de uso y ViewModel; migración probada | ✅ | ✅ |
| IV. Errores | Estados explícitos y mensajes en español; archivo perdido visible | ✅ | ✅ |
| V. YAGNI | Sin tablas, módulos ni dependencias nuevas | ✅ | ✅ |
| Navegación | Sin destinos nuevos en la barra inferior; acceso desde el cajón | ✅ | ✅ |

La constitución prohíbe la «caché offline de audio» salvo que una spec la exija; las descargas ya las aprobó la spec 0046 y esta solo las gestiona.

## Project Structure

### Documentation (this feature)

```text
specs/0064-izquierdojl-20261208-gestion-descargas/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/ui-descargas.md
└── tasks.md          # /speckit-tasks
```

### Source Code (repository root)

```text
app/src/main/java/com/izquierdojl/tolocharadio/
├── data/local/podcasts/EpisodeDownloadEntity.kt   # campos, PK compuesta, observeAll
├── data/local/TolochaDb.kt                        # v9, MIGRATION_8_9
├── di/StorageModule.kt                            # registrar migración
├── data/local/podcasts/DownloadFiles.kt           # nuevo: archivos a salvo (D10)
├── data/repo/DownloadsRepo.kt                     # servidor, metadatos, destino, reconciliar
├── data/repo/DownloadCompleteReceiver.kt          # nuevo: fin de transferencia
├── TolochaApp.kt                                  # reconciliar al arrancar
├── domain/podcasts/DownloadLibraryUseCases.kt     # nuevo: observar biblioteca y eliminar
├── domain/podcasts/EpisodeSessionCoordinator.kt   # no pisar la posición (D9)
├── feature/podcasts/downloads/                    # nuevo: DownloadsScreen, DownloadsViewModel, DownloadsMenuViewModel
├── feature/settings/SettingsScreen.kt             # «Gestionar descargas»
└── core/ui/                                       # navigation/ y components/TolochaTestTags

app/src/main/res/values/strings.xml                # menu_downloads
app/src/test/…                                     # DownloadsRepo, casos de uso, ViewModel
app/src/androidTest/…                              # migración 8→9, pantalla, cajón
```

**Structure Decision**: módulo `app` actual, con la pantalla bajo `feature/podcasts/downloads/` porque solo gestiona episodios.

## Orden de implementación

1. Datos: entidad, migración y sus pruebas. Añadir `MIGRATION_8_9` a las pruebas de migración existentes, que abren la base con la lista completa.
2. Repositorio: separación por servidor, metadatos, destino, reconciliación y reintento.
3. Comprobar en dispositivo que los archivos persisten (D1) antes de seguir.
4. US1: biblioteca, pantalla y accesos.
5. US2: borrado individual, múltiple y total.
6. US3: reproducir sin pisar la posición y reintentar.
7. Gates y quickstart.

## Complexity Tracking

Sin violaciones.
