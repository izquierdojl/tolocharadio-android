# Implementation Plan: Listas inteligentes de podcast

**Branch**: `0067-izquierdojl-20261212-listas-inteligentes-podcast` | **Date**: 2026-12-12 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/0067-izquierdojl-20261212-listas-inteligentes-podcast/spec.md`

## Summary

Añadir listas inteligentes de podcast a Android consumiendo el contrato ya implementado
por el servidor v0.49.0 (evaluación siempre en servidor; la app no evalúa reglas como
resultado final). Se extienden los DTOs actuales de listas con `kind`/`rules`, la
capacidad `podcastSmartLists` de `/config`, la caché Room (v10 → v11) y
`PodcastListsRepo` con `preview`; se añade un editor completo con debounce y preview
(primeros 10 + total), un detalle de solo lectura para smart con refresco al
abrir/`onResume`/pull-to-refresh, y el filtrado `kind=manual` en «Añadir a lista».
Tolerancia total a servidores <0.49.0 (ausencia de `kind`/`rules` = manual/null).
Detalle en [research.md](research.md) (D1–D8), [data-model.md](data-model.md) y
[contracts/api-listas-inteligentes.md](contracts/api-listas-inteligentes.md).

## Technical Context

**Language/Version**: Kotlin (JVM target 17), único lenguaje de producción

**Primary Dependencies**: Jetpack Compose + Material 3, Hilt, Retrofit + OkHttp +
kotlinx.serialization 1.7.3, Room, DataStore, corrutinas + Flow, Coil, Media3
(solo vía la cola existente de `PodcastListsRepo.play`)

**Storage**: Room (solo caché de lectura) — `podcast_lists_cache` v10 → v11 con
`kind` + `rulesJson`; credenciales solo en `EncryptedSharedPreferences` (sin cambios)

**Testing**: JUnit 5 + Turbine + MockK (`testDebugUnitTest`); Compose UI solo flujos
críticos (`connectedDebugAndroidTest`); serialización DTO contra ejemplos del contrato

**Target Platform**: Android, `minSdk` 26, `compileSdk`/`targetSdk` 37

**Project Type**: mobile-app (módulo único `app`, features espejo de la web)

**Performance Goals**: arranque en frío < 2 s (constitución); preview con debounce
400 ms sin bloquear la UI; desplegable de podcasts acotado a 8 (SC-004)

**Constraints**: HTTPS-only; sin credenciales ni PII en logs; sin dependencias nuevas;
sin multi-módulo; sin tocar el servidor; UI en español; gates obligatorios
(`assembleDebug`, `testDebugUnitTest`, `detekt ktlintCheck lintDebug`)

**Scale/Scope**: máx. 50 listas (`podcastListsMax`), `limit` de reglas 1..200,
`podcastIds` ≤200, suscripciones del usuario como universo del buscador (≤200 en el
escenario SC-004)

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principio | Aplicación en esta feature | Estado pre-diseño | Estado post-diseño |
|-----------|----------------------------|-------------------|--------------------|
| I. MVVM + Clean | Rules/resumen/validación en `domain/podcasts/`; red+caché en `data`; editor/detalle con ViewModels sin `Context` y `StateFlow/UiState`; Hilt en repos/ViewModels | ✅ | ✅ |
| II. Stack Kotlin/Compose M3/Media3 | Pantallas Compose M3 nuevas (editor, ramas smart en índice/detalle); reproducción reutiliza `play` actual (Media3 vía cola, sin tocar player); red Retrofit contra `/api/v1` con Bearer existente | ✅ | ✅ |
| III. Calidad Test-First | Tests obligatorios Red-Green para DTOs, capacidad, repo, validación/resumen, ViewModels y flujos críticos de UI Compose del editor (SC-002: 100 % de aceptación US1–US3); detekt/ktlint/lint en CI | ✅ | ✅ |
| IV. Errores robustos | Errores `{code,message,status}` mapeados a textos ES tipados (FR-009), sin volcar `message` crudo; estados vacío/cargando/error con reintento; logs sin PII (sin cambios en logging) | ✅ | ✅ |
| V. Simplicidad (YAGNI) | Sin dependencias ni módulos nuevos; reutiliza buscador de suscripciones, repositorio, caché y pantallas de 0065; un solo modelo de reglas (D2) | ✅ | ✅ |

Sin violaciones: no se requiere tabla de justificación en Complexity Tracking.

## Project Structure

### Documentation (this feature)

```text
specs/0067-izquierdojl-20261212-listas-inteligentes-podcast/
├── plan.md              # This file
├── research.md          # Phase 0 output
├── data-model.md        # Phase 1 output
├── quickstart.md        # Phase 1 output
├── contracts/
│   └── api-listas-inteligentes.md
├── checklists/
│   └── requirements.md
└── tasks.md             # Phase 2 output (NO creado por /speckit-plan)
```

### Source Code (repository root)

```text
app/src/main/java/com/izquierdojl/tolocharadio/
├── data/
│   ├── local/
│   │   ├── PodcastListsCache.kt        # MODIFICAR: kind + rulesJson, MIGRATION_10_11
│   │   └── TolochaDb.kt                # MODIFICAR: version = 11
│   ├── remote/
│   │   ├── api/PodcastsApi.kt          # MODIFICAR: bodies kind/rules + preview
│   │   └── dto/
│   │       ├── AuthDtos.kt             # MODIFICAR: podcastSmartLists + helper
│   │       └── PodcastListDtos.kt      # MODIFICAR: kind/rules, SmartListRules, preview DTO
│   └── repo/
│       ├── PodcastListsRepo.kt         # MODIFICAR: kind/rules, createSmart/updateSmartRules/preview, persist sin ítems smart
│       └── SystemRepo.kt               # MODIFICAR: PodcastCapabilities.smartLists
├── di/
│   └── StorageModule.kt                # MODIFICAR: registrar MIGRATION_10_11
├── domain/podcasts/
│   ├── PodcastListErrors.kt            # MODIFICAR: LIST_SMART_READONLY, PODCASTS_DISABLED, VALIDATION_ERROR genérico
│   ├── SmartListRulesValidation.kt          # NUEVO: validación espejo + plantillas + parseo categorías/duración
│   └── SmartListRulesSummary.kt        # NUEVO: resumen legible de reglas (puro)
└── feature/podcasts/lists/
    ├── SmartListEditorScreen.kt        # NUEVO: constructor completo (plantillas, chips, preview 10+total)
    ├── SmartListEditorViewModel.kt     # NUEVO: borrador, debounce 400 ms, frescura, guardar
    ├── PodcastListsScreen.kt           # MODIFICAR: distintivo + resumen, chooser Manual/Inteligente
    ├── PodcastListsViewModel.kt        # MODIFICAR: flag smartLists en UiState, crear smart
    ├── PodcastListDetailScreen.kt      # MODIFICAR: rama smart solo lectura, resumen, pull-to-refresh, onResume
    ├── PodcastListDetailViewModel.kt   # MODIFICAR: rama smart (sin remove/move, edit→editor smart, play igual)
    ├── AddToListViewModel.kt           # MODIFICAR: filtrar kind=manual (FR-008)
    └── ListEditDialog.kt               # Sin cambio (flujo manual intacto)
```

**Structure Decision**: módulo único `app` (constitución I/V); todo el código nuevo vive
en `feature/podcasts/lists/` y `domain/podcasts/`, espejo de la spec 0065 ya entregada.
Tests en `app/src/test/...` por capa y flujos críticos en `app/src/androidTest/...`.

## Complexity Tracking

> Sin violaciones de constitución; tabla no aplicable.
