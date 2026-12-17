# Research: Previsualización de podcasts desde Descubrir

**Date**: 2026-12-17
**Feature**: `specs/0070-izquierdojl-20261217-podcast-preview-discover`
**Input**: [spec.md](spec.md) + código actual + implementación web de referencia en
`/home/jlizquierdo/soft/tolocharadio/apps/web/src/components/podcasts/PodcastPreviewDialog.tsx`
y `PodcastSearch.tsx`.

## Resumen de decisiones

| ID | Decisión | Impacto |
|---|---|---|
| D1 | `ModalBottomSheet` (Material 3) con contenido desplazable | Patrón de la app; cubre botón/atrás/toque fuera/arrastre |
| D2 | Nuevo `PodcastPreviewViewModel` con estado sellado | Separa el ciclo de vida de la previsualización de Descubrir |
| D3 | Reutilizar `PodcastSubscriptionsRepo.resolveFeed` y `SubscribePodcastUseCase` | Cero endpoints/DTOs nuevos; paridad web |
| D4 | Invalidación del inicio mediante `EpisodesRepo.homeInvalidated` + `invalidateHome()` | El inicio no tiene caché persistente; se refresca su ViewModel |
| D5 | `PodcastSearchRow` clicable con `onOpen`; botón de suscripción conserva su acción | Toque en tarjeta/título abre; suscripción no propaga |
| D6 | Fila compacta propia `PreviewEpisodeRow` (no `EpisodeRow`) | Única acción permitida: reproducir/pausar/reintentar |
| D7 | Reutilizar `EpisodePlayerViewModel` a ámbito de Activity y añadir `failed` a `EpisodePlayerUi` | Sin reproductor nuevo; cola actual intacta |
| D8 | `DiscoverScreen` recibe `onOpenShow` y navega a `Routes.podcastShow(id)` | Ficha existente sin cambios de comportamiento |
| D9 | Cierre accesible + limpieza de estado y cancelación de trabajos | Cierre por botón/atrás/gesto/toque fuera; sin respuestas tardías |
| D10 | Tests unitarios de ViewModel/repo y Compose UI de contenido/hoja/flujo | Cobertura completa de FR-012 sin red en instrumentación |

## D1 — Presentación: hoja modal inferior

**Decisión**: usar `ModalBottomSheet` de Material 3 con
`rememberModalBottomSheetState(skipPartiallyExpanded = true)` y contenido en
`Column` con `verticalScroll`, igual que `EpisodeSheet`, `EpisodeFullPlayerSheet`
y `AddToListSheet`. Cabecera con título «Previsualización» y botón de cierre
(`IconButton` con `contentDescription = "Cerrar previsualización"`).

**Rationale**: es el patrón visual y de interacción ya establecido en la app
para fichas superpuestas; `ModalBottomSheet` gestiona de serie el descarte por
botón, gesto/atrás y toque fuera, y mantiene Descubrir montado detrás (estado
de scroll y tarjeta de origen intactos). El contenido de hasta 10 episodios
requiere scroll propio.

**Alternativas consideradas**:
- `AlertDialog`: rechazado; poco espacio para una cabecera y lista de 10 filas
  y no es el patrón de las hojas de la app.
- Ruta de navegación nueva: rechazada; abandonaría Descubrir y rompería el
  requisito de no abandonar la pantalla y de devolver el foco a la tarjeta.

## D2 — Estado de la previsualización

**Decisión**: crear `PodcastPreviewViewModel` (`@HiltViewModel`, sin `Context`)
en `feature/podcasts/preview/`, con un estado sellado `PodcastPreviewUi`:

- `Closed`
- `Loading(feedUrl)`
- `Error(feedUrl, message)`
- `Ready(feedUrl, podcast, episodes, subscribed, subscribing, feedback)`

El ViewModel expone `StateFlow<PodcastPreviewUi>` y las acciones `open(feedUrl)`,
`retry()`, `close()` y `subscribe()`. `episodes` guarda ya `items.take(10)` en
el orden recibido. `subscribed` nace de `podcast.isSubscribed`. `feedback` es un
mensaje con marca de error/confirmación para mostrar dentro de la hoja.

**Rationale**: Descubrir ya tiene `DiscoverViewModel` con búsqueda, ranking,
alta manual y OPML; mezclar el ciclo de vida de una hoja efímera con esas
responsabilidades complica el estado y los tests. Un ViewModel propio es
testeable con MockK/corutinas y sobrevive a recomposiciones/cambios de
configuración mientras Descubrir siga en la pila. Sin `Context` cumple la
constitución.

**Alternativas consideradas**:
- Ampliar `DiscoverViewModel`: rechazado por mezclar responsabilidades y hacer
  más pesados los tests existentes.
- Estado solo en el composable (`remember`): rechazado; se perdería la carga en
  curso al recomponer/rotar y costaría testear la lógica de red/suscripción.

## D3 — Contrato de red existente

**Decisión**: reutilizar sin nuevos DTOs ni endpoints:

- `PodcastSubscriptionsRepo.resolveFeed(feedUrl)` ya valida la URL y llama a
  `POST /api/v1/podcasts/resolve` con `SubscribePodcastBody(feedUrl = ...)`
  (el serializador omite `podcastId` nulo), devolviendo el DTO existente
  `PodcastResolveResult(podcast: PodcastSummary, episodes: PodcastEpisodePage)`.
- `SubscribePodcastUseCase(podcastId)` delega en
  `PodcastSubscriptionsRepo.subscribe(podcastId)`, que llama a
  `POST /api/v1/podcasts/subscriptions {podcastId}` y a continuación `list()`
  (`GET /podcasts/subscriptions`) para refrescar los flujos observados de
  suscripciones. Es la misma vía que usa la web (`podcastId: podcast.id`).
- Errores mapeados con `ApiResult.Err.error.userMessage()` (textos en español,
  sin volcar el mensaje técnico crudo del servidor); la sesión la gestiona el
  cliente autenticado existente.

**Rationale**: el contrato ya existe y está cubierto por DTOs; cualquier DTO
nuevo sería redundante. `podcastId` es el identificador estable que devuelve
`resolve` y coincide con la web; el fallback `feedUrl` del contrato queda
disponible en el repo pero no se necesita en este flujo.

**Alternativas consideradas**:
- Crear un DTO específico de previsualización: rechazado (duplicaría
  `PodcastSummary`/`PodcastEpisode`/`PodcastEpisodePage`).
- Suscribir por `feedUrl`: válido según contrato, pero la web usa `podcastId`
  y el `id` ya viene en la respuesta; se elige `podcastId` por paridad.

## D4 — Invalidación de cachés de suscripciones y del inicio

**Decisión**:
- **Suscripciones**: ya la resuelve `PodcastSubscriptionsRepo.subscribe` al
  llamar a `list()` y publicar `subscriptions`, `subscribedIds` y
  `subscribedFeedUrls`; Descubrir observa `subscribedFeedUrls`, así que la
  tarjeta de origen pasa a «Suscrito» sin código extra.
- **Inicio**: en Android no existe una caché persistente de `PodcastHome`; el
  estado de la portada vive en `PodcastHomeViewModel` (ámbito de su entrada de
  navegación). Se añade a `EpisodesRepo` un `SharedFlow<Unit>` `homeInvalidated`
  y `invalidateHome()`; `PodcastHomeViewModel` lo colecciona en su `init` y
  llama a `refreshSilently()` (mantiene el contenido visible y recarga). El
  `PodcastPreviewViewModel` llama a `invalidateHome()` solo tras una suscripción
  correcta. Si la portada aún no está creada, al abrirse cargará datos frescos.

**Rationale**: invalida de forma explícita y testeable el estado de la portada
sin introducir una caché nueva ni acoplar el repositorio de suscripciones al de
episodios. El evento no se emite si la suscripción falla.

**Alternativas consideradas**:
- Recargar la portada solo en `ON_RESUME`: rechazado porque no es una
  invalidación explícita y no permite verificar la regla en el ViewModel de la
  previsualización.
- Caché Room/DataStore de la portada: rechazada por YAGNI; no existe hoy y la
  spec no pide persistencia.

## D5 — Interacción en las tarjetas de Descubrir

**Decisión**:
- `PodcastSearchRow` añade un callback `onOpen: () -> Unit = {}` y el
  `ListItem` raíz pasa a ser `Modifier.clickable(onClick = onOpen)`. El título
  queda dentro de la tarjeta clicable, por lo que tocarlo también abre.
- El `SubscribeIconButton` existente conserva exactamente su `onClick` y su
  semántica; al ser un hijo clicable consume el evento y no dispara el clic de
  la tarjeta (sin cambiar su lógica de suscripción/baja ni sus flujos).
- `DiscoverContent` y `TopChartsSection`/`topChartsItems` reciben
  `onOpenPreview: (PodcastSearchResult) -> Unit` (default `{}` para no romper
  llamadas existentes) y lo pasan a `PodcastSearchRow.onOpen`.

**Rationale**: es la forma estándar de Compose de jerarquía de clics sin
propagación; no requiere `pointerInput` manual ni tocar el ViewModel de
Descubrir. Mantener el default permite actualizar tests existentes sin ruido.

**Alternativas consideradas**:
- Hacer clicable solo un texto/icono: rechazado; el requisito pide que tocar la
  tarjeta o su título abra la previsualización.

## D6 — Contenido de la previsualización y filas de episodio

**Decisión**: crear `PodcastPreviewSheet.kt` con:
- `PodcastPreviewSheet` (envoltorio `ModalBottomSheet`) y
  `PodcastPreviewContent` interno sin estado (testeable con Compose).
- Cabecera: portada (`AsyncImage` 96 dp con placeholder), título, autor y
  descripción (máx. 3 líneas), con fallback visual si faltan campos.
- Botón de suscripción: «Suscribirse» / «Suscribiendo…» (deshabilitado) /
  «Suscrito» (deshabilitado, sin baja). Texto de confirmación/error inline
  dentro de la hoja (`feedback`) para que no quede oculto tras el velo del
  `ModalBottomSheet` y sea verificable en tests.
- Acción «Ver todos» (`TextButton`) junto al botón de suscripción.
- Sección «Últimos episodios» con lista compacta. Si `episodes` está vacío,
  texto «Todavía no hay episodios disponibles.». Cada fila muestra título,
  fecha (`d MMM yyyy`, como `EpisodeRow`), duración (`formatEpisodeDuration`,
  usando `durationSec` o `progress.durationSec`), progreso si existe
  (`LinearProgressIndicator` si no completado y con posición/duración > 0;
  etiqueta «Completado» si procede) y un único botón:
  - `Pausar` si es el episodio actual y está sonando,
  - `Reintentar` si es el actual y `playerUi.failed`,
  - `Reproducir` en el resto.
  La fila NO es clicable y NO muestra favorito, cola, listas, descarga ni
  apertura de ficha; no se reutiliza `EpisodeRow` porque esta incorpora
  pulsación larga con acciones prohibidas.
- La UI aplica además `take(10)` de forma defensiva sobre `ui.episodes`, igual
  que el ViewModel.

**Rationale**: paridad funcional con la web (`PreviewEpisodeRowView` y
`PodcastPreviewDialogView`) adaptada a Material 3 y a los componentes de la
app; separar contenido sin estado permite probar todos los estados con
`createComposeRule` sin Hilt ni red.

**Alternativas consideradas**:
- Reutilizar `EpisodeRow`: rechazado; añade acciones no permitidas y una
  semántica de fila clicable/long-press incompatible con FR-004.
- Snackbar global para feedback de suscripción: rechazado como único canal
  porque el host está detrás de la hoja modal; el texto inline es más claro y
  testeable (la confirmación se muestra en la propia hoja).

## D7 — Reproducción reutilizada y estado fallido

**Decisión**:
- `DiscoverScreen` obtiene `EpisodePlayerViewModel` con
  `hiltViewModel(LocalContext.current as ComponentActivity)`, igual que
  `PodcastHomeScreen`, `PodcastShowScreen`, `QueueScreen` y la ficha de lista:
  es el mismo reproductor de podcasts a ámbito de Activity; no se crea player
  ni repositorio nuevo.
- Al pulsar la única acción de una fila:
  - si `playerUi.episode?.id == episode.id`, se llama a `player.toggle()`
    (pausa/reanuda; en `State.Error`, `toggle()` → `resume()` →
    `EpisodePlaybackController.resume()` reintenta);
  - si es otro episodio, se llama a `player.play(episode, podcast)` con el
    `PodcastSummary` de la previsualización (funciona sin suscripción).
- La pantalla observa `playerUi`; la fila deriva su estado de
  `playerUi.episode?.id`, `playerUi.playing` y `playerUi.failed`. Se añade
  `failed: Boolean = false` a `EpisodePlayerUi` y se calcula en `uiFor`:
  `true` cuando el estado del controlador es `State.Error` para el episodio
  cargado, o cuando hay un mensaje de fallo de resolución del episodio sin
  episodio actual en el controlador; `false` en el resto.
- `PUT /podcasts/queue/current` se sigue llamando desde
  `CurrentEpisodePublisher`/`EpisodeSessionCoordinator` con el cuerpo
  `{episodeId}` existente (clarificación 2026-12-17): el servidor aplica
  `previous: "next"` por defecto y mueve el episodio anterior no completado al
  principio de «A continuación». No se cambia `SetCurrentEpisodeBody`,
  `QueueRepo` ni el test de serialización existente.
- Abrir o cerrar la hoja solo cambia el estado de la previsualización; no se
  llama a `pause()`, `stop()` ni a métodos de cola. `DiscoverScreen` muestra el
  mensaje de error de reproducción por snackbar como el resto de pantallas y lo
  limpia (`player.clearMessage()`), sin afectar al flag `failed` del estado.

**Rationale**: garantiza que el episodio suene en el reproductor existente, se
registre una sola vez como actual con la regla normal de cola y que abrir/cerrar
la vista no interrumpa ni reordene nada. Exponer `failed` evita adivinar el
error a partir de un mensaje que la UI consume y limpia.

**Alternativas consideradas**:
- Crear un `PodcastPreviewPlayerViewModel` o un segundo ExoPlayer: rechazado
  (rompería la continuidad y duplicaría estado de cola; constitución II/V).
- Añadir `previous: "next"` al DTO: descartado por clarificación del usuario;
  el servidor ya aplica el valor por defecto y se evita tocar el flujo
  compartido/tests de 0063.
- Mostrar el botón de reintento solo con `message != null`: rechazado; el
  mensaje se limpia al mostrarse en snackbar y otras pantallas lo comparten.

## D8 — «Ver todos» y navegación a la ficha existente

**Decisión**: `DiscoverScreen` añade el parámetro `onOpenShow: (Long) -> Unit`.
En `TolochaNavGraph`, la ruta `Routes.PODCAST_DISCOVER` lo conecta con
`navController.navigate(Routes.podcastShow(id))`. Al pulsar «Ver todos», la
hoja llama a `previewViewModel.close()` y después a `onOpenShow(podcast.id)`.
`PodcastShowScreen`, `PodcastShowViewModel` y sus acciones no se modifican.

**Rationale**: la ficha ya existe y muestra todas sus acciones con
independencia de la suscripción; cerrar antes de navegar evita dejar una hoja
huérfana sobre la nueva pantalla y no toca el reproductor, así que la
reproducción continúa.

**Alternativas consideradas**:
- Reutilizar una apertura directa sin cerrar la hoja: rechazado; la hoja
  quedaría superpuesta a la ficha o se cerraría de forma no determinista.
- Modificar la ficha para ocultar acciones sin suscripción: prohibido por
  FR-006/FR-011 de la spec.

## D9 — Cierre accesible, foco y respuestas tardías

**Decisión**:
- Botón de cierre con `contentDescription = "Cerrar previsualización"` y zona
  táctil de 48 dp; además `ModalBottomSheet` atiende `onDismissRequest` por
  atrás, gesto/arrastre y toque fuera.
- `close()` cancela los trabajos de resolución/suscripción en curso, vuelve a
  `Closed` y descarta cualquier actualización si el estado ya no corresponde
  al `feedUrl` capturado. Al no navegar ni desmontar Descubrir, el foco y el
  estado de la lista/tarjeta de origen se conservan.
- `open()` cancela una resolución previa antes de iniciar otra; `retry()` usa
  el `feedUrl` del estado `Error` y no se puede disparar dos veces a la vez.
- Etiquetas estables en `TolochaTestTags`: `PODCAST_PREVIEW_SHEET`,
  `PODCAST_PREVIEW_LOADING`, `PODCAST_PREVIEW_ERROR`,
  `PODCAST_PREVIEW_EPISODE` y `PODCAST_SEARCH_ROW` para los tests.
- Textos en español: título «Previsualización», «Cargando podcast…», error
  «No se pudo cargar el podcast» + mensaje mapeado, botones «Reintentar» y
  «Cerrar», «Suscribirse»/«Suscribiendo…»/«Suscrito», «Ver todos», «Últimos
  episodios», «Todavía no hay episodios disponibles.».

**Rationale**: cumple FR-009/FR-010 y los criterios de accesibilidad de la
constitución; la cancelación evita estados obsoletos y efectos tras cerrar.

**Alternativas consideradas**:
- Ignorar el cierre durante la carga: rechazado; el usuario debe poder cerrar
  siempre.
- Mantener viva una suscripción tras cerrar y actualizar estados: rechazado
  por el riesgo de reabrir/actualizar una vista ya descartada; se cancela el
  trabajo y el servidor/cola se reconcilian en la siguiente apertura.

## D10 — Estrategia de pruebas

**Decisión**:
- **Unitarias** (JUnit 4 + kotlinx-coroutines-test + Turbine + MockK, con Turbine para aserciones de flujos/estado):
  - `PodcastPreviewViewModelTest`: carga→contenido con `podcast` y como máximo
    10 episodios (entrada de 20, orden preservado); error de resolución con
    mensaje y reintento; cierre durante carga/respuesta tardía; suscripción
    correcta (`subscribe(podcastId)`, estado `Suscrito`, confirmación,
    `EpisodesRepo.invalidateHome()`), fallo conservando estado y mostrando
    error, suscripción duplicada ignorada, ya suscrito no llama a red.
  - `EpisodePlayerViewModelTest`: `failed` verdadero en `State.Error` (y fallo
    de resolución sin episodio actual) y falso al volver a estado activo;
    `toggle()` conserva el reintento existente.
  - `PodcastHomeViewModelTest` y `HomeShowViewModelTest`: stub de
    `homeInvalidated`; nuevo test de recarga silenciosa al emitirse el evento.
  - `PodcastSubscriptionsRepoTest`: `resolveFeed` propaga el resultado
    existente y `subscribe` refresca `list()`/flujos de suscripciones (éxito y
    error). `PodcastDtosTest`/`QueueRepoTest` existentes se mantienen sin
    cambios para garantizar `SetCurrentEpisodeBody` sin `previous`.
  - `EpisodesRepoTest`: `invalidateHome()` emite en `homeInvalidated`.
- **UI Compose** (androidTest, sin red):
  - `DiscoverContentTest` y `TopChartsSectionTest`: tocar tarjeta/título
    dispara `onOpenPreview`; tocar el icono de suscripción dispara
    `onToggleSubscribe` y NO la previsualización.
  - `PodcastPreviewSheetTest`: estados de carga, error con Reintentar/Cerrar,
    contenido con metadatos, máximo 10 episodios, fila con título/fecha/
    duración/progreso, ausencia de acciones prohibidas, botón de acción
    Reproducir/Pausar/Reintentar y callbacks, Suscribirse/Suscrito/
    Suscribiendo y feedback, «Ver todos» con id, cierre accesible por nombre
    accesible.
  - `PodcastPreviewFlowTest`: flujo tarjeta→hoja→cierre devolviendo la tarjeta
    de origen; abrir/cerrar no invoca acciones de reproducción/cola y una
    reproducción en curso sigue mostrándose; «Ver todos» navega con el id.
- Los tests de `EpisodeSessionCoordinatorTest`/`CurrentEpisodePublisherTest`
  existentes ya cubren el registro de `queue/current` y el movimiento del
  episodio anterior a «A continuación»; se ejecutan como regresión y no se
  altera su contrato. Los gates de CI (`assembleDebug`,
  `testDebugUnitTest`, `detekt ktlintCheck lintDebug`) quedan obligatorios.

**Rationale**: respeta Red-Green y la constitución III; evita tests
instrumentados dependientes de red/Hilt frágiles y cubre exactamente las
pruebas exigidas en FR-012.

**Alternativas consideradas**:
- Tests instrumentados con Hilt/red: rechazados por fragilidad y lentitud;
  los flujos de red se prueban a nivel de ViewModel/repo y los visuales con
  contenido sin estado.
