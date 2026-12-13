# Implementation Plan: Diseño visual y usabilidad

**Branch**: `0068-izquierdojl-20261212-diseno-visual-usabilidad` (desde `main` `fa37018` en el checkout principal) | **Date**: 2026-12-12 | **Spec**: [spec.md](spec.md) — directorio `specs/0068-izquierdojl-20261212-diseno-visual-usabilidad/`

**Input**: Feature specification from `/specs/0068-izquierdojl-20261212-diseno-visual-usabilidad/spec.md`

## Summary

Cerrar el sistema visual de la app y aplicarlo a todas las pantallas, reutilizando la
base actual (tema M3 con tokens propios de `0061`, componentes comunes, Coil, APIs de
animación del BOM de Compose ya fijado) y sin tocar lógica, datos ni navegación:
escala tipográfica completa y escala de espaciado por tokens; superficies extendidas a
filas y bloques; placeholder de imagen único con presentación híbrida (recorte solo en
carátula de tarjeta, entera en fila/ficha/player); estados carga/vacío/error unificados;
primera impresión (inicio pública y formulario de servidor) con marca y ayudas; y unos
reproductores completos protagonistas en hoja inferior casi a altura completa (clarificado
Q2) con feedback de pulsación (escala + fundidos), háptica breve acotada a play/pausa y
saltos (Q5), indicador efímero `±N s`, ecualizador al sonar y respeto real a la reducción
de animaciones del sistema. Decisiones detalladas en [research.md](research.md) (D1–D10),
[inventario visual y contratos](contracts/ui-visual-contract.md) y validación en
[quickstart.md](quickstart.md). Alcance de layouts según clarificación Q1 (opción B):
sistema común en todo + ajustes locales solo donde la auditoría lo justifica.
Revisión 2026-12-13 (FR-027, hallazgo A13): en las filas de directorio/ranking de podcast
la pastilla de texto «Suscribirse»/«Suscrito» se sustituye por el icono circular solo
(~24 dp, área táctil 48 dp; «＋» = pendiente, «✓» relleno = suscrito), devolviendo casi
todo el ancho al título y los metadatos; la ficha del programa conserva la pastilla con
texto. Se implementa en `PodcastRows.kt` con la biblioteca de iconos ya presente, sin
dependencias ni cambios de comportamiento (tareas T047–T049 de [tasks.md](tasks.md)).

## Technical Context

**Language/Version**: Kotlin (JVM target 17), único lenguaje de producción

**Primary Dependencies**: Jetpack Compose + Material 3 (BOM 2026.05.00), Hilt, Retrofit +
OkHttp + kotlinx.serialization, Room, DataStore, corrutinas + Flow, Coil 2.6.0,
Media3/ExoPlayer (sin cambios: solo cambia la presentación de sus estados)

**Storage**: Sin cambios (Room/DataStore/`EncryptedSharedPreferences` intactos)

**Testing**: JUnit 5 + Turbine + MockK (`testDebugUnitTest`); Compose UI solo flujos
críticos (`connectedDebugAndroidTest`: mini-player, reproductores completos de radio y
episodio, navegación). Al no tocar `domain`/`data`/ViewModels no hay lógica nueva que
exija tests unitarios Red-Green (constitución III); los componentes visuales nuevos
(ecualizador, escala al pulsar, indicador de salto) se cubren por los tests de UI
críticos existentes actualizados y la revisión visual de [quickstart.md](quickstart.md)

**Target Platform**: Android, `minSdk` 26, `compileSdk`/`targetSdk` 37

**Project Type**: mobile-app (módulo único `app`, features espejo de la web)

**Performance Goals**: arranque en frío < 2 s en gama media (constitución, SC-006);
scroll de listas largas sin tirones; imágenes con hueco reservado (sin saltos); como
mucho una animación continua a la vez (el ecualizador de la reproducción activa)

**Constraints**: HTTPS-only y sin PII (sin cambios); sin dependencias ni módulos nuevos
(FR-022, constitución V); sin cambios de rutas, destinos, permisos, contrato de red ni
modelo de datos (FR-021); conservar los criterios cerrados de `0061`/`0039` (FR-023);
UI en español; gates obligatorios (`assembleDebug`, `testDebugUnitTest`,
`detekt ktlintCheck lintDebug`)

**Scale/Scope**: 22 pantallas de contenido/gestión inventariadas en el contrato visual,
5 historias (P1 sistema + primera impresión + reproductores, P2 catálogos, P3 gestión y
estadísticas), 15 llamadas `AsyncImage` afectadas por el fundido global, 3 listas con
reordenación animada (favoritas ya hecha, cola y suscripciones)

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principio | Aplicación en esta feature | Estado pre-diseño | Estado post-diseño |
|-----------|----------------------------|-------------------|--------------------|
| I. MVVM + Clean | Solo capa `ui`/`feature` (pantallas y componentes `core/ui`); ningún ViewModel, caso de uso ni repositorio cambian; los estados efímeros nuevos (indicador de salto, reducción de movimiento) viven en la UI, sin `Context` de Activity en ViewModels | ✅ | ✅ |
| II. Stack Kotlin/Compose M3/Media3 | Todo en Compose + Material 3 con el tema existente ampliado (tipografía/espaciado propios); sin XML/Vistas nuevas; el reproductor sigue siendo Media3 y Cast sin tocar su ruta: solo cambian hojas, controles y feedback visual | ✅ | ✅ |
| III. Calidad Test-First | Sin lógica de `domain`/`data`/ViewModel nueva ni cambiada, no aplica Red-Green; se exigen en verde los tests de UI de flujos críticos existentes (mini-player radio/episodio, hoja completa de episodio, navegación) actualizados solo donde cambie la presentación, conservando los `contentDescription` buscados por los tests; CI con detekt/ktlint/lint | ✅ | ✅ |
| IV. Errores robustos | Estados de carga/vacío/error/reconexión conservan mensaje y acción (reintentar, cancelar, editar servidor) en panel y hojas; el patrón visual único (FR-007) no altera el mapeo de errores ni los textos de estado fijados por specs anteriores; sin logs nuevos | ✅ | ✅ |
| V. Simplicidad (YAGNI) | Cero dependencias y cero módulos nuevos (FR-022): tokens propios como los de `0061`, piezas comunes de animación/feedback, y se elimina código muerto (sobrecarga de `MountainWall` que ignoraba el tema de la app). Tres consumidores reales justifican cada pieza común nueva (D6) | ✅ | ✅ |

Sin violaciones: no se requiere tabla de justificación en Complexity Tracking.
La reevaluación post-diseño mantiene los cinco principios en ✅ (los artefactos de
diseño no introducen accesos a Android fuera de la capa de UI ni estado nuevo en dominio).

## Project Structure

### Documentation (this feature)

```text
specs/0068-izquierdojl-20261212-diseno-visual-usabilidad/
├── plan.md              # This file
├── research.md          # Phase 0 output (D1–D10)
├── data-model.md        # Phase 1 output (tokens y conceptos presentacionales)
├── quickstart.md        # Phase 1 output (validación)
├── contracts/
│   └── ui-visual-contract.md
├── checklists/
│   └── requirements.md
└── tasks.md             # Phase 2 output (NO creado por /speckit-plan)
```

### Source Code (repository root)

```text
app/src/main/java/com/izquierdojl/tolocharadio/
├── TolochaApp.kt                        # MODIFICAR: fundido global de imágenes (D4)
├── core/ui/
│   ├── theme/
│   │   ├── Theme.kt                     # MODIFICAR: escala tipográfica completa (D1)
│   │   ├── TolochaSpacing.kt            # NUEVO: escala de espaciado por tokens (D2)
│   │   └── TolochaColors.kt             # Sin cambio: se reutilizan sus tokens (D3)
│   ├── components/
│   │   ├── CommonUi.kt                  # MODIFICAR: StationArtwork único (Fit+placeholder),
│   │   │                                #   StationListItem con superficie, vacío/error
│   │   ├── SectionHeader.kt             # MODIFICAR menor: jerarquía desde la escala común
│   │   ├── StationPlaybackBadge.kt      # MODIFICAR: ecualizador al sonar (D8)
│   │   ├── PodcastRows.kt               # MODIFICAR: superficie común e imagen entera
│   │   ├── EpisodeRow.kt                # MODIFICAR: superficie común e imagen entera
│   │   ├── MountainWall.kt              # MODIFICAR: eliminar sobrecarga que ignora el tema; usar la del tema resuelto (D9)
│   │   └── MotionFeedback.kt            # NUEVO: escala al pulsar, reducción de movimiento,
│   │                                    #   indicador efímero de salto, hitos de iconos (D5–D8)
│   └── navigation/
│       └── TolochaNavGraph.kt           # MODIFICAR: fundido + micro-desplazamiento y su corte con reducción (D5/D6)
├── feature/
│   ├── home/HomeScreen.kt               # MODIFICAR: bienvenida con emblema (US2)
│   ├── servers/                         # MODIFICAR: ayudas/errores por campo y marca en el formulario; activo distinguible en la lista (US2/US5)
│   ├── explore/ExploreScreen.kt         # MODIFICAR: tokens, chips y estados (US4)
│   ├── favorites/FavoritesScreen.kt     # MODIFICAR: tokens y superficie de filas (US4)
│   ├── history/HistoryScreen.kt         # MODIFICAR: tokens y superficie de filas (US4)
│   ├── customstations/CustomStationsScreen.kt # MODIFICAR: tokens y superficie de filas (US4)
│   ├── podcasts/
│   │   ├── home/PodcastHomeScreen.kt    # MODIFICAR: tokens y estados (US1/US4)
│   │   ├── discover/                    # MODIFICAR: chips de filtro y estados (US4)
│   │   ├── subscriptions/SubscriptionsScreen.kt # MODIFICAR: superficie de filas y animateItem al reordenar (US4)
│   │   ├── queue/QueueScreen.kt         # MODIFICAR: superficie, animateItem y feedback (US3/US4)
│   │   ├── lists/                       # MODIFICAR: tokens, superficie y estados (US4)
│   │   ├── show/PodcastShowScreen.kt    # MODIFICAR: cabecera y bloques comunes (US1)
│   │   ├── downloads/DownloadsScreen.kt # MODIFICAR: patrón de progreso/estados (US5)
│   │   ├── stats/PodcastStatsScreen.kt  # MODIFICAR: bloques y colores del tema (US5)
│   │   └── player/
│   │       ├── EpisodeMiniPlayer.kt     # MODIFICAR: fundidos de icono, escala al pulsar, indicador de salto, háptica acotada (US3)
│   │       └── EpisodeFullPlayerSheet.kt# MODIFICAR: portada con sombra, secundarias a 48 dp con etiqueta (US3)
│   ├── player/
│   │   ├── PlayerUi.kt                  # MODIFICAR: hoja completa protagonista (carátula grande, insignia en directo, plataforma de controles), fundidos y háptica (US3)
│   │   ├── FullPlayerControls.kt        # NUEVO: insignia «En directo» y pastillas de acciones secundarias (extraídas de PlayerUi.kt al crecer el archivo)
│   │   └── EpisodePlayerControls.kt     # MODIFICAR: play dominante ≥64 dp, segundos visibles en saltos, velocidad en pastilla (US3)
│   ├── settings/SettingsScreen.kt       # MODIFICAR: secciones agrupadas con descripción (US5)
│   └── stats/                           # MODIFICAR: colores del tema en gráficos (ChartPrimitives) y bloques (US5)
└── app/src/androidTest/.../player/, .../navigation/  # ACTUALIZAR solo aserciones de presentación si cambian (conservando contentDescription)
```

**Structure Decision**: módulo único `app` (constitución I/V); todo el cambio vive en
`core/ui/` (tema y componentes comunes) y en las pantallas `feature/` existentes, espejo
de la estructura actual. Sin archivos en `domain/` ni `data/`. Tests en
`app/src/androidTest/...` solo para los flujos críticos ya cubiertos.

## Complexity Tracking

> Sin violaciones de constitución; tabla no aplicable.
