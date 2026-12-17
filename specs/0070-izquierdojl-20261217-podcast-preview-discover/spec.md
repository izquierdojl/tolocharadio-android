# Feature Specification: Previsualización de podcasts desde Descubrir

**Feature Branch**: `0070-izquierdojl-20261217-podcast-preview-discover`

**Created**: 2026-12-17

**Status**: Done (2026-12-17; todo verificado, incluida revisión visual en emulador por el usuario)

**Input**: User description: "Implementa en la app móvil la previsualización de podcasts desde Descubrir, con paridad funcional con la web. No hay cambios en la API ni en el backend: todo el contrato ya existe.

CONTEXTO
- En la pantalla de Descubrir hay resultados de búsqueda y un ranking de podcasts populares. Cada tarjeta muestra metadatos y un botón «Suscribirse».
- Al pulsar una tarjeta (fuera de sus botones internos) debe abrirse una vista de previsualización (modal, bottom sheet o pantalla superpuesta, según el patrón de la app) sin abandonar Descubrir.

FLUJO
1. Al abrir la previsualización, llama a POST /api/v1/podcasts/resolve con { feedUrl } de la tarjeta. Requiere autenticación. No crea suscripción; puede tardar porque descarga y valida el RSS. Muestra estado de carga.
2. Respuesta { podcast, episodes: { items, pagination } }. episodes.items ordenado por fecha descendente y limitado a 20. Mostrar SOLO los 10 primeros.
3. Muestra portada, título, autor y descripción breve; botón Suscribirse/Suscrito según podcast.isSubscribed (suscripción vía POST /api/v1/podcasts/subscriptions con feedUrl o podcastId; actualiza estado, confirma e invalida cachés de suscripciones y del inicio; si falla, error y conserva estado anterior); enlace «Ver todos» a la ficha existente del podcast; lista compacta de hasta 10 episodios (título, fecha de publicación, duración y progreso si existe) con única acción reproducir/pausar (y reintentar si falla), sin favorito, cola manual, listas, descarga ni ficha de episodio.
4. Reproducir usa el reproductor existente; PUT /api/v1/podcasts/queue/current con { episodeId, previous: \"next\" } (reutilizar si ya lo hace). Episodio suena y queda «En reproducción»; el anterior no completado pasa al principio de «A continuación». Reproducir sin estar suscrito está permitido.
5. Estados: cargando; error al resolver con mensaje, reintentar y cerrar (sin cierre automático); cierre por botón, gesto/atrás o toque fuera según patrón de la app, devolviendo foco/estado a la tarjeta de origen.
6. En la tarjeta de Descubrir: tocar tarjeta o título abre la previsualización; tocar Suscribirse ejecuta solo la suscripción existente y NO abre la previsualización; mantener comportamiento y cachés actuales.
7. Sin endpoints/campos nuevos ni cambios en backend; no modificar la ficha del podcast (sigue mostrando todas sus acciones aunque no esté suscrito); no permitir más acciones que reproducir en la previsualización.

PRUEBAS
- Añade pruebas de UI/estado para: abrir previsualización al tocar tarjeta, no abrirla al pulsar Suscribirse, mostrar como máximo 10 episodios, reproducir/pausar y registrar el episodio en la cola, suscribirse y actualizar estado, navegar a «Ver todos», estado de carga, error con reintento y cierre accesible.
- Verifica que la reproducción no se interrumpe al abrir o cerrar la previsualización y que no se altera el orden de la cola más allá de la regla normal de episodio en reproducción."

## Clarifications

### Session 2026-12-17

- Q: El reproductor Android ya llama a `PUT /podcasts/queue/current` con `{episodeId}` sin `previous` (el servidor aplica `"next"` por defecto y así se decidió en la spec 0063), mientras que la web envía `previous: "next"` explícitamente. ¿Enviamos `previous: "next"` explícito o reutilizamos la petición existente sin cambios? → A: Reutilizar sin cambios: se mantiene el cuerpo `{episodeId}` existente y el servidor aplica `previous: "next"` por defecto, con el mismo efecto en el orden de la cola; no se modifica el DTO compartido ni su test.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Abrir y explorar la previsualización de un podcast desde Descubrir (Priority: P1)

Como usuario que está explorando podcasts en Descubrir, quiero tocar una tarjeta de resultado de búsqueda o del ranking de populares y ver una previsualización con los datos del podcast y sus episodios recientes, sin perder la pantalla de Descubrir, para decidir si me interesa escucharlo o suscribirme.

**Why this priority**: Es el núcleo de la feature: sin poder abrir la previsualización desde la tarjeta y ver su contenido no existe el flujo de descubrimiento aumentado. Además protege la interacción existente de la tarjeta (el botón Suscribirse debe seguir funcionando sin abrir la previsualización).

**Independent Test**: Desde Descubrir, tocar la tarjeta o el título de un podcast y comprobar que se abre la previsualización sin abandonar Descubrir, se muestra el indicador de carga, luego portada, título, autor, descripción y como máximo 10 episodios; cerrarla devuelve el foco a la tarjeta de origen. Pulsar «Suscribirse» en la tarjeta ejecuta solo la suscripción existente y no abre la previsualización.

**Acceptance Scenarios**:

1. **Given** un resultado de búsqueda o una tarjeta del ranking de populares en Descubrir, **When** el usuario toca la tarjeta o su título fuera de los botones internos, **Then** se abre la previsualización sin abandonar Descubrir y se muestra el indicador de carga mientras se resuelve el feed.
2. **Given** una tarjeta con su botón «Suscribirse», **When** el usuario toca «Suscribirse» (o «Suscrito» si ya lo está), **Then** se ejecuta únicamente el flujo ya existente de la tarjeta (suscripción o baja si ya estaba suscrito) y NO se abre la previsualización (el evento no se propaga a la tarjeta).
3. **Given** la previsualización abierta y resuelta con éxito, **When** se muestra el contenido, **Then** se ven portada, título, autor y descripción breve del podcast, junto con una lista compacta con los 10 primeros episodios como máximo (aunque la respuesta contenga hasta 20), ordenados de más reciente a más antiguo.
4. **Given** la lista de hasta 10 episodios, **When** se renderiza cada fila, **Then** muestra título, fecha de publicación, duración y progreso si existe; no ofrece ninguna acción salvo reproducir/pausar (y reintentar si el episodio está en error).
5. **Given** la previsualización abierta, **When** el usuario la cierra mediante botón, gesto/atrás o toque fuera según el patrón de la app, **Then** vuelve a Descubrir sin navegación lateral y el foco/estado regresa a la tarjeta de origen.
6. **Given** un podcast sin episodios en la respuesta, **When** se muestra la previsualización, **Then** se ven los datos del podcast, un estado vacío claro para episodios y no hay errores ni acciones no permitidas.

---

### User Story 2 - Reproducir y pausar episodios desde la previsualización con el reproductor existente (Priority: P1)

Como usuario que está previsualizando un podcast, quiero reproducir o pausar cualquiera de sus episodios recientes directamente desde la previsualización, sin estar suscrito, para escucharlo de inmediato y que quede como episodio en reproducción en la cola sincronizada de la app.

**Why this priority**: Reproducir es la única acción por episodio permitida en la previsualización y el motivo principal para previsualizar sin suscribirse. Debe reutilizar el reproductor y la cola existentes para no fragmentar la experiencia ni alterar el orden de la cola.

**Independent Test**: Abrir la previsualización de un podcast no suscrito, pulsar reproducir en un episodio y comprobar que suena con el reproductor de podcasts existente, que aparece como «En reproducción» en la cola y que el episodio anterior no completado pasa al principio de «A continuación»; pausar/reanudar y reintentar tras error funcionan; abrir o cerrar la previsualización no interrumpe la reproducción ni reordena la cola más allá de la regla normal.

**Acceptance Scenarios**:

1. **Given** un episodio de la previsualización sin reproducir y el usuario no suscrito al podcast, **When** el usuario pulsa reproducir, **Then** el episodio empieza a sonar usando el reproductor de podcasts existente, queda registrado como episodio en reproducción en la cola sincronizada reutilizando el flujo existente (`PUT /podcasts/queue/current` con `{ "episodeId": <id> }`; el servidor aplica `previous: "next"` por defecto) y aparece en la cola como «En reproducción».
2. **Given** un episodio anterior en reproducción que no está completado, **When** se reproduce un nuevo episodio desde la previsualización, **Then** el anterior pasa al principio de «A continuación» y el nuevo queda como «En reproducción».
3. **Given** un episodio sonando iniciado desde la previsualización, **When** el usuario pulsa pausa y luego reproducir en esa misma fila, **Then** la reproducción se pausa y reanuda sobre el mismo episodio sin duplicarlo ni reordenar la cola.
4. **Given** un episodio cuyo estado de reproducción es fallido, **When** el usuario pulsa la acción de la fila, **Then** se ofrece reintentar y, al hacerlo, se reintenta la reproducción manteniendo la única acción permitida por episodio.
5. **Given** un episodio en reproducción (iniciado desde la previsualización o antes de abrirla), **When** el usuario abre o cierra la previsualización, **Then** la reproducción no se interrumpe ni cambia de estado y el orden de la cola no se altera más allá de la regla normal de episodio en reproducción.
6. **Given** la previsualización abierta, **When** el usuario toca la fila de un episodio fuera del control de reproducir/pausar, **Then** no se abre la ficha del episodio ni se ejecuta ninguna otra acción (favorito, cola manual, listas o descarga).

---

### User Story 3 - Suscribirse desde la previsualización (Priority: P1)

Como usuario que ha previsualizado un podcast y decide seguirlo, quiero suscribirme desde la misma previsualización y ver la confirmación y el estado actualizado, sin perder el contexto ni el episodio que esté sonando.

**Why this priority**: La suscripción es la conversión principal del descubrimiento y la previsualización debe permitir decidir y actuar en el mismo lugar, con la misma paridad que la web.

**Independent Test**: Abrir la previsualización de un podcast no suscrito y suscribirse: el botón cambia a «Suscrito», se muestra confirmación y las cachés de suscripciones y del inicio quedan invalidadas; si la petición falla, se muestra error y el botón conserva «Suscribirse». Con un podcast ya suscrito, el botón se muestra «Suscrito» y no se repite la suscripción.

**Acceptance Scenarios**:

1. **Given** un podcast no suscrito en la previsualización, **When** se muestra el botón principal, **Then** se ve «Suscribirse»; **Given** un podcast ya suscrito, **Then** se ve «Suscrito».
2. **Given** el botón «Suscribirse» en la previsualización, **When** el usuario lo pulsa, **Then** se envía la suscripción con `{ "feedUrl": podcast.feedUrl }` o `{ "podcastId": podcast.id }`, el estado cambia a «Suscrito», se muestra una confirmación visible y se invalidan las cachés de suscripciones y del inicio.
3. **Given** una suscripción en curso, **When** el usuario pulsa de nuevo repetidamente, **Then** no se lanzan solicitudes duplicadas y el botón refleja el estado en curso sin abrir otras vistas.
4. **Given** una suscripción que falla (red, servidor o error de sesión), **When** la petición termina en error, **Then** se muestra un mensaje de error en español y el estado anterior del botón se conserva («Suscribirse» si no estaba suscrito), sin perder la previsualización.
5. **Given** un podcast mostrado como «Suscrito» en la previsualización, **When** el usuario pulsa el botón, **Then** no se ejecuta ninguna baja ni acción no solicitada (la previsualización no ofrece cancelar suscripción).

---

### User Story 4 - Ir a la ficha completa del podcast con «Ver todos» (Priority: P2)

Como usuario que ha visto los episodios recientes en la previsualización, quiero abrir la ficha completa existente del podcast para ver todos sus episodios y acciones.

**Why this priority**: Da continuidad al descubrimiento y evita duplicar en la previsualización acciones que ya existen en la ficha. Depende de que la previsualización esté abierta (US1), pero no bloquea el MVP de previsualizar, reproducir y suscribirse.

**Independent Test**: Abrir la previsualización y pulsar «Ver todos»: se navega a la pantalla existente de detalle del podcast/episodios sin cambiar su comportamiento, y sus acciones siguen disponibles aunque el usuario no esté suscrito.

**Acceptance Scenarios**:

1. **Given** la previsualización de un podcast resuelta, **When** el usuario pulsa el enlace «Ver todos», **Then** se navega a la pantalla existente de ficha del podcast/episodios y la previsualización se cierra.
2. **Given** el usuario navega a la ficha desde «Ver todos» sin estar suscrito, **When** se muestra la ficha, **Then** esta conserva todas sus acciones y su comportamiento actuales sin cambios.
3. **Given** un episodio en reproducción, **When** el usuario pulsa «Ver todos», **Then** la reproducción continua sin interrumpirse.

---

### User Story 5 - Gestionar errores de resolución y cierre accesible (Priority: P2)

Como usuario, cuando el feed no se puede resolver (URL inválida, feed caído, error de red o de sesión), quiero ver un error claro dentro de la previsualización con opciones de reintentar y cerrar, sin que la vista se cierre sola, y poder cerrar siempre la previsualización de forma accesible.

**Why this priority**: Un feed lento o caído es un caso habitual al descubrir podcasts; sin manejo de error la vista quedaría bloqueada o se cerraría perdiendo el contexto. El cierre accesible es imprescindible para completar el flujo con teclado, lector de pantalla o gesto del sistema.

**Independent Test**: Abrir una tarjeta cuyo feed falla al resolver: ver indicador de carga, luego mensaje de error dentro de la previsualización con Reintentar y Cerrar; al reintentar con el feed ya disponible se muestra el contenido; cerrar con el botón (con nombre accesible), gesto/atrás o toque fuera devuelve el foco a la tarjeta de origen.

**Acceptance Scenarios**:

1. **Given** una tarjeta cuyo feed tarda en resolverse, **When** se abre la previsualización, **Then** se muestra un indicador de carga dentro de la previsualización y la vista no se cierra por sí sola; el cierre permanece disponible.
2. **Given** una resolución fallida (URL inválida, feed caído, error de red, 4xx/5xx o error de autenticación gestionado por el flujo existente), **When** termina la petición, **Then** se muestra un mensaje de error en español dentro de la previsualización con acciones de reintentar y cerrar, sin cierre automático ni pérdida de Descubrir.
3. **Given** la previsualización en estado de error, **When** el usuario pulsa Reintentar y el feed responde correctamente, **Then** se vuelve al estado de carga y se muestra el contenido resuelto.
4. **Given** la previsualización en cualquier estado (cargando, error o contenido), **When** el usuario cierra con el botón de cerrar (con nombre accesible), gesto/atrás o toque fuera según el patrón de la app, **Then** se cierra la previsualización y el foco vuelve a la tarjeta de origen.
5. **Given** la previsualización cerrada o descartada mientras hay una resolución o suscripción en curso, **When** llega la respuesta tardía, **Then** no se reabre la vista ni se aplica un estado obsoleto sobre Descubrir.

### Edge Cases

- `feedUrl` ausente, vacío o inválido en la tarjeta: el intento de resolución termina en error mostrado dentro de la previsualización con reintentar y cerrar.
- Feed caído, lento o con error de red temporal: indicador de carga mientras se espera y, al fallar, error con reintento; no se cierra automáticamente.
- Error de autenticación/sesión durante la resolución o la suscripción: se gestiona con el flujo existente de la app (renovación/re-login automático) y, si persiste, se muestra el error accionable en español sin perder la previsualización.
- Respuesta con 20 episodios: solo se muestran los 10 primeros; no hay paginación, «cargar más» ni acceso a la ficha del episodio desde la previsualización.
- Respuesta con 0 episodios: metadatos visibles, estado vacío de episodios y ninguna acción de reproducción.
- Episodio con campos opcionales ausentes (imagen, duración o progreso): la fila se muestra sin romperse, omitiendo el dato ausente o con un valor neutro, sin añadir acciones.
- Episodio ya en reproducción al abrir la previsualización: la fila refleja su estado y pulsar pausa/reproducir controla el reproductor global; abrir/cerrar la vista no altera la reproducción.
- Episodio fallido: la única acción de la fila permite reintentar; el resto de acciones siguen ausentes.
- Pulsaciones repetidas o rápidas en Suscribirse o Reintentar: no se duplican solicitudes ni se abre más de una previsualización.
- Suscripción fallida: se conserva el estado anterior del botón y la previsualización permanece abierta con el error visible.
- Cierre durante carga o error: vuelve a Descubrir con el foco en la tarjeta de origen; respuestas tardías no reabren la vista ni pisan el estado.
- Dispositivo con fuente grande o pantalla estrecha: la previsualización permite leer título/descripción y la lista de episodios y cerrar sin que los controles queden fuera de alcance.
- Reproducción iniciada antes de abrir la previsualización o mientras se navega a «Ver todos»: no se interrumpe ni se modifica la cola más allá de la regla normal al elegir un episodio distinto.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: En Descubrir, tanto en resultados de búsqueda como en el ranking de podcasts populares, tocar la tarjeta o su título (fuera de botones internos) MUST abrir una previsualización del podcast sin abandonar la pantalla de Descubrir. Tocar el botón «Suscribirse»/«Suscrito» de la tarjeta MUST ejecutar únicamente el flujo existente de la tarjeta (suscripción o baja si ya estaba suscrito, toggle actual) y NO MUST abrir la previsualización (detener la propagación del evento). El comportamiento actual del botón de suscripción y sus cachés MUST mantenerse.
- **FR-002**: Al abrir la previsualización se MUST consultar `POST /api/v1/podcasts/resolve` con `{ "feedUrl": "<feedUrl de la tarjeta>" }`, autenticado, sin crear suscripción. Mientras la respuesta está en curso se MUST mostrar un indicador de carga dentro de la previsualización; la vista MUST permanecer abierta y permitir cerrarla.
- **FR-003**: La previsualización MUST mostrar la portada, el título, el autor y la descripción breve del podcast devueltos por `podcast`, y una lista compacta con SOLO los 10 primeros episodios de `episodes.items` (aunque la respuesta contenga hasta 20 y venga ordenada por fecha descendente). Cada fila de episodio MUST mostrar título, fecha de publicación, duración y progreso si existe.
- **FR-004**: La ÚNICA acción por episodio en la previsualización MUST ser reproducir/pausar (y reintentar cuando el estado de reproducción sea fallido). MUST NOT mostrarse ni habilitarse favorito, cola manual, listas, descarga, apertura de ficha de episodio ni ninguna otra acción; tocar la fila fuera del control no MUST ejecutar acciones.
- **FR-005**: La previsualización MUST mostrar el botón de suscripción según `podcast.isSubscribed`: «Suscribirse» si no está suscrito y «Suscrito» si lo está. Al pulsar «Suscribirse», la app MUST enviar `POST /api/v1/podcasts/subscriptions` con `{ "feedUrl": podcast.feedUrl }` o `{ "podcastId": podcast.id }` y, al tener éxito, actualizar el estado a «Suscrito», mostrar una confirmación visible e invalidar las cachés de suscripciones y del inicio. Si falla, MUST mostrar un error en español y conservar el estado anterior. Un podcast ya «Suscrito» MUST NOT iniciar una baja ni una nueva suscripción desde la previsualización.
- **FR-006**: La previsualización MUST ofrecer el enlace «Ver todos» que navega a la pantalla existente de detalle de podcast/episodios y cierra la previsualización. Esa pantalla MUST conservar todas sus acciones (también sin suscripción) y su comportamiento actual, sin cambios.
- **FR-007**: Reproducir desde la previsualización MUST usar el reproductor de podcasts existente, sin crear un reproductor nuevo, y MUST permitirse aunque el usuario no esté suscrito al podcast. Al iniciar la reproducción de un episodio, este MUST quedar registrado como episodio en reproducción en la cola sincronizada reutilizando el flujo existente del reproductor (`PUT /api/v1/podcasts/queue/current` con `{ "episodeId": <id> }`, sin añadir `previous`; el servidor aplica `"next"` por defecto), sonar y aparecer en la cola como «En reproducción»; el episodio anterior, si no está completado, MUST pasar al principio de «A continuación». Pausar/reanudar el episodio actual MUST controlar el mismo reproductor sin duplicar entradas ni reordenar la cola.
- **FR-008**: Abrir o cerrar la previsualización MUST NOT interrumpir, pausar, detener ni reiniciar la reproducción en curso, ni MUST alterar el orden de la cola más allá de la regla normal de episodio en reproducción. Navegar con «Ver todos» tampoco MUST interrumpir la reproducción.
- **FR-009**: La previsualización MUST modelar al menos los estados de carga, error de resolución y contenido. Ante un error al resolver el feed (URL inválida, feed caído, error de red o error de sesión no recuperable), MUST mostrar un mensaje de error en español dentro de la previsualización con las acciones de reintentar y cerrar, MUST NOT cerrarse automáticamente y MUST mantener Descubrir intacta detrás. Reintentar MUST relanzar la resolución con el mismo `feedUrl`.
- **FR-010**: La previsualización MUST poder cerrarse mediante botón de cerrar (con nombre accesible para lectores de pantalla), gesto/atrás o toque fuera según el patrón de la app. Al cerrarse, MUST volver a Descubrir y devolver el foco/estado a la tarjeta de origen. Respuestas tardías tras cerrar MUST NOT reabrir la vista ni aplicar estado obsoleto.
- **FR-011**: La implementación MUST NOT añadir endpoints ni campos nuevos a la API ni modificar el backend; MUST usar el contrato existente `{ podcast, episodes: { items, pagination } }` con los campos indicados (`podcast`: `id`, `feedUrl`, `title`, `author`, `description`, `imageUrl`, `link`, `categories`, `episodeCount`, `isSubscribed`, …; episodio: `id`, `podcastId`, `title`, `description`, `publishedAt`, `durationSec`, `imageUrl`, `episodeNumber`, `seasonNumber`, `explicit`, `progress`, `isFavorite`). Los campos opcionales ausentes MUST tolerarse sin romper la vista.
- **FR-012**: El trabajo MUST incluir pruebas automatizadas de UI/estado que cubran como mínimo: abrir la previsualización al tocar la tarjeta o el título; no abrirla al pulsar Suscribirse; mostrar como máximo 10 episodios; reproducir/pausar y reintentar con el registro del episodio en la cola (`PUT /podcasts/queue/current`, regla de «A continuación»); suscribirse y actualizar el estado e invalidar cachés (éxito y fallo conservando estado); navegar a «Ver todos»; estado de carga; error con reintento; cierre accesible devolviendo foco; y verificación de que abrir/cerrar la previsualización no interrumpe la reproducción ni altera el orden de la cola más allá de la regla normal.

#### Contrato API existente (restricción dura, sin cambios en servidor)

- `POST /api/v1/podcasts/resolve` — body `{ "feedUrl": string }`; autenticado; no crea suscripción; respuesta `{ "podcast": { id, feedUrl, title, author, description, imageUrl, link, categories[], episodeCount, isSubscribed, … }, "episodes": { "items": [ { id, podcastId, title, description, publishedAt, durationSec, imageUrl, episodeNumber, seasonNumber, explicit, progress, isFavorite } ], "pagination": { offset, limit, hasMore } } }`; `episodes.items` ordenado por fecha descendente y limitado a 20; la previsualización muestra solo `items.slice(0, 10)`.
- `POST /api/v1/podcasts/subscriptions` — body `{ "feedUrl": string }` o `{ "podcastId": <id> }`; autenticado; invalida cachés de suscripciones y del inicio al tener éxito.
- `PUT /api/v1/podcasts/queue/current` — body `{ "episodeId": <id> }` en Android (el servidor acepta `previous?` y aplica `"next"` por defecto, reordenando el anterior no completado al principio de «A continuación»); autenticado; registra el episodio actual.
- Sin endpoints nuevos, sin campos nuevos, sin cambios en el backend ni en el contrato de la ficha del podcast.

### Key Entities *(include if feature involves data)*

- **Podcast de previsualización**: datos devueltos por `resolve` (`id`, `feedUrl`, `title`, `author`, `description`, `imageUrl`, `link`, `categories`, `episodeCount`, `isSubscribed`, …); origen de la tarjeta en Descubrir mediante `feedUrl`.
- **Episodio de previsualización**: ítem de `episodes.items` con `id`, `podcastId`, `title`, `description`, `publishedAt`, `durationSec`, `imageUrl`, `episodeNumber`, `seasonNumber`, `explicit`, `progress`, `isFavorite`; en la vista solo se consumen los 10 primeros y se muestran título, fecha, duración, progreso y estado de reproducción; el resto de campos no se expone como acciones.
- **Estado de previsualización**: carga, error con reintento/cierre, contenido resuelto y estado de suscripción del podcast (Suscribirse/Suscrito, con solicitud en curso y confirmación/error).
- **Cola y episodio en reproducción**: episodio actual en el reproductor existente, estado «En reproducción» y lista «A continuación» con la regla de que el episodio anterior no completado pasa al principio.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Desde Descubrir se puede abrir la previsualización de una tarjeta de búsqueda o del ranking en un toque y ver sus metadatos y como máximo 10 episodios sin abandonar Descubrir; el 100 % de los escenarios de aceptación de US1–US5 queda cubierto por pruebas automatizadas de UI/estado.
- **SC-002**: Pulsar «Suscribirse» en una tarjeta de Descubrir nunca abre la previsualización (0 aperturas no deseadas en pruebas) y mantiene exactamente el flujo de suscripción y cachés existentes.
- **SC-003**: Abrir o cerrar la previsualización no interrumpe la reproducción (0 interrupciones/paradas/reinicios no deseados en pruebas) y no produce cambios en la cola distintos de la regla normal de episodio en reproducción.
- **SC-004**: El 100 % de las reproducciones iniciadas desde la previsualización registran el episodio como actual con la llamada y cuerpo existentes, lo muestran como «En reproducción» y mueven el episodio anterior no completado al principio de «A continuación»; reproducir sin suscripción funciona.
- **SC-005**: El 100 % de las suscripciones exitosas desde la previsualización actualizan el botón a «Suscrito», muestran confirmación e invalidan las cachés de suscripciones y del inicio; el 100 % de los fallos muestran error y conservan el estado anterior.
- **SC-006**: La vista muestra como máximo 10 episodios aunque la respuesta contenga 20; ninguna fila de episodio ofrece acciones distintas de reproducir/pausar/reintentar; no aparecen favorito, cola manual, listas, descarga ni apertura de ficha de episodio.
- **SC-007**: Ante un error de resolución, el 100 % de los casos muestra el error dentro de la previsualización con reintentar y cerrar sin cierre automático; el cierre por botón accesible, gesto/atrás o toque fuera devuelve el foco a la tarjeta de origen.
- **SC-008**: «Ver todos» navega a la ficha existente del podcast con su comportamiento intacto (todas sus acciones siguen disponibles aunque no haya suscripción) y sin interrumpir la reproducción en curso.
- **SC-009**: No se añade ningún endpoint ni campo de API ni se modifica el backend; la ficha del podcast no cambia de comportamiento.

## Assumptions

- El contrato OpenAPI del servidor ya ofrece `POST /podcasts/resolve`, `POST /podcasts/subscriptions` y `PUT /podcasts/queue/current` con la forma descrita; no se requieren cambios de servidor ni migraciones.
- La previsualización se presenta como hoja modal inferior (`ModalBottomSheet`) siguiendo el patrón ya usado por la app, sin crear una sección nueva de navegación.
- La suscripción desde la previsualización usa `podcastId` por paridad con la web; el contrato admite también `feedUrl`.
- El reproductor de podcasts existente ya es la única fuente de verdad de reproducción y cola; su flujo actual llama a `PUT /podcasts/queue/current` con `{episodeId}` y el servidor aplica `previous: "next"` por defecto, así que se reutiliza sin cambios (sin tocar el DTO compartido ni su test).
- La previsualización no ofrece baja de suscripción; «Suscrito» es un estado informativo y el botón no ejecuta una baja. La baja sigue estando en los flujos existentes de la tarjeta (cuando ya está suscrita), Suscripciones y ficha.
- Los errores de autenticación se gestionan con el mecanismo automático de sesión de la app; si no se recuperan, se muestran como error accionable en español.
- Los textos visibles nuevos y los mapeos de error están en español; no se filtran mensajes técnicos crudos del servidor ni datos personales.
- Fuera de alcance: cambios en la API o backend, nuevos campos/endpoints, paginación o «cargar más» en la previsualización, acciones de favorito/cola manual/listas/descarga/ficha de episodio en la previsualización, cambiar la ficha del podcast y el flujo de suscripción/baja fuera de la previsualización.
