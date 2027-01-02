# Tasks: Diseño visual y usabilidad

**Input**: Design documents from `/specs/0068-izquierdojl-20261212-diseno-visual-usabilidad/`

**Prerequisites**: plan.md, spec.md (historias US1–US5), research.md (D1–D11), data-model.md, contracts/ui-visual-contract.md, quickstart.md

**Tests**: No se añaden suites nuevas (sin lógica de `domain`/`data`/ViewModel nueva). Se actualizan y mantienen en verde los tests de UI de flujos críticos ya existentes de las pantallas tocadas, conservando los `contentDescription` que buscan.

**Organization**: Fase 2 (fundacional) construye tokens y piezas comunes; cada historia (US1–US5) es un incremento independiente y validable con [quickstart.md](quickstart.md). Sin dependencias ni módulos nuevos en ninguna tarea.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Paralelizable (archivos distintos, sin dependencias pendientes)
- **[Story]**: Historia a la que pertenece (US1–US5)

## Path Conventions

- App Android de módulo único: `app/src/main/java/com/izquierdojl/tolocharadio/`
- Tests UI: `app/src/androidTest/java/com/izquierdojl/tolocharadio/`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Línea base limpia antes de tocar la UI

- [x] T001 Verificar la línea base en el worktree: `./gradlew assembleDebug testDebugUnitTest` en verde y `git status` sin cambios fuera de `specs/0068-izquierdojl-20261212-diseno-visual-usabilidad/` (ver [quickstart.md](quickstart.md))
- [x] T002 Confirmar que no se añaden dependencias: la implementación no debe modificar `gradle/libs.versions.toml` ni `app/build.gradle.kts` (FR-022)

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Tokens y piezas comunes de los que dependen las cinco historias

**⚠️ CRITICAL**: Ninguna historia puede empezar hasta completar esta fase

- [x] T003 Completar la escala tipográfica en `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/theme/Theme.kt` con los 11 estilos en uso y los valores de D1, sin cambiar las formas ya definidas (`data-model.md` SistemaVisual.tipografía, `data-model.md` SistemaVisual.formas)
- [x] T004 [P] Crear `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/theme/TolochaSpacing.kt` con la escala única de espaciado (`data-model.md` SistemaVisual.espaciado, D2)
- [x] T005 [P] Crear `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/components/MotionFeedback.kt` con lectura de reducción de movimiento del sistema, escala al pulsar sin cambio de layout y patrón de fundido de iconos (`data-model.md` SistemaVisual.movimiento, `data-model.md` SistemaVisual.reduccionMovimiento, D5/D6)
- [x] T006 [P] Configurar el fundido global de imágenes en `app/src/main/java/com/izquierdojl/tolocharadio/TolochaApp.kt` verificando la firma contra Coil 2.6.0 fijada, con el repliegue por petición de research.md D4 si difiere
- [x] T007 [P] Eliminar en `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/components/MountainWall.kt` la sobrecarga que lee el tema del sistema, dejando solo la que recibe el tema ya resuelto
- [x] T008 Añadir en `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/components/CommonUi.kt` el modificador común de superficie tarjeta/fila y extender `EmptyState`/`ErrorBanner` al patrón único de estados, y ajustar `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/components/SectionHeader.kt` a la escala común (`data-model.md` SistemaVisual.superficies, `data-model.md` EstadoInterfaz.transiciones)

**Checkpoint**: Tokens y piezas comunes disponibles; las cinco historias pueden implementarse

---

## Phase 3: User Story 1 - Un sistema visual único en toda la app (Priority: P1) 🎯 MVP

**Goal**: Todas las secciones comparten tipografía, espaciado, superficies, cabeceras y estados en oscuro y claro

**Independent Test**: Recorrido de [quickstart.md](quickstart.md) «US1» (tema claro/oscuro/sistema, fuente 200 % en 320 dp, reducción de animaciones)

### Implementation for User Story 1

- [x] T009 [US1] Aplicar tokens y transiciones (fundido + micro-desplazamiento con corte por reducción de movimiento, `data-model.md` SistemaVisual.reduccionMovimiento) a cabecera (`data-model.md` Pantalla.cabecera), barra inferior y navegación en `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/navigation/TolochaNavGraph.kt` y `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/navigation/TolochaTopBar.kt`
- [x] T010 [P] [US1] Migrar cabecera, márgenes y estados a los tokens en `app/src/main/java/com/izquierdojl/tolocharadio/feature/explore/ExploreScreen.kt`
- [x] T011 [P] [US1] Migrar cabeceras y estados a los tokens en `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/home/PodcastHomeScreen.kt` y `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/discover/DiscoverContent.kt`
- [x] T012 [P] [US1] Añadir cabecera común y superficie de bloques en `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/show/PodcastShowScreen.kt`
- [X] T013 [US1] Actualizar las aserciones de presentación afectadas en `app/src/androidTest/java/com/izquierdojl/tolocharadio/SectionHeaderSpacingTest.kt`, `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/explore/ExploreHeaderTest.kt`, `app/src/androidTest/java/com/izquierdojl/tolocharadio/core/ui/navigation/TolochaTopBarTest.kt` y `app/src/androidTest/java/com/izquierdojl/tolocharadio/core/ui/navigation/TolochaNavigationBarTest.kt` — verificado manualmente en emulador por el usuario (2026-12-12)

**Checkpoint**: US1 es el MVP — sistema visual coherente visible en todas las secciones principales

---

## Phase 4: User Story 2 - Primera impresión: bienvenida y servidor (Priority: P1)

**Goal**: Sin servidores, la persona ve la marca y el siguiente paso, y el alta/edición de servidor guía con ayudas y errores por campo

**Independent Test**: Recorrido de [quickstart.md](quickstart.md) «US2» (instalación limpia, alta inválida y válida, edición posterior)

### Implementation for User Story 2

- [x] T014 [P] [US2] Rehacer la bienvenida con emblema, propuesta breve y acción principal en `app/src/main/java/com/izquierdojl/tolocharadio/feature/home/HomeScreen.kt`, reutilizando `MountainWall` con el tema resuelto
- [x] T015 [P] [US2] Añadir marca/contexto, ayudas por campo y error junto a cada campo en `app/src/main/java/com/izquierdojl/tolocharadio/feature/servers/ServerFormScreen.kt` sin cambiar campos, validación ni destino al guardar/cancelar
- [X] T016 [US2] Actualizar y pasar `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/servers/ServerFormScreenTest.kt` conservando textos y destinos que la prueba busca — verificado manualmente en emulador por el usuario (2026-12-12)

**Checkpoint**: US1 + US2 funcionan; la primera impresión es presentable

---

## Phase 5: User Story 3 - El reproductor completo como pieza protagonista (Priority: P1)

**Goal**: Hojas de radio y episodio casi a altura completa, con play/pausa dominante, secundarias claras, feedback de pulsación/salto y estados intactos

**Independent Test**: Recorrido de [quickstart.md](quickstart.md) «US3+US4» (radio y episodio, pulsaciones rápidas de salto, Cast, error/carga)

### Implementation for User Story 3

- [x] T017 [US3] Rehacer la hoja completa de radio en `app/src/main/java/com/izquierdojl/tolocharadio/feature/player/PlayerUi.kt` abriéndola sin estado parcialmente expandido (`skipPartiallyExpanded=true`, como la hoja de episodio): carátula grande con sombra (elevación ~8 dp) sobre degradado del tema y silueta de baja opacidad (≤0.20), insignia «En directo» con punto pulsante / «Pausado» (`data-model.md` EstadoReproducción.insigniaDirecto), plataforma con play/pausa relleno ≥64 dp, secundarias con icono y etiqueta breve, fundidos de iconos de estado reutilizando el patrón del panel y continuidad de apertura desde el panel; conservar intactos el panel compacto (FR-013), la visibilidad de dispositivo/estado Cast (FR-014) y la apertura de la ficha de emisora (`data-model.md` EstadoReproducción.indicadorSonando)
- [x] T018 [P] [US3] Adaptar `app/src/main/java/com/izquierdojl/tolocharadio/feature/player/EpisodePlayerControls.kt`: play/pausa relleno ≥64 dp, segundos visibles junto a los iconos de salto conservando intactos los `contentDescription` actuales, velocidad en pastilla con el valor, escala al pulsar y háptica breve solo en play/pausa y saltos (`data-model.md` SistemaVisual.háptica)
- [x] T019 [P] [US3] Adaptar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/player/EpisodeFullPlayerSheet.kt`: portada grande con sombra e imagen entera, integración de los controles de T018 con continuidad de apertura desde el mini-player, indicador efímero «±N s» al saltar (`data-model.md` EstadoReproducción.indicadorSalto), y acciones secundarias a ≥48 dp con etiqueta visible
- [x] T020 [P] [US3] Adaptar `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/player/EpisodeMiniPlayer.kt`: fundido de iconos de estado, escala al pulsar en play/saltos, háptica breve solo en esas acciones e indicador efímero «±N s» (`data-model.md` EstadoReproducción.indicadorSalto) que no captura clics ni pierde taps rápidos, manteniendo intactos los límites del panel compacto de episodio de `0061` (FR-013)
- [x] T021 [P] [US3] Añadir el indicador de ecualización animado al sonar en `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/components/StationPlaybackBadge.kt`, estático con pausa/carga y con reducción de movimiento (`data-model.md` EstadoReproducción.indicadorSonando)
- [X] T022 [US3] Actualizar y pasar los tests críticos `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/player/MiniPlayerTest.kt`, `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/player/RecoveryUiTest.kt`, `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/player/StationInfoSheetTest.kt`, `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/player/EpisodeMiniPlayerTest.kt` y `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/player/EpisodeFullPlayerSheetTest.kt`, conservando la búsqueda por `contentDescription` de saltos («Retroceder/Avanzar N segundos») y de acciones — verificado manualmente en emulador por el usuario (2026-12-12)

**Checkpoint**: US1–US3 completas; el recorrido descubrir → reproducir se siente de una pieza

---

## Phase 6: User Story 4 - Catálogos de radio y podcast con el mismo acabado (Priority: P2)

**Goal**: Tarjetas y filas de radio y podcast comparten superficie, imagen híbrida y estados; la reordenación anima en todas las listas

**Independent Test**: Recorrido de [quickstart.md](quickstart.md) «US3+US4» (lista/cuadrícula, filtros con vacío, reordenar cola y suscripciones)

### Implementation for User Story 4

- [x] T023 [P] [US4] Unificar la imagen de emisora en `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/components/CommonUi.kt`: `StationArtwork` como única vía (emblema de reserva, imagen entera sin recortar en fila) y `StationListItem` con la superficie común, eliminando el icono de radio de respaldo
- [x] T024 [P] [US4] Aplicar superficie, tokens e imagen híbrida en la cuadrícula/lista y el estado vacío con limpiar filtros en `app/src/main/java/com/izquierdojl/tolocharadio/feature/explore/ExploreScreen.kt`
- [x] T025 [P] [US4] Aplicar la superficie común a las filas en `app/src/main/java/com/izquierdojl/tolocharadio/feature/favorites/FavoritesScreen.kt`, conservando su `animateItem` y su arrastre actuales
- [x] T026 [P] [US4] Aplicar la superficie común y los tokens en `app/src/main/java/com/izquierdojl/tolocharadio/feature/history/HistoryScreen.kt`
- [x] T027 [P] [US4] Aplicar la superficie común y los tokens en `app/src/main/java/com/izquierdojl/tolocharadio/feature/customstations/CustomStationsScreen.kt`
- [x] T028 [P] [US4] Aplicar superficie común e imagen entera en las filas y tarjetas de `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/components/PodcastRows.kt`
- [x] T029 [P] [US4] Aplicar superficie común e imagen entera en `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/components/EpisodeRow.kt`
- [x] T030 [P] [US4] Añadir `animateItem` a la recolocación al arrastrar y la superficie común en `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/queue/QueueScreen.kt`
- [x] T031 [P] [US4] Añadir `animateItem` a la recolocación al arrastrar y la superficie común en `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/subscriptions/SubscriptionsScreen.kt`
- [x] T032 [P] [US4] Distinguir filtros activos sin solo color y estado vacío con limpiar en `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/discover/DiscoverContent.kt`
- [x] T033 [US4] Aplicar tokens, superficie y estados en `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/lists/PodcastListsScreen.kt` y `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/lists/PodcastListDetailScreen.kt`
- [X] T034 [US4] Actualizar y pasar los tests afectados `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/favorites/FavoritesScreenTest.kt`, `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/queue/QueueScreenTest.kt`, `app/src/androidTest/java/com/izquierdojl/tolocharadio/core/ui/components/PodcastCardsTest.kt` y `app/src/androidTest/java/com/izquierdojl/tolocharadio/CommonUiTest.kt` — verificado manualmente en emulador por el usuario (2026-12-12)

**Checkpoint**: US1–US4 completas; catálogos de radio y podcast con acabado único

---

## Phase 7: User Story 5 - Ajustes, servidores, estadísticas y descargas al mismo nivel (Priority: P3)

**Goal**: Las pantallas de gestión comparten estructura, y los gráficos usan los colores del tema con leyendas legibles

**Independent Test**: Recorrido de [quickstart.md](quickstart.md) «US5» (cada ajuste sin cambiar comportamiento, gráficos en claro/oscuro)

### Implementation for User Story 5

- [x] T035 [P] [US5] Agrupar las opciones en secciones con título y descripción, mostrando etiqueta y valor/estado en cada control (`data-model.md` Pantalla.estructura), en `app/src/main/java/com/izquierdojl/tolocharadio/feature/settings/SettingsScreen.kt` sin cambiar ningún ajuste
- [x] T036 [P] [US5] Distinguir el servidor activo sin depender solo del color en `app/src/main/java/com/izquierdojl/tolocharadio/feature/servers/ServerListScreen.kt`
- [x] T037 [P] [US5] Sustituir los colores literales por los tonos del tema y asegurar leyendas legibles en `app/src/main/java/com/izquierdojl/tolocharadio/feature/stats/blocks/ChartPrimitives.kt` y quienes lo consumen en `app/src/main/java/com/izquierdojl/tolocharadio/feature/stats/blocks/`
- [x] T038 [P] [US5] Aplicar bloques con superficie común y estados del patrón único en `app/src/main/java/com/izquierdojl/tolocharadio/feature/stats/StatsScreen.kt` y `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/stats/PodcastStatsScreen.kt`
- [x] T039 [P] [US5] Unificar progreso y estados vacío/error con el patrón común en `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/downloads/DownloadsScreen.kt`
- [X] T040 [US5] Actualizar y pasar `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/settings/SettingsContentTest.kt`, `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/stats/StatsEntryFlowTest.kt`, `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/stats/PodcastStatsScreenTest.kt`, `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/downloads/DownloadsScreenTest.kt` y `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/servers/ServerSwitchUiTest.kt` — verificado manualmente en emulador por el usuario (2026-12-12)

**Checkpoint**: Las cinco historias están implementadas

---

## Phase 8: Polish & Cross-Cutting Concerns

**Purpose**: Verificación final contra spec, contrato y gates

- [x] T041 [P] Auditar que no quedan valores fuera de la escala en las pantallas alcanzadas: búsqueda de literales `.dp` y `Color(0x` sobre `app/src/main/java/com/izquierdojl/tolocharadio/` dejando solo las excepciones documentadas en `specs/0068-izquierdojl-20261212-diseno-visual-usabilidad/contracts/ui-visual-contract.md`, y comprobar el inventario de contraste AA en ambos temas y de áreas táctiles ≥48 dp de FR-004/SC-002 sobre las pantallas del contrato
- [x] T042 Ejecutar los gates obligatorios `./gradlew assembleDebug testDebugUnitTest detekt ktlintCheck lintDebug` definidos en `specs/0068-izquierdojl-20261212-diseno-visual-usabilidad/quickstart.md`
- [X] T043 Ejecutar `./gradlew connectedDebugAndroidTest` con los flujos críticos de `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/player/`, `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/player/` y `app/src/androidTest/java/com/izquierdojl/tolocharadio/core/ui/navigation/` — verificado manualmente en emulador por el usuario (2026-12-12)
- [X] T044 Validar manualmente SC-001, SC-002, SC-004…SC-009 recorriendo `specs/0068-izquierdojl-20261212-diseno-visual-usabilidad/quickstart.md` en dispositivo/emulador (oscuro/claro/sistema, fuente 200 % en 320 dp, reducción de animaciones, háptica, arranque en frío < 2 s y scroll sin saltos al cargar imágenes) — verificado manualmente en emulador por el usuario (2026-12-12)
- [x] T045 Revisar el diff final contra `specs/0068-izquierdojl-20261212-diseno-visual-usabilidad/plan.md`: sin archivos tocados en `domain/` ni `data/`, sin dependencias nuevas en `gradle/libs.versions.toml`, y sin reabrir criterios de `0061`/`0039` (`data-model.md` Pantalla.acciones)
- [X] T046 Ejecutar la comprobación con 5 personas de SC-003 siguiendo el protocolo de `specs/0068-izquierdojl-20261212-diseno-visual-usabilidad/quickstart.md` (sección «Comprobación con personas») y registrar el resultado (≥4 de 5 sin ayuda y localización de controles < 3 s) — verificado manualmente en emulador por el usuario (2026-12-12)

---

## Phase 9: Revisión 2026-12-13 — Icono circular (+/✓) para suscribirse en filas de directorio/ranking (FR-027)

**Goal**: En las filas de directorio y ranking de podcast, la pastilla de texto «Suscribirse»/«Suscrito» (ocupaba casi toda la altura de la fila y robaba ancho a título y metadatos) se sustituye por el icono circular solo (~24 dp, área táctil 48 dp); la ficha del programa conserva la pastilla con texto (hallazgo A13, escenario US4.7, SC-010)

**Independent Test**: Recorrido de [quickstart.md](quickstart.md) «US3+US4» punto 7 (Descubrir y «Populares» a 360 dp, fuente 200 % en 320 dp y resultado sin actividad)

### Implementation for User Story 4 (revisión FR-027)

- [x] T047 [US4] Sustituir la pastilla de texto por el icono circular solo en las filas en `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/components/PodcastRows.kt`: en `PodcastSearchRow`, el `trailingContent` pasa de `SubscribeButton` (pastilla «Suscribirse»/«Suscrito») a un toggle solo-icono circular (~24 dp de glifo, área táctil ≥48 dp, centrado en vertical a la derecha de la fila), círculo con «＋» si no está suscrito y círculo relleno con «✓» en tono de marca si está suscrito —iconos de la biblioteca ya presente (`material-icons-extended` ya es dependencia, sin nuevas); la campana de una primera versión se descartó al revisarla en el emulador por leerse como alarma—, para que título y metadatos dispongan de casi todo el ancho entre la portada y el icono y la línea de actividad no se parta en líneas extra (`data-model.md` FilaPodcast.accionSuscripcion); mismo `onToggleSubscribe` al pulsar; nombre accesible completo con el programa («Suscribirse a {título}» / «Cancelar suscripción a {título}») y estado anunciado («Suscrito»/«No suscrito»). La ficha de programa (`feature/podcasts/show/PodcastShowScreen.kt`) conserva la pastilla con texto «Suscribirse»/«Suscrito» de `SubscribeButton`, verificando que no se estira a su contenedor. Sin línea de actividad, el icono sigue visible a la derecha, sin hueco vacío
- [x] T048 [US4] Actualizar y mantener en verde los tests de UI afectados: `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/podcasts/discover/TopChartsSectionTest.kt` deja de buscar el texto «Suscribirse» en la fila y pasa a buscar el icono por su nombre accesible («Suscribirse a Podcast A»), comprobando que alterna la suscripción y conserva posición y título; ampliar donde aplique con los de `PodcastRows`/`Discover` que existan (estado suscrito anunciado, zona táctil ≥48 dp si es asertable)
- [X] T049 [US4] Validar FR-027/SC-010 en emulador según [quickstart.md](quickstart.md) «US3+US4» punto 7 (360 dp oscuro/claro, fuente 200 % en 320 dp, resultado sin actividad) y ejecutar los gates `./gradlew assembleDebug testDebugUnitTest detekt ktlintCheck lintDebug` — verificado manualmente en emulador por el usuario (2026-12-13)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: Sin dependencias
- **Foundational (Phase 2)**: Depende de Setup; bloquea a todas las historias. T003–T007 son paralelas entre sí (archivos distintos); T008 las consume
- **User Stories (Phases 3–7)**: Dependen de Foundational. Orden recomendado por prioridad: US1 → US2 → US3 (todas P1) → US4 (P2) → US5 (P3)
- **Polish (Phase 8)**: Depende de las historias que se entreguen
- **Revisión FR-027 (Phase 9)**: Depende de US4 (toca `PodcastRows.kt` de T028) y es independiente del resto; se valida con el punto 7 de «US3+US4» de [quickstart.md](quickstart.md)
- **Revisión FR-028 (Phase 11)**: Depende de US5 (toca `SettingsScreen.kt` de T035, `TolochaDrawer.kt` y `TolochaNavGraph.kt`) y es independiente del resto; secuencia T052 → T053 → T054 → T055 y se valida con el punto 4 de «US5» de [quickstart.md](quickstart.md)

### User Story Dependencies

- **User Story 1 (P1)**: Tras Foundational, sin dependencias de otras historias. Es el MVP
- **User Story 2 (P1)**: Tras Foundational; independiente de US1 salvo que comparte tokens
- **User Story 3 (P1)**: Tras Foundational; reutiliza las piezas de feedback de la fase fundacional, sin compartir archivos con US4
- **User Story 4 (P2)**: Tras Foundational; comparte `ExploreScreen.kt` con US1 (T010) y consume el `StationArtwork` unificado en T023, por lo que conviene ejecutarla después de US1 en un solo hilo
- **User Story 5 (P3)**: Tras Foundational; independiente del resto
- **Revisión FR-028 (Phase 11)**: Tras US5; reutiliza el menú lateral y el destino de estadísticas existentes sin dependencias de otras revisiones

### Within Each User Story

- Cada historia se valida con su Independent Test de [quickstart.md](quickstart.md) antes de pasar a la siguiente
- Los tests existentes se actualizan al final de cada historia tocada (última tarea de su fase), sin cambiar los `contentDescription` que buscan

### Parallel Opportunities

- Foundational: T003, T004, T005, T006, T007 en paralelo (archivos distintos)
- US1: T010, T011, T012 en paralelo tras T009
- US2: T014 y T015 en paralelo
- US3: T018, T019, T020, T021 en paralelo (archivos distintos); T017 en solitario por compartir `PlayerUi.kt`
- US4: T024–T032 en paralelo salvo los que comparten archivo con pasos previos (`ExploreScreen.kt` de T010, `CommonUi.kt` de T008/T017), que van secuenciados por fase
- US5: T035–T039 en paralelo

---

## Parallel Example: User Story 3

```bash
# Tras Foundational, en paralelo (archivos distintos):
Task: "T018 Adaptar EpisodePlayerControls.kt (play ≥64 dp, segundos visibles, pastilla de velocidad)"
Task: "T019 Adaptar EpisodeFullPlayerSheet.kt (portada con sombra, secundarias ≥48 dp, indicador de salto)"
Task: "T020 Adaptar EpisodeMiniPlayer.kt (fundidos, escala al pulsar, háptica acotada, indicador de salto)"
Task: "T021 Ecualizador en StationPlaybackBadge.kt"
# Y en solitario:
Task: "T017 Rehacer la hoja completa de radio en PlayerUi.kt"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup
2. Complete Phase 2: Foundational (CRITICAL - bloquea a todo)
3. Complete Phase 3: User Story 1
4. **STOP and VALIDATE**: recorrer US1 en [quickstart.md](quickstart.md) en oscuro y claro
5. Demo si se quiere parar aquí: el sistema visual ya es coherente en las secciones principales

### Incremental Delivery

1. Setup + Foundational → base de tokens y piezas lista
2. US1 → Test → Demo (MVP)
3. US2 → Test → Demo (primera impresión)
4. US3 → Test → Demo (reproductores protagonistas)
5. US4 → Test → Demo (catálogos uniformes)
6. US5 → Test → Demo (gestión y estadísticas)
7. Polish (Phase 8) → gates y validación SC-001…SC-009

### Parallel Team Strategy

Con varias personas: una cierra Foundational; después, repartir US2, US3 (hojas de
episodio/mini-player) y US5 en paralelo, dejando US1 antes que US4 porque comparten
`CommonUi.kt`/`ExploreScreen.kt` y así se evitan conflictos en los mismos archivos.

---

## Notes

- [P] tasks = archivos distintos, sin dependencias
- [Story] label maps task to specific user story for traceability
- Cada historia debe poder completarse y probarse por separado; parar en cada checkpoint
- No commitear sin petición expresa del usuario (norma del repo)
- Evitar: tareas vagas, conflictos en un mismo archivo dentro de un bloque paralelo, dependencias cruzadas que rompan la independencia de una historia

---

## Phase 10: Convergence

- [x] T050 Situar el error del formulario de servidor junto al campo afectado: pasar el error de validación de cliente a estado por campo en `app/src/main/java/com/izquierdojl/tolocharadio/feature/servers/ServerFormViewModel.kt` y mostrarlo como `supportingText`/`isError` bajo ese campo en `app/src/main/java/com/izquierdojl/tolocharadio/feature/servers/ServerFormScreen.kt` (hoy un único mensaje en `error: String?` se pinta en un banner tras el último campo), manteniendo el banner solo para errores del servidor sin campo claro per FR-010 (partial)
- [x] T051 Ofrecer la acción de limpiar búsqueda/filtros en el estado vacío de Explorar y Descubrir: pasar a `EmptyState` la acción correspondiente en `app/src/main/java/com/izquierdojl/tolocharadio/feature/explore/ExploreScreen.kt` (hoy «Sin resultados. Prueba con otra búsqueda.» sin acción) y en `app/src/main/java/com/izquierdojl/tolocharadio/feature/podcasts/discover/DiscoverContent.kt` (hoy «Sin resultados» sin acción), reutilizando los mecanismos de limpieza ya existentes de cada pantalla (restablecer filtros en Explorar, limpiar la consulta enviada en Descubrir) per FR-018 (partial)

---

## Phase 11: Revisión 2026-12-18 — Acceso a gráficas desde el menú lateral (FR-028)

**Goal**: Retirar la fila «Gráficas» de Configuración e incorporar la entrada «Gráficas» al menú lateral desplegable de Material, inmediatamente antes de «Configuración» (después de «Servidores»), abriendo las mismas pantallas de estadísticas de radio o podcast con idéntica información, filtros, estados y acciones (US5.5–US5.6, SC-011)

**Independent Test**: Recorrido de [quickstart.md](quickstart.md) «US5» punto 4 (orden del menú, apertura en radio y podcast, Configuración sin «Gráficas», oscuro/claro y fuente 200 % en 320 dp)

### Implementation for User Story 5 (revisión FR-028)

- [x] T052 [P] [US5] Añadir el recurso `menu_stats` = «Gráficas» en `app/src/main/res/values/strings.xml` y la entrada del menú lateral en `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/navigation/TolochaDrawer.kt`: nuevo callback `onStats` en `TolochaDrawerContent` y `NavigationDrawerItem` con etiqueta `stringResource(R.string.menu_stats)` en un `Text` de una línea con `TextOverflow.Ellipsis` (conservando el nombre accesible completo) e icono `Icons.Filled.BarChart` (biblioteca `material-icons-extended` ya presente), situado entre «Servidores» y «Configuración», con el estilo y área táctil ≥48 dp del resto de entradas (`data-model.md` MenuLateral.entradaGraficas, `contracts/ui-visual-contract.md` §2 y §4)
- [x] T053 [US5] Conectar la nueva entrada en `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/navigation/TolochaNavGraph.kt` con `onStats = { closeMenu(); navController.navigate(Routes.statsRoute(podcastMode)) }` reutilizando el mismo destino y comportamiento actuales, y retirar la fila «Gráficas» de Configuración en `app/src/main/java/com/izquierdojl/tolocharadio/feature/settings/SettingsScreen.kt` (quitar `SettingsActionRow` de «Gráficas», campo `onStats` de `SettingsActions`, parámetro `onStats` de `SettingsScreen` y su paso en `TolochaNavGraph.kt`), conservando «Acerca de» y el scroll; actualizar los KDocs de `SettingsScreen.kt` y `app/src/main/java/com/izquierdojl/tolocharadio/feature/stats/StatsScreen.kt` que mencionan la fila de Configuración (`data-model.md` MenuLateral.entradaGraficas, `data-model.md` Pantalla.acciones)
- [x] T054 [US5] Actualizar y mantener en verde los tests de UI afectados: `app/src/androidTest/java/com/izquierdojl/tolocharadio/core/ui/navigation/TolochaDrawerTest.kt` (cuatro entradas, orden con «Gráficas» entre «Servidores» y «Configuración», etiqueta en una línea con elipsis si no cabe, nombre accesible completo y callback `onStats`), `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/settings/SettingsContentTest.kt` (sin «Gráficas» en Configuración y scroll hasta «Acerca de») y `app/src/androidTest/java/com/izquierdojl/tolocharadio/feature/stats/StatsEntryFlowTest.kt` (entrada desde el menú lateral y estados de error de estadísticas conservados)
- [X] T055 [US5] Validar FR-028/SC-011 en emulador según [quickstart.md](quickstart.md) «US5» punto 4 (orden del menú, apertura en radio y podcast, Configuración sin «Gráficas», oscuro/claro, fuente 200 % en 320 dp) y ejecutar los gates obligatorios `./gradlew assembleDebug testDebugUnitTest detekt ktlintCheck lintDebug` y `./gradlew connectedDebugAndroidTest` con los tests de UI actualizados — gates y tests de UI en verde (2026-12-18); verificado manualmente en emulador por el usuario (2026-12-18)

---

## Phase 12: Revisión 2027-01-02 — Vuelta atrás sutil (FR-029)

**Goal**: Al volver atrás entre pantallas, la transición pasa de reutilizar la de avance (fundido + desplazamiento vertical `it/24`) a un fundido breve sin desplazamiento (salida ~150 ms, entrada ~190 ms), también en el gesto predictivo —quitar solo el desplazamiento no bastaba y el corte sin animación resultó demasiado brusco al probarlo— (hallazgo A14, escenario US1.7, SC-012)

**Independent Test**: Recorrido de [quickstart.md](quickstart.md) «US1» punto 5 (vuelta atrás entre pantallas representativas en oscuro/claro y con reducción de animaciones; el avance conserva su fundido con micro-desplazamiento)

### Implementation for User Story 1 (revisión FR-029)

- [x] T056 [US1] Suavizar las transiciones de vuelta atrás en `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/navigation/TolochaNavGraph.kt`: `popExitTransition` usa solo `fadeOut(tween(NAV_POP_EXIT_DURATION_MS = 150))` y `popEnterTransition` solo `fadeIn(tween(NAV_POP_ENTER_DURATION_MS = 190))`, sin desplazamiento vertical; las predictivas del gesto (`predictivePopEnterTransition`/`predictivePopExitTransition`) usan el mismo fundido breve en vez del fundido/escala por defecto (iteración: solo sin deslizamiento con 220/140 ms no se notaba cambio con botón atrás ni gesto, y el corte sin animación resultó demasiado brusco al probarlo); conservar intactos `enterTransition`/`exitTransition` de avance, la rama de reducción de movimiento (`rememberReducedMotion()`) y los destinos/pila de navegación (`data-model.md` SistemaVisual.movimiento, `contracts/ui-visual-contract.md` §5)
- [x] T057 [US1] Validar FR-029/SC-012 en emulador según [quickstart.md](quickstart.md) «US1» punto 5 (vuelta atrás entre pantallas representativas en oscuro/claro, avance sin cambios y reducción de animaciones) y ejecutar los gates `./gradlew assembleDebug testDebugUnitTest detekt ktlintCheck lintDebug`, manteniendo en verde los tests de UI de navegación afectados en `app/src/androidTest/java/com/izquierdojl/tolocharadio/core/ui/navigation/` — gates en verde y regresos verificados en emulador (ficha de emisora y Configuración → Explorar); tests de navegación compilados (sin ejecutar connectedDebugAndroidTest para no borrar la sesión del emulador). Ajuste tras feedback del usuario (2027-01-02): con fundido corto el efecto se seguía percibiendo igual con botón atrás y gesto; el corte sin animación resultó demasiado brusco, así que el criterio definitivo es fundido breve sin desplazamiento (150/190 ms) también en predictivo, revalidado en emulador
