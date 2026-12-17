# Implementation Plan: Previsualización de podcasts desde Descubrir

**Branch**: `0070-izquierdojl-20261217-podcast-preview-discover` | **Date**: 2026-12-17 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/0070-izquierdojl-20261217-podcast-preview-discover/spec.md`

## Summary

Añadir en la app móvil la previsualización de podcasts desde Descubrir con
paridad funcional con la web, reutilizando el contrato ya existente
(`POST /podcasts/resolve`, `POST /podcasts/subscriptions` y el flujo actual de
`PUT /podcasts/queue/current`). Se abre una hoja modal inferior al tocar una
tarjeta/título de búsqueda o del ranking de populares; muestra portada, título,
autor, descripción, suscripción, «Ver todos» y hasta 10 episodios compactos con
única acción de reproducir/pausar/reintentar sobre el reproductor y la cola
existentes. Se añade un `PodcastPreviewViewModel` propio, se amplía la fila de
directorio con un callback `onOpen` (sin alterar el botón de suscripción), se
expone `failed` en `EpisodePlayerUi` para el reintento y se invalida la portada
mediante un evento de `EpisodesRepo`. Sin cambios de API, backend, ficha del
podcast, dependencias ni módulos. Decisiones en [research.md](research.md)
(D1–D10), entidades en [data-model.md](data-model.md), contrato en
[contracts/podcast-preview.md](contracts/podcast-preview.md) y validación en
[quickstart.md](quickstart.md). La clarificación del 2026-12-17 fija que se
reutiliza `PUT /podcasts/queue/current` con `{episodeId}` sin añadir
`previous`.

## Technical Context

**Language/Version**: Kotlin (JVM target 17), único lenguaje de producción

**Primary Dependencies**: Jetpack Compose + Material 3 (incluye
`ModalBottomSheet`), Hilt, Retrofit + OkHttp + kotlinx.serialization (cliente
autenticado existente), Coil, Media3/ExoPlayer vía el reproductor de podcasts
existente (`EpisodePlayerViewModel`/`EpisodeSessionCoordinator`); sin
dependencias nuevas

**Storage**: Sin cambios (Room/DataStore/`EncryptedSharedPreferences` intactos);
no se añade caché de previsualización

**Testing**: JUnit 4 + kotlinx-coroutines-test + Turbine + MockK para
`testDebugUnitTest` (Turbine también en las aserciones de flujos/estado del
ViewModel); Compose UI tests de flujos críticos en `androidTest`
(`DiscoverContentTest`, `TopChartsSectionTest`, `PodcastPreviewSheetTest`,
`PodcastPreviewFlowTest`); sin red/Hilt en instrumentación; serialización de
cola existente se mantiene sin cambios

**Target Platform**: Android, `minSdk` 26, `compileSdk`/`targetSdk` 37

**Project Type**: mobile-app (módulo único `app`, features espejo de la web)

**Performance Goals**: abrir la hoja < 1 frame de reacción (estado Loading
inmediato); no bloquear el hilo principal durante la resolución del feed
(descarga/validación RSS en suspensión); renderizar como máximo 10 filas
compactas con scroll fluido; arranque en frío < 2 s sin cambios; apertura/cierre
no afecta a la reproducción en curso

**Constraints**: HTTPS-only y sin PII en logs (sin cambios); sin endpoints,
campos, DTOs ni cambios de backend; sin modificar la ficha del podcast ni el
botón de suscripción de Descubrir; sin acciones extra por episodio; UI en
español; errores con reintento/cierre; cancelar peticiones al cerrar; sin
`Context` de Activity en ViewModels; gates obligatorios (`assembleDebug`,
`testDebugUnitTest`, `detekt ktlintCheck lintDebug`)

**Scale/Scope**: 5 historias de usuario (US1–US5), 12 requisitos funcionales,
9 criterios de éxito; 1 pantalla existente (Descubrir) + 1 hoja modal nueva y 1
ViewModel nuevo; listas de máximo 10 episodios visibles de hasta 20 devueltos;
2 puntos de entrada (resultados de búsqueda y ranking de populares)

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principio | Aplicación en esta feature | Estado pre-diseño | Estado post-diseño |
|-----------|----------------------------|-------------------|--------------------|
| I. MVVM + Clean | Nuevo `PodcastPreviewViewModel` (`@HiltViewModel`, `StateFlow<PodcastPreviewUi>`, sin `Context`) en `feature/podcasts/preview/`; UI Compose sin lógica de red; reutiliza repositorios/casos de uso existentes (`PodcastSubscriptionsRepo`, `SubscribePodcastUseCase`) y el reproductor de dominio existente; Hilt para VM/repos; sin multi-módulo | ✅ | ✅ |
| II. Stack Kotlin/Compose M3/Media3 | Todo Kotlin + Compose Material 3; `ModalBottomSheet` es patrón actual de hojas; reproducción reutiliza Media3/`EpisodePlayerViewModel`/`EpisodeSessionCoordinator`; red Retrofit/kotlinx.serialization existente; sin XML/Vistas nuevas ni dependencias nuevas | ✅ | ✅ |
| III. Calidad Test-First | Tests obligatorios antes de implementar para el ViewModel nuevo, `EpisodePlayerUi.failed`, invalidación del inicio y suscripciones con JUnit 4 + kotlinx-coroutines-test + Turbine + MockK; Compose UI para flujos críticos (tarjeta, hoja, estados, cierre, «Ver todos», reproducción); gates CI con detekt/ktlint/lint | ✅ | ✅ |
| IV. Errores robustos | Estados `Loading`/`Error` con mensaje en español (`DomainError.userMessage()`), reintento y cierre sin autocierre; cancelación de trabajos y descarte de respuestas tardías; sin PII ni mensajes crudos; errores de reproducción con reintento en la fila | ✅ | ✅ |
| V. Simplicidad (YAGNI) | Reutiliza DTOs, endpoints, casos de uso, reproductor, cola, navegación a ficha y patrón de hoja; solo 1 VM + 1 hoja + callbacks mínimos; invalidación del inicio con un `SharedFlow` en `EpisodesRepo` (sin caché nueva); sin dependencias/módulos nuevos; no se toca backend | ✅ | ✅ |

Sin violaciones: no se requiere tabla de justificación en Complexity Tracking.
La reevaluación post-diseño mantiene los cinco principios en ✅: los
artefactos no introducen lógica Android/Contexto fuera de UI, no cambian el
contrato de red ni duplican estado de reproducción.

## Project Structure

### Documentation (this feature)

```text
specs/0070-izquierdojl-20261217-podcast-preview-discover/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── podcast-preview.md
├── checklists/
│   └── requirements.md
└── tasks.md             # Fase 2 (/speckit.tasks) — no creado por /speckit.plan
```

### Source Code (repository root)

```text
app/src/main/java/com/izquierdojl/tolocharadio/
├── core/ui/
│   ├── components/
│   │   ├── PodcastRows.kt                  # MODIFICAR: PodcastSearchRow.onOpen + clickable en tarjeta
│   │   └── TolochaTestTags.kt              # MODIFICAR: tags de tarjeta/previsualización/estados/filas
│   └── navigation/
│       └── TolochaNavGraph.kt              # MODIFICAR: DiscoverScreen.onOpenShow -> Routes.podcastShow
├── data/repo/
│   └── EpisodesRepo.kt                     # MODIFICAR: homeInvalidated + invalidateHome()
├── feature/podcasts/
│   ├── discover/
│   │   ├── DiscoverContent.kt              # MODIFICAR: onOpenPreview -> PodcastSearchRow/TopCharts
│   │   ├── TopChartsSection.kt             # MODIFICAR: onPreview -> PodcastSearchRow
│   │   └── DiscoverScreen.kt               # MODIFICAR: preview VM + player VM + hoja + callbacks
│   ├── home/
│   │   └── PodcastHomeViewModel.kt         # MODIFICAR: colecciona homeInvalidated -> refreshSilently()
│   ├── preview/
│   │   ├── PodcastPreviewViewModel.kt      # NUEVO: estado sellado, open/retry/close/subscribe
│   │   └── PodcastPreviewSheet.kt          # NUEVO: ModalBottomSheet + contenido + fila compacta
│   └── EpisodePlayerViewModel.kt           # MODIFICAR: EpisodePlayerUi.failed derivado en uiFor
app/src/test/java/com/izquierdojl/tolocharadio/
├── data/repo/
│   ├── EpisodesRepoTest.kt                 # NUEVO: invalidateHome emite homeInvalidated
│   └── PodcastSubscriptionsRepoTest.kt     # MODIFICAR: resolveFeed y subscribe refrescan list/flujos
└── feature/podcasts/
    ├── EpisodePlayerViewModelTest.kt       # MODIFICAR: failed en error/éxito y reintento con toggle
    ├── HomeShowViewModelTest.kt            # MODIFICAR: stub homeInvalidated
    ├── home/PodcastHomeViewModelTest.kt    # MODIFICAR: stub + refresco silencioso por invalidación
    └── preview/PodcastPreviewViewModelTest.kt # NUEVO: carga/ready/10/máx, error/retry, close tardío, suscripción
app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/
├── discover/
│   ├── DiscoverContentTest.kt              # MODIFICAR: toque tarjeta/título vs Suscribirse
│   └── TopChartsSectionTest.kt             # MODIFICAR: toque tarjeta ranking vs Suscribirse
└── preview/
    ├── PodcastPreviewSheetTest.kt          # NUEVO: estados, 10 filas, acciones únicas, cierre, Ver todos
    └── PodcastPreviewFlowTest.kt           # NUEVO: tarjeta->hoja->cierre, foco/tarjeta, playback intacto
```

**Structure Decision**: módulo único `app` existente con organización por
feature (`feature/podcasts/...`). La previsualización vive en
`feature/podcasts/preview/` como feature hermana de `discover/`, usando los
contratos ya consumidos por `data/repo` y el reproductor compartido de
`feature/podcasts`. No se crean módulos Gradle nuevos ni dependencias.

## Complejidad técnica y riesgos mitigados

- **Contrato de cola sin cambios**: por la clarificación del 2026-12-17 no se
  toca `SetCurrentEpisodeBody`/`QueueRepo`; se verifican como regresión
  `PodcastDtosTest` y `QueueRepoTest` para no enviar `previous` ni reordenar la
  cola fuera de la regla del servidor.
- **Invalidación del inicio sin caché nueva**: `EpisodesRepo.homeInvalidated`
  refresca el `PodcastHomeViewModel` existente; si la portada no está montada,
  su siguiente creación carga datos frescos.
- **Reintento de reproducción**: `EpisodePlayerUi.failed` es la única extensión
  del reproductor; la acción reutiliza `toggle()`/`resume()`, que ya reintenta
  desde `State.Error` en `EpisodePlaybackController.resume()`.
- **Cancelación y respuestas tardías**: `close()` cancela los trabajos de
  resolución/suscripción y descarta actualizaciones que no correspondan al
  estado/feed activo.
- **Accesibilidad y foco**: `ModalBottomSheet` mantiene Descubrir montado
  detrás; botón de cierre con nombre accesible y etiquetas de test estables.

## Complexity Tracking

No hay violaciones a la constitución; no se requiere justificación.

| Violation | Why Needed | Simpler Alternative Rejected Because |
|-----------|------------|--------------------------------------|
| — | — | — |
