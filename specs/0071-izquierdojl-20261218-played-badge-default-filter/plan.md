# Implementation Plan: Insignia de episodios reproducidos y filtro por defecto en Inicio y Suscripciones

**Branch**: `0071-izquierdojl-20261218-played-badge-default-filter` | **Date**: 2026-12-18 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/0071-izquierdojl-20261218-played-badge-default-filter/spec.md`

## Summary

Mostrar una insignia de check visible y accesible en todo episodio
reproducido/completado en las representaciones de episodio de la app (filas y
tarjetas de Inicio, Suscripciones, Ficha, Listas, Favoritos, Cola y
Previsualización), sustituyendo la dependencia actual del texto «Completado» en
los metadatos. Además, añadir un filtro de estado de escucha (Todos, Sin
empezar, En progreso, Completados) en Inicio y en las listas de episodios de
Suscripciones (ficha y resultados de búsqueda de episodios), y una preferencia
local y única en Configuración que fija el filtro inicial de ambas pantallas;
el filtro manual de cada visita es temporal y no modifica la preferencia.

Sin cambios de API/backend, sin dependencias nuevas y sin multi-módulo. La
lógica de clasificación y filtrado se centraliza en `domain/podcasts`; los
ViewModels resuelven el filtro y la UI Compose solo lo presenta. Decisiones
técnicas en [research.md](research.md), modelo en
[data-model.md](data-model.md), contrato de UI en
[contracts/ui-contracts.md](contracts/ui-contracts.md) y validación en
[quickstart.md](quickstart.md).

## Technical Context

**Language/Version**: Kotlin (JVM target 17), único lenguaje de producción

**Primary Dependencies**: Jetpack Compose + Material 3, Hilt, Retrofit +
OkHttp + kotlinx.serialization (cliente autenticado existente), Coil,
Media3/ExoPlayer mediante el reproductor de podcasts existente; sin
dependencias nuevas

**Storage**: DataStore (`InstancePrefs`) para la nueva preferencia local
`default_episode_filter`; sin cambios en Room, caché de episodios ni
`EncryptedSharedPreferences`. Se añade un evento en memoria
`ProgressRepo.progressChanged` para notificar el fin de reproducción a las
listas sin cambiar el contrato de red ni el almacenamiento.

**Testing**: JUnit 4 + `kotlinx-coroutines-test` + Turbine + MockK para
`testDebugUnitTest`; pruebas Compose instrumentadas para el badge, controles de
filtro, estados vacíos y selector de Configuración; sin red en
instrumentación. Gates obligatorios: `assembleDebug`, `testDebugUnitTest`,
`detekt ktlintCheck lintDebug`

**Target Platform**: Android, `minSdk` 26, `compileSdk`/`targetSdk` 37

**Project Type**: mobile-app (módulo único `app`, features espejo de la web)

**Performance Goals**: el cambio de filtro en Inicio y en resultados de
búsqueda de Suscripciones es client-side y responde en < 1 s sin recargar;
el filtrado no bloquea el hilo principal ni interrumpe la reproducción; el
badge se actualiza en la siguiente emisión de progreso sin recarga manual

**Constraints**: sin endpoints, DTOs ni cambios de backend; el evento de
progreso es solo notificación de lectura y no altera reproducción/cola; la
preferencia se lee una vez al crear/acceder a la pantalla y el filtro manual no
se persiste;
clasificación de estados derivada de `PodcastEpisodeProgress` (completado
manda; sin progreso = sin empezar); UI en español; accesibilidad con
descripciones y estado seleccionado; sin `Context` de Activity en ViewModels;
gates CI en verde

**Scale/Scope**: 3 historias de usuario, 14 requisitos funcionales, 7
criterios de éxito; 1 preferencia nueva; 2 pantallas con filtro (Inicio y
Suscripciones: ficha/búsqueda) reutilizando la ficha existente; 4 componentes
de episodio con badge compartido; sin cambios en listas inteligentes ni API

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principio | Aplicación en esta feature | Estado pre-diseño | Estado post-diseño |
|-----------|----------------------------|-------------------|--------------------|
| I. MVVM + Clean | `EpisodeFilter` y la clasificación/filtrado de episodios viven en `domain/podcasts`; los ViewModels (`PodcastHomeViewModel`, `PodcastShowViewModel`, `SubscriptionsViewModel`, `SettingsViewModel`) exponen estado filtrado y acciones; la UI Compose solo pinta estado y dispara callbacks; Hilt se mantiene en los ViewModels existentes; sin multi-módulo | ✅ | ✅ |
| II. Stack Kotlin/Compose M3/Media3 | Badge y controles de filtro se implementan como composables Material 3 reutilizables; no se añaden XML/Views, dependencias ni cambios al reproductor Media3/ExoPlayer | ✅ | ✅ |
| III. Calidad Test-First | Tests nuevos/actualizados para dominio (`EpisodeFilter`/estados), `InstancePrefs`, ViewModels de Inicio/Ficha/Suscripciones/Configuración y Compose de badge/filtro/selector; regla Red-Green antes de implementar; gates de calidad en CI | ✅ | ✅ |
| IV. Streaming robusto y errores | Filtrar no altera reproducción, cola ni progreso; estados vacíos de filtro con mensaje en español y acción para volver a Todos; valores corruptos de preferencia caen a Todos; sin PII en logs ni cambios de autenticación | ✅ | ✅ |
| V. Simplicidad (YAGNI) | Reutiliza enum de filtros existente movido a dominio, `EpisodeRow`/`EpisodeCard`/`PreviewEpisodeRow`/`QueueCard`, `InstancePrefs` y patrones de Configuración; una sola preferencia compartida; sin caché nueva ni backend; listas inteligentes intactas | ✅ | ✅ |

Sin violaciones: no se requiere justificación en Complexity Tracking. La
reevaluación post-diseño mantiene los cinco principios en ✅; los artefactos no
introducen lógica de negocio en Composables, no cambian DTOs ni contrato de red
y no añaden dependencias.

## Project Structure

### Documentation (this feature)

```text
specs/0071-izquierdojl-20261218-played-badge-default-filter/
├── spec.md
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── ui-contracts.md
├── checklists/
│   └── requirements.md
└── tasks.md             # Fase 2 (/speckit.tasks) — no creado por /speckit.plan
```

### Source Code (repository root)

```text
app/src/main/java/com/izquierdojl/tolocharadio/
├── core/ui/components/
│   ├── EpisodePlayedBadge.kt               # NUEVO: insignia de check reutilizable y accesible
│   ├── EpisodeFilterChips.kt               # NUEVO: control de filtro de estado compartido
│   ├── EpisodeRow.kt                       # MODIFICAR: badge en cabecera, quitar «Completado» de meta
│   ├── EpisodeCardUi.kt                    # MODIFICAR: badge compartido en tarjeta
│   ├── TolochaTestTags.kt                  # MODIFICAR: tags de badge, filtro y vacío de filtro
│   └── (sin cambios en resto de componentes)
├── data/local/
│   └── InstancePrefs.kt                    # MODIFICAR: defaultEpisodeFilter + setter + clave DataStore
├── data/repo/
│   └── ProgressRepo.kt                     # MODIFICAR: progressChanged tras report con completed != null
├── domain/podcasts/
│   ├── EpisodeFilter.kt                    # NUEVO/MOVER: enum EpisodeFilter + predicado matches
│   └── EpisodeProgressState.kt             # MODIFICAR: helpers de clasificación de episodio si aplica
└── feature/
    ├── podcasts/
    │   ├── EpisodeActionsViewModel.kt      # MODIFICAR: reenviar ProgressRepo.progressChanged a progressChanged
    │   ├── home/
    │   │   ├── PodcastHomeViewModel.kt     # MODIFICAR: preferencia inicial, filtro y listas filtradas
    │   │   └── PodcastHomeScreen.kt        # MODIFICAR: chips en Inicio, listas filtradas, vacío filtrado
    │   ├── show/
    │   │   ├── PodcastShowViewModel.kt     # MODIFICAR: filtro inicial desde preferencia; enum en dominio
    │   │   └── PodcastShowScreen.kt        # MODIFICAR: chips compartidos, estado vacío con «Ver todos»
    │   ├── SubscriptionsViewModel.kt       # MODIFICAR: filtro inicial, setter y resultados visibles
    │   ├── subscriptions/
    │   │   ├── SubscriptionsScreen.kt      # MODIFICAR: cablear filtro a resultados de episodios
    │   │   └── SubscriptionSearchResults.kt # MODIFICAR: chips, lista filtrada, vacío filtrado
    │   ├── lists/
    │   │   ├── PodcastListDetailScreen.kt  # MODIFICAR: refresco de progreso para badge
    │   │   └── PodcastListDetailViewModel.kt # MODIFICAR: refresco silencioso para progreso
    │   ├── preview/
    │   │   └── PodcastPreviewSheet.kt      # MODIFICAR: badge en fila de previsualización
    │   └── queue/
    │       ├── QueueScreen.kt              # MODIFICAR: badge en tarjetas y refresco por progreso
    │       ├── QueueNowPlayingCard.kt      # MODIFICAR: badge de reproducido si está completado
    │       └── (QueueViewModel ya tiene refreshSilently)
    └── settings/
        ├── SettingsViewModel.kt            # MODIFICAR: SettingsUi + collector + setter preferencia
        └── SettingsScreen.kt               # MODIFICAR: sección «Filtro de episodios por defecto»
app/src/test/java/com/izquierdojl/tolocharadio/
├── domain/podcasts/
│   └── EpisodeFilterTest.kt                # NUEVO: clasificación y filtrado por estado
├── data/local/
│   └── InstancePrefsTest.kt                # MODIFICAR: default, round-trip y corrupción
├── data/repo/
│   └── ProgressRepoTest.kt                 # MODIFICAR: emisión en report exitoso con completed != null
└── feature/
    ├── podcasts/
    │   ├── EpisodeActionsViewModelTest.kt  # MODIFICAR: reenvío de progressChanged
    │   ├── home/PodcastHomeViewModelTest.kt # MODIFICAR: filtro inicial, filtrado y cambio temporal
    │   ├── HomeShowViewModelTest.kt         # MODIFICAR: filtro inicial de ficha desde preferencia
    │   ├── SubscriptionsViewModelTest.kt    # MODIFICAR: filtro de resultados y progreso
    │   └── lists/PodcastListDetailViewModelTest.kt # MODIFICAR: refresco silencioso
    └── settings/SettingsViewModelTest.kt    # MODIFICAR: preferencia y persistencia
app/src/androidTest/java/com/izquierdojl/tolocharadio/
├── core/ui/components/
│   ├── PodcastCardsTest.kt                 # MODIFICAR: badge en EpisodeRow y EpisodeCard
│   └── EpisodeFilterChipsTest.kt           # NUEVO: opciones, selección y accesibilidad
├── feature/podcasts/
│   ├── preview/PodcastPreviewSheetTest.kt  # MODIFICAR: badge en lugar de texto «Completado»
│   ├── queue/QueueScreenTest.kt            # MODIFICAR: badge en QueueCard/QueueNowPlayingCard
│   └── subscriptions/SubscriptionSearchResultsTest.kt # MODIFICAR: filtro y vacío filtrado
└── feature/settings/
    └── SettingsContentTest.kt              # MODIFICAR: selector de filtro por defecto
```

**Structure Decision**: módulo único `app` existente. La lógica de estado y
filtrado reside en `domain/podcasts` y en los ViewModels de cada feature; el
badge y los chips son componentes reutilizables en `core/ui/components`.
`InstancePrefs` centraliza la única preferencia nueva. No se crean módulos
Gradle ni dependencias adicionales.

## Complejidad técnica y riesgos mitigados

- **Reutilización del enum existente**: `EpisodeFilter` está hoy en
  `feature/podcasts/show/PodcastShowViewModel.kt`; se mueve a
  `domain/podcasts/EpisodeFilter.kt` conservando `apiValue` y se actualizan
  imports de ficha y tests. El filtrado local usa el mismo predicado que la API
  (`all`, `unplayed`, `in_progress`, `completed`) para evitar divergencias.
- **Preferencia leída una sola vez**: cada ViewModel lee
  `prefs.defaultEpisodeFilter` al crearse/abrir la pantalla; los cambios
  manuales de filtro actualizan solo el estado de la vista y no escriben en
  DataStore. Un valor desconocido cae a `ALL` en `InstancePrefs`.
- **Inicio con secciones**: el filtro se aplica en el ViewModel a
  `continueListening` y `latestEpisodes`; `subscriptions` y `queue` quedan
  intactos. Si hay episodios pero ninguno cumple el filtro, la UI muestra el
  mensaje de vacío filtrado y «Ver todos» sin perder Tus podcasts ni la cola.
- **Ficha del programa**: el filtro inicial se lee al abrir el podcast; el
  filtrado sigue siendo server-side con `filter.apiValue` y los chips
  compartidos; el estado vacío ofrece volver a Todos sin recargar la
  preferencia.
- **Suscripciones**: la lista de podcasts no se toca; la ficha y los
  resultados del ámbito «Episodios» usan el filtro. En resultados el filtrado
  es client-side sobre los `results` ya cargados (sin nuevas peticiones ni
  cambios de paginación); `visibleResults` se deriva con el dominio y se
  actualiza al cambiar el progreso de un episodio.
- **Badge sin depender de metadatos**: el componente compartido se coloca en
  la cabecera/meta de cada representación (incluidas `QueueNowPlayingCard`),
  con `contentDescription = "Reproducido"` y test tag; se retira el token
  «Completado» de `EpisodeRow`/`PreviewEpisodeRow` para no duplicar
  información. Se añade la observación de
  `EpisodeActionsViewModel.progressChanged` en detalle de lista y cola, donde
  faltaba; además `ProgressRepo.progressChanged` notifica el fin de
  reproducción (y el marcado/desmarcado manual) y `EpisodeActionsViewModel` lo
  reenvía, sin cambiar reproducción/cola, para refrescar sin recarga manual.
- **Accesibilidad**: chips con etiqueta y estado seleccionado; badge con
  descripción accesible; selector de Configuración con opciones anunciadas;
  tamaños táctiles existentes.

## Complexity Tracking

No hay violaciones a la constitución; no se requiere justificación.

| Violation | Why Needed | Simpler Alternative Rejected Because |
|-----------|------------|--------------------------------------|
| — | — | — |

## Fases de diseño

- **Fase 0 (research.md)**: decisiones D1–D10 sobre filtro en dominio,
  preferencia, filtrado client-side/server-side, badge compartido, accesibilidad
  y pruebas.
- **Fase 1 (data-model.md, contracts/ui-contracts.md, quickstart.md)**:
  entidades/estados de escucha, reglas de filtrado, clave de preferencia,
  contrato de UI y guía de validación end-to-end.
