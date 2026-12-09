# Implementation Plan: Listas de episodios y actividad de programas en Descubrir

**Branch**: `0065-izquierdojl-20261209-listas-descubrir-frecuencia` | **Date**: 2026-12-09 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/0065-izquierdojl-20261209-listas-descubrir-frecuencia/spec.md`

## Summary

Dos entregas independientes sobre el modo podcast:

1. **Listas** (US1–US3): el destino «Favoritos» de la barra inferior de podcast pasa a «Listas». Allí se muestran las listas fijas «Favoritos» y «Descargas» (pantallas que ya existen) y las listas personalizadas de la cuenta, que el servidor ya expone (`/podcasts/lists`). Hace falta un repositorio nuevo, DTOs, tres pantallas (índice, detalle y hoja «Añadir a lista») y una caché de lectura en Room (v9 → v10) para verlas sin conexión (FR-015). «Descargas» deja el menú de hamburguesa.
2. **Actividad en Descubrir** (US4): el servidor ya envía `latestEpisodeAt`, `episodeCount` y `estimatedFrequency` en búsqueda y ranking; la app los ignora. Se amplía el DTO, se añaden formateadores puros (misma redacción que la web) y se muestran en la fila de resultado.

Decisiones y alternativas en [research.md](research.md); entidades en [data-model.md](data-model.md); contratos en [contracts/](contracts/).

## Technical Context

**Language/Version**: Kotlin, JVM 17

**Primary Dependencies**: Compose Material 3, Hilt, Retrofit + kotlinx.serialization, Room 2.7.2, Coil, Media3. Ninguna nueva.

**Storage**: Room — tabla nueva `podcast_lists_cache` (migración 9 → 10, probada); se vacía con `CacheManager.clearAll()` al cambiar de servidor. Valor persistido de pantalla de arranque (DataStore) con migración de lectura `FAVORITES` → `LISTS`.

**Testing**: JUnit + coroutines-test + Turbine + MockK (repositorio, casos de uso, ViewModels, formateadores, DTO contra ejemplos del OpenAPI); instrumentados para migración Room y flujos críticos de UI (barra inferior y «Añadir a lista»).

**Target Platform**: Android, minSdk 26, targetSdk 37

**Project Type**: mobile-app (módulo único `app`)

**Performance Goals**: «Listas» visible en < 1 s con caché (SC-007); lista de 200 episodios sin esperas perceptibles.

**Constraints**: sin conexión solo lectura; el servidor es la verdad; mensajes en español sin volcar texto técnico; sin credenciales en logs.

**Scale/Scope**: 3 pantallas/hojas nuevas, 1 repositorio, 1 tabla, 1 migración, ampliación de 1 DTO y de 1 fila de UI, cambio de 1 destino de la barra y de 1 entrada del menú. Backend sin cambios.

## Constitution Check

*GATE: debe pasar antes de la fase 0; reevaluado tras el diseño.*

| Principio / regla | Cumplimiento | Antes | Tras diseño |
|-------------------|--------------|-------|-------------|
| I. MVVM + Clean | `PodcastListsRepo` en `data`, reglas de validación y alternancia de listas en casos de uso de `domain`, ViewModels sin `Context`, Hilt | ✅ | ✅ |
| II. Compose M3 / Media3 / Room | Pantallas Compose; reproducir lista reutiliza la cola y el reproductor de episodios actuales; Room para la caché | ✅ | ✅ |
| III. Test-first | Tests en rojo antes de repositorio, casos de uso, ViewModels y formateadores; DTO con ejemplos del OpenAPI; migración probada | ✅ | ✅ |
| IV. Errores | `DomainError` tipado; `LIST_NAME_TAKEN`, `LIST_CONFLICT`, límites y `LIST_EMPTY` con mensaje en español y reintento | ✅ | ✅ |
| V. YAGNI | Una tabla, sin dependencias, sin módulos; formateadores solo los que usa la UI | ✅ | ✅ |
| Paridad con la web | Se añade la sección «Listas» que la web ya tiene | ✅ | ✅ |
| **Barra inferior de podcast** | La constitución fija «Inicio, Descubrir, Suscripciones, Cola, Favoritos» | ⚠️ | ⚠️ → **enmienda MINOR previa** |
| **Menú de hamburguesa** | «Descargas» sale; el menú queda con temporizador, Servidores y Configuración (acorde a la constitución) | ✅ | ✅ |
| **Persistencia local** | Lista las cachés permitidas (favoritas, historial, custom-stations); se añade la de listas | ⚠️ | ⚠️ → **misma enmienda** |

**Bloqueos**: ninguno técnico. Antes de implementar hay que enmendar la constitución con `/speckit-constitution` (barra de podcast «Favoritos» → «Listas» y caché de listas en Room; bump 3.1.1 → 3.2.0, MINOR). Queda como tarea T001 de `tasks.md`, no se edita a mano.

## Project Structure

### Documentation (this feature)

```text
specs/0065-izquierdojl-20261209-listas-descubrir-frecuencia/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── api-listas.md        # contrato del servidor que consume la app
│   └── ui-listas.md         # contrato de pantallas y rutas
├── checklists/requirements.md
└── tasks.md                 # /speckit-tasks
```

### Source Code (repository root)

```text
app/src/main/java/com/izquierdojl/tolocharadio/
├── core/ui/navigation/
│   ├── Routes.kt                    # + PODCAST_LISTS, PODCAST_LIST_DETAIL
│   ├── BottomDest.kt                # PODCAST_DESTS: Favoritos → Listas; PODCAST_ROUTES
│   ├── PodcastStartScreen.kt        # FAVORITES → LISTS
│   └── TolochaNavGraph.kt           # composables nuevos; selección de «Listas»; sin Descargas en el menú
├── core/ui/components/
│   ├── PodcastRows.kt               # PodcastSearchRow muestra actividad
│   ├── PodcastActivityMeta.kt       # NUEVO: línea fecha · episodios · frecuencia · aviso
│   └── EpisodeActionsSheet.kt       # + «Añadir a lista»
├── data/
│   ├── remote/api/PodcastsApi.kt    # + endpoints de listas
│   ├── remote/dto/PodcastDtos.kt    # + DTOs de listas; PodcastSearchResult ampliado
│   ├── local/PodcastListsCache.kt   # NUEVO: entidad + DAO + MIGRATION_9_10
│   ├── local/TolochaDb.kt           # versión 10
│   ├── local/CacheManager.kt        # + limpiar listas
│   ├── local/InstancePrefs.kt       # FAVORITES → LISTS al leer
│   └── repo/PodcastListsRepo.kt     # NUEVO
├── domain/podcasts/
│   ├── ValidatePodcastListUseCase.kt
│   ├── PodcastActivityFormat.kt     # NUEVO: frecuencia, antigüedad, inactividad (puro)
│   ├── PodcastListErrors.kt         # NUEVO: DomainError → mensaje en español
│   ├── ReorderPodcastListUseCase.kt
│   └── ToggleEpisodeInListUseCase.kt
├── feature/podcasts/lists/          # NUEVO
│   ├── PodcastListsScreen.kt        # índice: fijas + personalizadas
│   ├── PodcastListsViewModel.kt
│   ├── PodcastListDetailScreen.kt   # episodios, orden, quitar, reproducir
│   ├── PodcastListDetailViewModel.kt
│   ├── ListEditDialog.kt            # crear / editar
│   ├── AddToListViewModel.kt
│   └── AddToListSheet.kt            # hoja «Añadir a lista»
├── feature/podcasts/EpisodeActionsViewModel.kt   # abre «Añadir a lista»
├── feature/podcasts/downloads/DownloadsMenuViewModel.kt # se elimina (código muerto)
├── feature/settings/SettingsScreen.kt            # sin la fila «Gestionar descargas»
├── feature/podcasts/favorites/PodcastFavoritesScreen.kt # se abre desde la fila fija
└── feature/settings/SettingsLabels.kt             # «Listas» en arranque

app/src/test/…                       # tests unitarios espejo
app/src/androidTest/…                # migración 9→10; barra «Listas»; «Añadir a lista»
```

**Structure Decision**: módulo único `app`, feature nueva `feature/podcasts/lists/` espejo del resto de `feature/podcasts/*`. Se mantienen las rutas `podcasts/favorites` y `downloads` existentes: ahora son destinos hijos de «Listas», con «Listas» seleccionado en la barra.

## Complexity Tracking

Sin violaciones que justificar. La enmienda constitucional es un cambio de gobernanza previsto, no una excepción.
