# Feature Specification: Listas inteligentes de podcast

**Feature Branch**: `0067-izquierdojl-20261212-listas-inteligentes-podcast`

**Created**: 2026-12-12

**Status**: Done (2026-12-12; todo verificado)

**Input**: User description: "Listas inteligentes de podcast en Android.

CONTEXTO (restricción dura, no rediseñar): el servidor TolochaRadio v0.49.0 ya
implementa las listas inteligentes con evaluación SIEMPRE en servidor. La app NO
evalúa reglas en local como resultado final: crea/edita reglas, pide vista
previa y muestra/reproduce el resultado que devuelve la API. No se toca el
servidor. Reutilizar cliente API, auth JWT, repositorios, navegación y pantallas
de listas existentes. UI en español. `GET /config` anuncia
`features.podcastSmartLists` (y límites `podcastListsMax`=50,
`podcastListItemsMax`=200 reutilizados). Errores con formato
`{error:{code,message,status}}`; `PODCASTS_DISABLED` 403 si podcasts
deshabilitados."

## Clarifications

### Session 2026-12-12

- Q: ¿Qué reglas exactas debe aplicar la plantilla «Sin escuchar» al elegirla en el constructor de listas inteligentes? (FR-003) → A: Solo `status=unplayed` sobre los defaults (`subscribedOnly=true`, `sort=recent`, `limit=200`, resto vacío/false).
- Q: ¿El buscador de podcasts del constructor debe permitir elegir cualquier podcast del catálogo o solo los que ya están en tus suscripciones? (FR-004) → A: Buscador solo sobre suscripciones; lo no suscrito solo aparece si ya venía seleccionado (chip fallback extraíble).
- Q: Cuando editas una lista inteligente que ya existe, ¿puedes cambiar su nombre y su descripción o solo sus reglas? (FR-006) → A: En edición smart solo se editan las reglas; nombre y descripción se muestran en solo lectura y el `PATCH` envía solo `rules`.
- Q: ¿Debe poder pulsarse Guardar mientras la vista previa está todavía cargando o esperando el debounce tras cambiar una regla? (FR-005) → A: Guardar deshabilitado mientras haya debounce pendiente o preview en vuelo; solo se habilita con preview OK y fresca de las reglas actuales.
- Q: ¿Cuántos episodios debe mostrar la vista previa en pantalla antes de guardar, además del total que cumplen las reglas? (FR-005) → A: Primeros 10 episodios + `totalCount` y aviso de cuántos más cumplen (p. ej. «+240 más»).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Crear una lista inteligente con vista previa (Priority: P1)

Como usuario quiero definir una lista por reglas y ver antes de guardar cuántos
episodios cumplirían, para no crear listas vacías o equivocadas.

**Why this priority**: Es el núcleo de la feature: sin creación ni vista previa
no hay listas inteligentes que consumir, y la vista previa es la única forma de
saber el resultado antes de persistir.

**Independent Test**: Crear una lista desde una plantilla y añadir podcasts
concretos; la vista previa muestra el total correcto y, al guardar, la lista
aparece en el listado.

**Acceptance Scenarios**:

1. **Given** un servidor con `podcastSmartLists=true`, **When** elijo la
   plantilla «Novedades de la semana» (`publishedWithinDays=7`, `sort=recent`)
   y un podcast, **Then** la vista previa (`POST /podcasts/lists/preview`, con
   debounce de 300–500 ms) muestra `totalCount` y los primeros 10 episodios en
   pantalla (el resto, «+N más») antes de guardar.
2. **Given** reglas inválidas o una vista previa en error (400
   `VALIDATION_ERROR`), **When** intento guardar, **Then** el botón Guardar
   está deshabilitado y se muestra el mensaje correspondiente.
3. **Given** reglas que cumplen 250 episodios con `limit=200`, **Then** la
   respuesta de la vista previa muestra `totalCount=250` y como máximo 200 ítems
   (la UI muestra los 10 primeros y «+240 más»; el resto se ve en el detalle).
4. **Given** un servidor sin `podcastSmartLists` (false o ausente),
   **When** entro a crear una lista, **Then** no se ofrece la creación de
   listas inteligentes y las listas manuales siguen funcionando igual
   (ver también User Story 3).

---

### User Story 2 - Ver y reproducir listas inteligentes (Priority: P1)

Como usuario quiero ver en el listado las listas smart (distintivo + resumen de
reglas + `episodeCount`) y abrirlas/reproducirlas igual que las manuales,
sabiendo que su contenido está vivo.

**Why this priority**: Sin consumo correcto (contenido evaluado ahora, en
orden, reproducible) la feature no entrega valor aunque la creación funcione;
comparte prioridad P1 con la creación.

**Independent Test**: Con una smart creada desde la web, abrirla en Android
muestra sus episodios actuales y reproducirla llena la cola empezando por el
primer pendiente.

**Acceptance Scenarios**:

1. **Given** una smart con resultados, **When** abro el detalle, **Then** veo
   los episodios evaluados AHORA (tras sort+limit), sin acciones de
   añadir/quitar/reordenar.
2. **Given** una smart sin resultados, **When** abro el detalle, **Then** veo
   el estado vacío «Sin episodios ahora — ninguna regla coincide ahora mismo»
   y Reproducir está deshabilitado (el play respondería `LIST_EMPTY`).
3. **Given** una smart con pendientes y terminados, **When** pulso reproducir
   (`POST /lists/{id}/play`), **Then** suena el primer pendiente en el orden
   de las reglas, la cola se llena con lo devuelto y la lista no se modifica.
4. **Given** una smart cuyo contenido cambió sin cambiar sus reglas,
   **When** reabro el detalle, vuelvo a la pantalla (`onResume`) o hago
   pull-to-refresh, **Then** el contenido mostrado es el actual y no una
   caché obsoleta indexada por `revision`.

---

### User Story 3 - Editar reglas y compatibilidad con servidores antiguos (Priority: P2)

Como usuario quiero ajustar las reglas de una smart y que la app no se rompa
con servidores previos a 0.49.0.

**Why this priority**: La edición cierra el ciclo de vida de la lista, pero
crear/ver/reproducir (US1/US2) ya entrega valor sin ella; la compatibilidad
hacia atrás protege a quien aún no actualizó el servidor.

**Independent Test**: Editar solo las reglas sube la `revision` y cambia el
contenido; con un servidor viejo la app oculta lo smart y las manuales siguen
igual.

**Acceptance Scenarios**:

1. **Given** una smart existente, **When** edito reglas válidas, **Then**
   conserva su id, aplica las nuevas reglas y la `revision` aumenta solo si
   cambian de verdad.
2. **Given** un servidor sin `podcastSmartLists` (o sin campos `kind`/`rules`
   en las respuestas), **When** uso la app, **Then** no se ofrece crear smart
   y las listas se tratan como manuales.
3. **Given** un episodio, **When** abro «Añadir a lista», **Then** solo
   aparecen listas manuales.

### Edge Cases

- Servidor antiguo sin `kind`/`rules` en summary/detail: tratar como
  manual/`null` y no romper ningún flujo existente (FR-010).
- Podcasts deshabilitados en el servidor: error 403 `PODCASTS_DISABLED`
  mostrado en español, sin ofrecer flujos de podcast rotos.
- Vista previa en error o reglas inválidas: bloquea Guardar y muestra el
  mensaje; nunca se guarda a ciegas.
- Smart vacía al reproducir: Reproducir deshabilitado en UI y, si llegara,
  `LIST_EMPTY` mapeado en español sin modificar la lista.
- Episodio que cumple las reglas pero queda fuera por `limit`:
  `containsEpisode=false` (la pertenencia es al resultado visible tras
  sort+limit, no a cumplir las reglas en abstracto).
- Contenido smart que cambia sin cambiar `revision`: si no se refresca al
  abrir/`onResume`/pull-to-refresh se muestra una caché obsoleta; por eso el
  refresco es obligatorio y nunca se cachea el contenido por `revision`.
- Usuario con 200 suscripciones en el buscador de podcasts: localizar y
  seleccionar podcasts sin scroll por una lista de cientos de casillas
  (desplegable acotado a 8 + «y N más», SC-004).
- Chip de podcast no presente en suscripciones (lista creada por API, título
  desconocido): mostrar un fallback extraíble que permita ver y retirar la
  selección sin perder la regla.
- Cola llena al reproducir: `QUEUE_LIMIT_REACHED` en español, sin tocar la
  lista ni la cola en curso más allá de lo que la API devuelva.
- Con podcasts concretos elegidos, esas selecciones entran aunque no haya
  suscripción (`subscribedOnly` se ignora para ellos) y la UI lo avisa. En
  Android solo se pueden añadir suscripciones desde el buscador; lo no
  suscrito llega ya seleccionado (API/web) como chip fallback extraíble.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: La app MUST detectar `features.podcastSmartLists` en `/config`
  (reutilizando los límites ya anunciados `podcastListsMax`=50 y
  `podcastListItemsMax`=200) y ocultar la creación smart si es false/ausente,
  sin romper los flujos manuales. Con podcasts deshabilitados MUST mapear
  `PODCASTS_DISABLED` (403) a un texto en español.
- **FR-002**: El listado MUST distinguir manuales de inteligentes (chip
  «Inteligente» visible en cada fila smart) y mostrar, para cada smart, un resumen legible de sus reglas más
  su `episodeCount` (en smart, `episodeCount == items.size`, ítems visibles
  tras limit).
- **FR-003**: El constructor smart MUST permitir: nombre/descripción,
  plantillas «Novedades de la semana» (`publishedWithinDays=7`,
  `sort=recent`) y «Sin escuchar» (solo `status=unplayed` sobre los
  defaults: `subscribedOnly=true`, `sort=recent`, `limit=200`, resto
  vacío/false), ámbito
  `subscribedOnly`, podcasts concretos, categorías (texto por comas), texto en
  título (`q`), ventana en días (`publishedWithinDays`), estado (`status`:
  all|unplayed|in_progress|completed), favoritos (`favoritesOnly`), duración
  mín./máx. (UI en minutos → segundos: `min/maxDurationSec`), temporada
  (`seasonNumber`), orden (`sort`:
  recent|oldest|title|duration_desc|duration_asc) y límite (`limit` 1..200,
  def 200).
- **FR-004**: El selector de podcasts MUST ser un buscador con desplegable
  acotado (máx. 8 + «y N más»), filtro sin acentos sobre suscripciones y
  seleccionados como chips extraíbles siempre visibles; NUNCA una lista de
  checkboxes con scroll para cientos de podcasts. El buscador solo ofrece
  suscripciones: un podcast no suscrito NO es añadible desde el constructor
  Android y solo aparece si ya venía seleccionado (creado por API/web). Si
  entre los elegidos hay algún podcast no suscrito, la UI MUST avisar
  «se incluyen aunque no estén suscritos». Un chip cuyo título se
  desconoce (no está en suscripciones) MUST mostrarse como fallback extraíble.
- **FR-005**: La vista previa MUST llamarse con debounce (300–500 ms) al
  cambiar las reglas, mostrar `totalCount` (antes del limit) y solo los
  primeros 10 episodios, con aviso de cuántos más cumplen si los hay
  (p. ej. «+240 más»; el resto se ve en el detalle tras guardar), y bloquear
  Guardar si las reglas son inválidas o la preview está
  en error. Guardar MUST permanecer deshabilitado mientras haya debounce
  pendiente o preview en vuelo, y solo habilitarse con una preview OK y
  fresca de las reglas actuales. La validación en cliente es espejo solo de
  UX; el servidor manda (400 `VALIDATION_ERROR`).
- **FR-006**: Create/edit MUST enviar el objeto `rules` completo y normalizado
  (version 1 obligatoria si se envían rules; objeto estricto sin campos
  desconocidos). `PATCH` en smart permite solo `rules`: en edición, nombre
  y descripción se muestran en solo lectura (editables solo al crear) y el
  envío contiene únicamente `rules`; `kind` es inmutable
  (400 si cambia) y NUNCA editable en la UI. Sin `kind` al crear = manual;
  `rules` en una manual → 400 `VALIDATION_ERROR`; `kind: smart` sin `rules`
  = valores por defecto, válido. Nombre 1–100 único case-insensitive (409
  `LIST_NAME_TAKEN`), descripción ≤500, máx. listas 400
  `LISTS_LIMIT_REACHED`.
- **FR-007**: El detalle smart MUST ser solo lectura (sin
  añadir/quitar/reordenar; la UI ni debe intentarlo, la API respondería 400
  `LIST_SMART_READONLY`), con resumen de reglas, estado vacío diferenciado
  («Sin episodios ahora — ninguna regla coincide ahora mismo») y reproducción
  vía `POST /lists/{id}/play` consumiendo la cola devuelta. El contenido MUST
  refrescarse al abrir, en `onResume` y con pull-to-refresh; la `revision`
  smart solo cambia al cambiar las reglas, NO al cambiar el contenido, así
  que el contenido nunca se cachea por `revision`.
- **FR-008**: Los menús «Añadir a lista» de episodios MUST filtrar
  `kind=manual`.
- **FR-009**: La app MUST mapear a textos en español los códigos
  `LIST_SMART_READONLY`, `LIST_EMPTY`, `VALIDATION_ERROR`,
  `LIST_NAME_TAKEN`, `LISTS_LIMIT_REACHED`, `QUEUE_LIMIT_REACHED` y
  `PODCASTS_DISABLED`, consumiendo el formato de error
  `{error:{code,message,status}}` sin filtrar el mensaje crudo técnico.
- **FR-010**: Los modelos MUST tolerar la ausencia de `kind`/`rules`
  (servidor antiguo) tratándolos como manual/`null`. `containsEpisode` solo
  viene si se pide `?episodeId=` y, en smart, significa estar en el resultado
  visible tras sort+limit.

#### Contrato API del servidor (restricción dura, innegociable)

El servidor v0.49.0 evalúa SIEMPRE las reglas; la app no evalúa reglas en
local como resultado final. No se toca el servidor.

- Summary/detail: `kind:"manual"|"smart"`, `rules` (null en manual; objeto
  normalizado completo en smart), `revision`, `episodeCount`, fechas, y
  `containsEpisode` solo si se pide `?episodeId=`.
- `POST /podcasts/lists {name, description?, kind?, rules?}` → 201 detalle.
- `PATCH /podcasts/lists/{id}`: en smart permite editar solo `rules`.
- `POST /podcasts/lists/preview {rules}` → `{totalCount, limit, items}`; no
  persiste.
- Ítems/order solo manuales; en smart responden 400 `LIST_SMART_READONLY`.
- Reglas (version 1 obligatoria si se envían): `subscribedOnly` bool def
  true; `podcastIds` int[] ≤200 existentes; `categories` string[] ≤20 de
  1–80; `q` ≤200 (título, sin acentos); `publishedWithinDays` 1–365 (ventana
  deslizante al evaluar; sin fecha queda fuera); `status`
  all|unplayed|in_progress|completed; `favoritesOnly` bool;
  `min/maxDurationSec` ≥0 con min≤max (exigen duración conocida);
  `seasonNumber` >0; `sort` recent|oldest|title|duration_desc|duration_asc;
  `limit` 1..200 def 200. Combinación AND entre grupos, OR dentro de
  `podcastIds`/`categories`. Si `podcastIds` no está vacío, esos podcasts
  entran aunque no haya suscripción (`subscribedOnly` se ignora); si está
  vacío, `subscribedOnly` acota a suscripciones.

### Key Entities *(include if feature involves data)*

- **PodcastList**: identidad, nombre, descripción, `kind`
  (manual|smart), `revision`, `episodeCount`; una manual tiene ítems propios,
  una smart tiene `rules`.
- **SmartListRules**: version, `subscribedOnly`, `podcastIds`, `categories`,
  `q`, `publishedWithinDays`, `status`, `favoritesOnly`,
  `min/maxDurationSec`, `seasonNumber`, `sort`, `limit` (con los rangos y
  la semántica del contrato anterior).
- **PodcastListPreview**: `totalCount` (antes del limit), `limit`, `items`.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Un usuario crea su primera lista inteligente desde una plantilla
  y llega a la vista previa en menos de 2 minutos al primer intento.
- **SC-002**: El 100 % de los escenarios de aceptación de US1–US3 están
  cubiertos por tests de UI/API de la app.
- **SC-003**: Cero regresiones en los flujos manuales existentes (crear,
  añadir/quitar, reordenar con revisión, reproducir, favoritos).
- **SC-004**: Con 200 suscripciones, localizar y seleccionar 3 podcasts en el
  buscador no exige scroll en una lista de casillas y termina en menos de 30
  segundos.

## Assumptions

- Servidor ≥0.49.0 con el contrato descrito; el OpenAPI del servidor es
  referencia secundaria y este prompt manda en caso de conflicto.
- Se reutilizan autenticación, cliente API, repositorios y pantallas de
  listas actuales. La planificación técnica (seguimiento de la constitución,
  modelos, arquitectura) se decide en `/speckit.plan`, no en esta
  especificación.
- UI en español en todos los textos nuevos y en el mapeo de errores (FR-009).
- Fuera de alcance: cambios de servidor, evaluación local de reglas como
  resultado final, etiquetas por episodio, fechas absolutas, exclusiones
  manuales y congelar una smart a manual.
