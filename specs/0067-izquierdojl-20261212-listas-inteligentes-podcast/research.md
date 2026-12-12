# Research: Listas inteligentes de podcast (0067)

Contexto verificado en el repo (rama `0067-izquierdojl-20261212-listas-inteligentes-podcast`):
las listas manuales ya existen (spec 0065): `PodcastListDtos.kt` (`PodcastListSummary`,
`PodcastList` sin `kind`/`rules`), `PodcastsApi` (`lists`, `createList`, `list`,
`updateList`, `deleteList`, `playList`, items/order), `PodcastListsRepo` con caché Room
v10 (`podcast_lists_cache`, `CachedPodcastList` sin kind/rules), `SystemRepo.podcastCapabilities`
sobre `AppConfigDto`/`PodcastFeaturesDto` (sin `podcastSmartLists`), `PodcastListErrors.toListMessage`,
pantallas `PodcastListsScreen`/`PodcastListDetailScreen`/`ListEditDialog`/`AddToListSheet`,
y `filterSubscriptionsByTitle` + `normalizeSearchText` (sin acentos) en `domain/podcasts`.

## Decisiones

### D1. Capacidad `podcastSmartLists` como flag más de `/config`

- **Decision**: añadir `podcastSmartLists: Boolean = false` a `PodcastFeaturesDto`, un
  `smartLists` a `PodcastCapabilities` y `AppConfigDto.podcastSmartListsEnabled()`
  (exige `features.podcasts && podcastSmartLists`, como `podcastTopChartsEnabled`), poblado
  en `SystemRepo.podcastCapabilities()`. La UI lo lee de ahí; ausente/false ⇒ no se ofrece
  nada smart y los flujos manuales quedan intactos.
- **Rationale**: patrón ya probado para `podcastDownloads`/topCharts; `ignoreUnknownKeys` +
  defaults toleran servidores <0.49.0 (FR-001, FR-010).
- **Alternatives considered**: leer `/config` en cada ViewModel (descartado: duplica red y
  rompe la caché de sesión de `SystemRepo`).

### D2. Un solo modelo de reglas serializable, con envío completo garantizado por test

- **Decision**: `SmartListRules` `@Serializable` en `data/remote/dto/PodcastListDtos.kt`
  (mismo fichero que summary/list, patrón actual), con defaults del contrato
  (`version=1`, `subscribedOnly=true`, `podcastIds=[]`, `categories=[]`, `q=null`,
  `publishedWithinDays=null`, `status="all"`, `favoritesOnly=false`,
  `minDurationSec=null`, `maxDurationSec=null`, `seasonNumber=null`, `sort="recent"`,
  `limit=200`). `status`/`sort` como `String` con constantes validadas en dominio (no
  enums serializables: un valor futuro del servidor no debe tumbar la decodificación de
  todo el índice). El envío MUST ser el objeto completo: como `TolochaJson` omitirá los
  campos iguales al default, la serialización de reglas se blinda con `@EncodeDefault`
  por propiedad (kotlinx-serialization 1.7.3 del proyecto; opt-in
  `ExperimentalSerializationApi` si el compilador lo exige) y un test de DTO que aserta
  el JSON completo. Si `@EncodeDefault` no aplicase, alternativa aceptada: campos sin
  default en el body de request.
- **Rationale**: FR-006 exige objeto completo normalizado; tolerancia total al leer
  (defaults) y exactitud total al escribir. Un único modelo evita deriva DTO↔dominio
  (el código actual ya usa DTOs en UI/dominio, p. ej. `PodcastSummary`).
- **Alternatives considered**: modelo de dominio puro + mapper (descartado: segundo
  modelo y mapper sin segundo consumidor, contra simplicidad YAGNI de la constitución);
  enums `@SerialName` (descartado por fragilidad ante valores futuros).

### D3. Caché Room v10 → v11: `kind` + `rulesJson`; en smart nunca se conservan ítems por revisión

- **Decision**: `CachedPodcastList` gana `kind: String = "manual"` y `rulesJson: String?`;
  migración `MIGRATION_10_11` (`ALTER TABLE … ADD COLUMN kind TEXT NOT NULL DEFAULT
  'manual'`, `ADD COLUMN rulesJson TEXT`), BD a versión 11 y registro en el módulo de DI
  (mismo patrón que `MIGRATION_9_10`). En `PodcastListsRepo.persist()`: las manuales
  conservan `itemsJson` si la revisión no cambió (comportamiento 0065); las smart guardan
  siempre `itemsJson = null`. El detalle offline de una smart no se sirve desde caché
  (`offlineDetail` devuelve null para smart) ⇒ estado de error con reintento, nunca
  contenido obsoleto (FR-007). El resumen (nombre, `kind`, reglas, `episodeCount`) sí se
  cachea y sirve el índice sin conexión.
- **Rationale**: la `revision` smart no cambia al cambiar el contenido; reutilizarla como
  clave de caché serviría episodios stale, justo el riesgo de la spec. Filas previas a
  v0.49.0 (sin `kind`) nacen como manuales (FR-010).
- **Alternatives considered**: no tocar Room y perder el resumen smart sin conexión
  (descartado: el índice offline de 0065 dejaría de mostrar reglas/kind); tabla separada
  para smart (descartado: complica persist/replace atómico sin beneficio).

### D4. Vista previa: `Flow` con debounce 400 ms y frescura por igualdad de reglas

- **Decision**: el ViewModel del editor mantiene un `MutableStateFlow<SmartListRules>`
  (borrador) y lo observa con `debounce(400).distinctUntilChanged().flatMapLatest {
  repo.preview(it) }`. El estado de preview guarda las reglas con las que se pidió; la UI
  solo habilita Guardar cuando `previewOk && preview.rules == currentDraft &&
  validationOk`. Sin uso previo de `debounce` en `main`: es Flow estándar de
  kotlinx-coroutines ya dependida, sin librerías nuevas.
- **Rationale**: implementa exactamente los clarificados FR-005 (debounce 300–500 ms,
  bloqueo en vuelo, frescura). `flatMapLatest` cancela previews obsoletas sin colas.
- **Alternatives considered**: lanzar un `Job` por cambio con `delay` manual
  (descartado: reinventar debounce/cancelación).

### D5. Selector de podcasts reutilizando el buscador de suscripciones existente

- **Decision**: fuente = `PodcastSubscriptionsRepo.subscriptions` (StateFlow actual +
  `list()` al abrir el editor); filtro con el existente `filterSubscriptionsByTitle`
  (ya sin acentos ni mayúsculas). Desplegable acotado a 8 + línea «y N más», chips
  extraíbles siempre visibles. Título del chip: lookup en suscripciones; si el id no está,
  fallback extraíble («Podcast <id>») que se conserva en `podcastIds` hasta que el usuario
  lo retire. Aviso visible si algún seleccionado no está suscrito.
- **Rationale**: cubre el clarificado FR-004 (solo suscripciones añadibles) y SC-004 sin
  crear infraestructura de búsqueda nueva.
- **Alternatives considered**: buscar en el catálogo (`GET /podcasts/search`)
  (descartado por clarification Q2 y por FR-004).

### D6. Editor como pantalla completa con ruta propia; detalle reutiliza la ruta 0065

- **Decision**: `SmartListEditorScreen` + `SmartListEditorViewModel` en
  `feature/podcasts/lists/`, rutas `podcasts/lists/smart/new` (crear) y
  `podcasts/lists/{listId}/smart-edit` (editar; modo por `SavedStateHandle.listId == 0`
  o ausente). El «+» del índice abre un chooser Manual/Inteligente solo si
  `smartLists`; sin flag, abre directamente el diálogo manual actual (cero regresión).
  El detalle smart reutiliza `podcasts/lists/{listId}`: rama por `kind` en
  ViewModel/pantalla (sin quitar/reordenar, editar abre el editor smart, eliminar igual
  que manual, pull-to-refresh y recarga en `ON_RESUME`).
- **Rationale**: el constructor tiene demasiados campos para un diálogo; mantener una
  sola pantalla de detalle evita rutas duplicadas y conserva deep links/atajos de 0065.
- **Alternatives considered**: diálogo a pantalla completa tipo `Dialog` (descartado:
  guardar estado con `rememberSaveable` es más frágil al rotar/proceso); ruta de detalle
  separada para smart (descartado: duplica VM/pantalla).

### D7. Errores: ampliar `PodcastListErrors` y generalizar `VALIDATION_ERROR`

- **Decision**: añadir `LIST_SMART_READONLY` y `PODCASTS_DISABLED` al mapa de mensajes;
  el texto de `VALIDATION_ERROR` pasa a genérico («Revisa los datos de la lista» +
  mención a reglas), actualizando el test de 0065 que esperaba el texto de
  nombre/descripción. El borrado de smart reutiliza `DELETE /podcasts/lists/{id}` ya
  existente (el contrato solo restringe `PATCH`/ítems/order en smart).
- **Rationale**: FR-009; un mensaje que solo hable de nombre/descripción mentiría ante
  reglas inválidas. HTTP/401/403 siguen delegando en `userMessage()` sin filtrar el
  `message` del servidor (constitución IV).
- **Alternatives considered**: mapa nuevo para smart (descartado: mismo `DomainError` y
  misma tabla, un solo sitio).

### D8. Resumen legible de reglas como función pura de dominio

- **Decision**: `SmartListRulesSummary` en `domain/podcasts/`: función pura
  `SmartListRules → List<String>` (partes en español: suscripciones/podcasts concretos,
  categorías, texto, ventana, estado, favoritos, duración, temporada, orden, límite),
  usada por la fila del índice y la cabecera del detalle. Sin reglas (manual) ⇒ lista
  vacía y la UI no pinta resumen.
- **Rationale**: el resumen debe ser idéntico en índice y detalle (FR-002/FR-007) y
  testeable sin UI; en dominio sigue la regla de negocio «qué significa cada campo».
- **Alternatives considered**: formatear en cada pantalla (descartado: deriva).

## NEEDS CLARIFICATION resueltas en esta fase

Ninguna queda abierta: capacidad, modelo/caché, debounce, fuente del buscador, navegación,
errores y resumen quedan decididos arriba. Las dos dudas diferidas de `/speckit.clarify`
(borrado smart y detalle del distintivo) se resuelven aquí: borrado reutiliza el flujo
manual (D7); distintivo = chip de texto «Inteligente» + resumen (D8), sin iconos nuevos.
