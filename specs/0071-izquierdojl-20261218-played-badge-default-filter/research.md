# Research: Insignia de episodios reproducidos y filtro por defecto en Inicio y Suscripciones

**Date**: 2026-12-18
**Feature**: `specs/0071-izquierdojl-20261218-played-badge-default-filter`
**Input**: [spec.md](spec.md) + código actual de la app + constitución

## Resumen de decisiones

| ID | Decisión | Impacto |
|---|---|---|
| D1 | `EpisodeFilter` y el predicado de estado pasan a `domain/podcasts` reutilizando `EpisodeProgressState` | Una única regla de clasificación para UI, VMs y tests |
| D2 | Una preferencia local `default_episode_filter` en `InstancePrefs`, valor por defecto `ALL` y fallback ante corrupción | Persistencia compartida por Inicio y Suscripciones; sin servidor |
| D3 | Cada pantalla lee la preferencia una vez al acceder; el filtro manual es temporal y no se persiste | Cumple «filtro por defecto al acceder» sin estado oculto |
| D4 | Inicio filtra client-side `continueListening` y `latestEpisodes` en el ViewModel; `subscriptions` y `queue` intactos | Sin peticiones extra ni cambios de API; secciones coherentes |
| D5 | Ficha del programa conserva filtrado server-side y estrena filtro inicial desde preferencia; búsqueda de Suscripciones filtra client-side sus resultados | Reutiliza contrato existente y evita paginación nueva |
| D6 | Componente compartido `EpisodePlayedBadge` con check, `contentDescription = "Reproducido"` y test tag; se retira el texto «Completado» de metadatos | Badge visible y accesible en todas las representaciones |
| D7 | El badge se integra en `EpisodeRow`, `EpisodeCard`, `PreviewEpisodeRow`, `QueueCard` y `QueueNowPlayingCard`; `ProgressRepo.progressChanged` notifica el fin de reproducción y `EpisodeActionsViewModel` lo reenvía a todas las pantallas, incluido detalle de lista y cola | Cobertura completa de FR-001/FR-004 |
| D8 | Sección de Configuración con selector de 4 opciones (2 filas de botones segmentados) y texto de ayuda | Encaja en el patrón Material 3 existente y es accesible |
| D9 | Filtro vacío con mensaje en español y acción «Ver todos» que restablece solo la vista actual | Cumple FR-009 sin alterar preferencia ni navegación |
| D10 | Tests de dominio, preferencias, ViewModels y Compose de componentes/flujos; sin cambios de DTOs ni backend | Cobertura Red-Green y gates CI sin dependencias nuevas |

## D1 — Clasificación y filtro en dominio

**Decisión**: mover `EpisodeFilter` desde
`feature/podcasts/show/PodcastShowViewModel.kt` a
`domain/podcasts/EpisodeFilter.kt`, conservando `apiValue` (`all`, `unplayed`,
`in_progress`, `completed`). Añadir en dominio un predicado
`EpisodeFilter.matches(episode: PodcastEpisode)` (o función equivalente) que
derive el estado con `progressState(positionSec, completed)` de
`EpisodeProgressState.kt`:

- `completed == true` → `COMPLETED` (manda sobre la posición).
- `positionSec > 0` sin completar → `IN_PROGRESS`.
- sin progreso, posición nula/cero sin completar → `NOT_STARTED`.

`ALL` acepta cualquier episodio; `UNPLAYED` solo `NOT_STARTED`; `IN_PROGRESS`
solo `IN_PROGRESS`; `COMPLETED` solo `COMPLETED`.

**Rationale**: la app ya modela los tres estados de escucha en dominio y la
ficha usa exactamente esos cuatro valores contra la API. Centralizar el
predicado evita que Inicio, Suscripciones y Ficha interpreten de forma distinta
un progreso ausente o un `completed=true` con posición cero. Al ser Kotlin puro
se testea sin Android.

**Alternativas consideradas**:
- Dejar el enum en `feature/podcasts/show` e importarlo desde Inicio y
  Suscripciones: rechazado por acoplar features y romper la dirección
  UI/feature → dominio.
- Filtrar en cada Composable: rechazado; la constitución prohíbe lógica de
  negocio en UI y complica los tests.

## D2 — Persistencia de la preferencia

**Decisión**: añadir a `InstancePrefs` (DataStore existente):

- clave `default_episode_filter` (string con el nombre del enum;
  `EpisodeFilter.ALL` por defecto);
- flujo `val defaultEpisodeFilter: Flow<EpisodeFilter>` con lectura tolerante
  (`runCatching { valueOf(name) }.getOrDefault(ALL)`);
- `suspend fun setDefaultEpisodeFilter(filter: EpisodeFilter)`.

No se añade migración ni almacenamiento por servidor: es una preferencia local
del dispositivo, coherente con `viewMode`, `themeMode` o
`podcastSubscriptionOrder`.

**Rationale**: el enunciado pide «en preferencias una opción por defecto»; una
sola clave local satisface a la vez Inicio y Suscripciones, sobrevive a
reinicios y no requiere backend. El fallback a `ALL` garantiza que un valor
corrupto no bloquee la app.

**Alternativas consideradas**:
- Guardar en `SharedPreferences` aparte: rechazado; duplicaría el mecanismo de
  ajustes ya centralizado en DataStore.
- Sincronizar por cuenta/servidor: rechazado por YAGNI y porque no hay
  endpoint para preferencias de UI.

## D3 — Momento de lectura y vida del filtro manual

**Decisión**: cada ViewModel lee `prefs.defaultEpisodeFilter` una vez al
crearse/abrir la pantalla:

- `PodcastHomeViewModel`: en `init`, obtiene el primer valor y lo usa como
  filtro inicial; `setFilter` cambia el estado de la lista actual sin escribir
  en DataStore.
- `PodcastShowViewModel`: al abrir el podcast por primera vez, obtiene el
  valor inicial antes de la primera carga efectiva; si la persona ya cambió el
  filtro durante la carga, no se pisa su elección.
- `SubscriptionsViewModel`: en `init`, inicializa el filtro de la búsqueda de
  episodios.
- `SettingsViewModel`: colecciona el flujo para mostrar el valor actual y
  persiste en cada cambio.

Al salir y volver a acceder a una pantalla se aplica de nuevo la preferencia
guardada; el filtro manual no se conserva entre visitas.

**Rationale**: responde literalmente a «filtro por defecto al acceder» y evita
que un cambio temporal en Inicio sobrescriba la configuración. Leer el flujo
una vez evita que la pantalla cambie a mitad de uso si se modifica la
preferencia en Configuración y se vuelve a una pantalla aún viva en la pila.

**Alternativas consideradas**:
- Persistir el último filtro elegido por pantalla: rechazado en la
  clarificación del 2026-12-18 (es temporal; manda la preferencia).
- Coleccionar el flujo continuamente en cada pantalla: rechazado; un cambio en
  Configuración alteraría una vista abierta sin solicitar «acceder de nuevo».

## D4 — Filtro en Inicio

**Decisión**: `PodcastHomeViewModel` mantiene el `PodcastHome` recibido y
expone en `PodcastHomeUi.Content` el filtro activo y las listas filtradas de
`continueListening` y `latestEpisodes` (calculadas en el ViewModel con el
predicado de dominio). `subscriptions` y `queue` se conservan sin tocar. La
pantalla muestra el control de filtro cuando hay contenido y aplica las listas
visibles tanto en `HomeList` como en `HomeGrid`.

Si existen episodios en el `PodcastHome` original pero ninguna de las dos
listas filtradas tiene elementos, se muestra «No hay episodios para este
filtro» y una acción «Ver todos» que llama a `setFilter(ALL)` en la visita
actual; Tus podcasts y el acceso a la cola siguen visibles. Con un filtro que
deja una sección sin episodios (p. ej. Completados oculta Continuar
escuchando), la sección vacía simplemente no se pinta.

**Rationale**: el endpoint `GET /podcasts/home` no acepta filtros y el
volumen de la portada es pequeño; filtrar en cliente da respuesta inmediata,
sin estados de carga ni cambios de API. Mantener `home` en el estado conserva
los datos de suscripciones/cola y minimiza el impacto en tests existentes.

**Alternativas consideradas**:
- Añadir query params al servidor: rechazado; la spec prohíbe cambios de
  backend y el filtro debe ser instantáneo.
- Filtrar solo `latestEpisodes`: rechazado por la clarificación del
  2026-12-18 (ambas secciones).

## D5 — Filtro en Suscripciones (ficha y búsqueda de episodios)

**Decisión**:
- **Ficha (`PodcastShowViewModel`)**: conserva el filtrado server-side
  existente (`filter.apiValue` en `repo.episodes`) y el estado `PodcastShowUi`;
  inyecta `InstancePrefs` para inicializar `filter` con la preferencia al
  abrir. La fila de chips existente se sustituye por el componente compartido
  `EpisodeFilterChips` con las mismas etiquetas y valores. Si el resultado
  filtrado queda vacío, el estado vacío ofrece «Ver todos» que aplica `ALL` en
  la visita actual.
- **Resultados de Episodios (`SubscriptionsViewModel` +
  `SubscriptionSearchResults`)**: la lista de podcasts de la pestaña no se
  toca. `SubscriptionSearchUi` añade `filter: EpisodeFilter` y una lista
  derivada `visibleResults` filtrada con el predicado de dominio sobre
  `results` (sin nuevas llamadas ni cambios de paginación). El control de
  filtro aparece cuando hay resultados del ámbito Episodios; si hay resultados
  pero ninguno cumple el filtro activo se muestra el mensaje de vacío filtrado
  y «Ver todos». `loadMoreEpisodes` sigue añadiendo a `results` y el filtro se
  reaplica; `onEpisodeProgressChanged` actualiza el progreso y la lista
  derivada se recalcula.

**Rationale**: la ficha ya tiene el contrato server-side probado y no conviene
reescribirlo; el buscador de episodios pagina desde el servidor y no tiene
parámetro de estado, por lo que filtrar la página cargada es la única opción
sin tocar API. El enunciado y la clarificación delimitan exactamente estos dos
puntos dentro de Suscripciones.

**Alternativas consideradas**:
- Añadir `filter` a `GET /podcasts/search/episodes`: rechazado; requiere
  backend y cambia el contrato.
- Filtrar la lista de podcasts por estado de episodios: rechazado; los
  podcasts no tienen estado de escucha propio y la clarificación lo excluye.

## D6 — Componente de insignia de reproducido

**Decisión**: crear `core/ui/components/EpisodePlayedBadge.kt` con un
composable sin estado que muestra `Icons.Filled.CheckCircle` (check visible,
tamaño legible ~18 dp y color de contraste del tema) con:

- `contentDescription = "Reproducido"`;
- `Modifier.testTag(TolochaTestTags.EPISODE_PLAYED_BADGE)`;
- sin interceptar clics (no altera el clic de la fila/tarjeta).

Se renderiza solo cuando `episode.progress?.completed == true`. Se retira el
token `"Completado"` de la línea de metadatos de `EpisodeRow` y
`PreviewEpisodeRow` para que el estado no dependa de un texto truncable y no
se anuncie dos veces.

**Rationale**: es un único punto de verdad visual y accesible, reutilizable en
fila, tarjeta, previsualización y cola. Mantener el check fuera de los
metadatos garantiza visibilidad con pantallas estrechas o fuente grande.

**Alternativas consideradas**:
- Mantener el icono actual de 14 dp solo en `EpisodeCard` y el texto en
  `EpisodeRow`: rechazado; es precisamente la ambigüedad comunicada.
- Usar un overlay sobre la carátula: rechazado como única ubicación; puede
  tapar la imagen y complica el contraste en carátulas claras; se prefiere la
  cabecera/meta con color del tema.

## D7 — Ubicación del badge y actualización en vivo

**Decisión**:
- `EpisodeRow`: badge en la cabecera, en una `Row` con el título (`weight(1f)`)
  para que quede visible a dos líneas sin desplazar el play de la derecha.
- `EpisodeCard`: sustituir el icono desnudo de 14 dp de la fila de metadatos
  por `EpisodePlayedBadge` (tamaño/cromado de insignia legible).
- `PreviewEpisodeRow`: badge junto al título/meta; se elimina el texto
  «Completado» de la meta.
- `QueueCard` y `QueueNowPlayingCard`: badge junto al título para episodios
  completados; se mantiene la lógica de «Quedan» sin cambios.
- Actualización: las pantallas que ya escuchan
  `EpisodeActionsViewModel.progressChanged` (Inicio, Ficha, Favoritos,
  búsqueda de Suscripciones) refrescan sus datos; se añade la observación en
  `PodcastListDetailScreen` y `QueueScreen` para que el badge y el filtro
  activo se actualicen también allí. Como la reproducción en segundo plano no
  emite ese flujo al completarse, se añade `ProgressRepo.progressChanged:
  SharedFlow<Long>` (emite tras un `report` exitoso con `completed != null`,
  no en keepalives periódicos) y `EpisodeActionsViewModel` lo reenvía a su
  propio `progressChanged`; el comportamiento de reproducción y cola no
  cambia (`data-model.md → EventoDeCambioDeProgreso.Fuente/Cuándo emite/Consumidor`).

**Rationale**: `EpisodeRow` y `EpisodeCard` ya son el denominador común de
casi todas las listas; completar las dos superficies restantes
(`PreviewEpisodeRow`, `QueueCard`) cubre el inventario real de representaciones
de episodio de la app sin duplicar componentes.

**Alternativas consideradas**:
- Crear una capa `EpisodeBadgeState` en dominio: rechazado; el estado ya está
  en `PodcastEpisode.progress.completed` y no hay reglas adicionales.
- Cambiar `EpisodeSheet`: fuera de alcance; no es una lista de episodios y ya
  muestra la acción de marcar reproducido/pendiente.

## D8 — Selector de preferencia en Configuración

**Decisión**: añadir `defaultEpisodeFilter: EpisodeFilter = EpisodeFilter.ALL`
a `SettingsUi`, un callback `onDefaultEpisodeFilterChange` en `SettingsActions`
y una sección `DefaultEpisodeFilterSection` dentro de `SettingsContent`,
cercana a las preferencias de podcast. Usa cuatro opciones con las etiquetas
compartidas (`Todos`, `Sin empezar`, `En progreso`, `Completados`) en dos
filas de `SingleChoiceSegmentedButtonRow` (patrón de
`PodcastStartSettings`) y un texto de ayuda: «Se aplica al abrir Inicio y los
episodios de tus suscripciones.». Tag estable
`TolochaTestTags.DEFAULT_EPISODE_FILTER`.

**Rationale**: cuatro botones segmentados en una sola fila se truncan en
pantallas estrechas; dos filas siguen el patrón ya usado en la app y exponen
el estado seleccionado a accesibilidad sin diálogo extra.

**Alternativas consideradas**:
- `DropdownMenu`: rechazado para el valor por defecto principal; oculta las
  opciones y el estado actual tras un toque extra.
- `RadioButton` en columna: válido, pero alarga Configuración; se prefiere el
  patrón segmentado ya establecido.

## D9 — Estados vacíos y acción «Ver todos»

**Decisión**: cuando el filtro activo no deja episodios visibles pero sí había
episodios antes de filtrar, mostrar un texto en español («No hay episodios
para este filtro») y una acción «Ver todos» que restablece `EpisodeFilter.ALL`
solo en la visita actual. No es un estado de error y no modifica la
preferencia. En Inicio se conserva Tus podcasts y el botón de cola; en
Suscripciones se conserva el término de búsqueda y la lista de podcasts cuando
no hay búsqueda activa.

**Rationale**: evita pantallas en blanco y da una salida de un toque sin
obligar a abrir Configuración. Mantener el término de búsqueda cumple el
comportamiento actual de Suscripciones.

**Alternativas consideradas**:
- Mostrar solo lista vacía: rechazado; el usuario podría pensar que no hay
  episodios en vez de que el filtro los oculta.
- Restablecer automáticamente a Todos: rechazado; contradice que el filtro
  actúa de verdad.

## D10 — Estrategia de pruebas y compatibilidad

**Decisión**:
- **Dominio**: tests JUnit de `EpisodeFilter.matches` para los cuatro valores,
  progreso nulo, posición cero, parcial, completado con posición cero y
  `completed=true` ganando a la posición.
- **Datos**: ampliar `InstancePrefsTest` con default `ALL`, round-trip de
  `setDefaultEpisodeFilter` y valor corrupto → `ALL`.
- **ViewModels/datos**: ampliar `ProgressRepoTest` y
  `EpisodeActionsViewModelTest` (evento de fin de reproducción y reenvío),
  `PodcastListDetailViewModelTest` (refresco silencioso que conserva
  elementos), `PodcastHomeViewModelTest` (filtro inicial, filtrado de ambas
  secciones, cambio temporal, vacío), `HomeShowViewModelTest` (filtro inicial
  desde preferencia y cambio con `apiValue`), `SubscriptionsViewModelTest`
  (filtro inicial, `visibleResults`, cambio y actualización de progreso) y
  `SettingsViewModelTest` (reflejo y persistencia). Actualizar stubs de
  `InstancePrefs` en tests existentes.
- **Compose**: ampliar `PodcastCardsTest` (badge presente/ausente y
  `contentDescription`), nuevo `EpisodeFilterChipsTest` (opciones, selección y
  callback), ampliar `PodcastPreviewSheetTest` (badge en lugar de texto),
  `QueueScreenTest` (badge en cola y en `QueueNowPlayingCard`),
  `SubscriptionSearchResultsTest` (chips y vacío filtrado) y
  `SettingsContentTest` (sección y selección).
- **Compatibilidad**: sin cambios de DTOs, endpoints, reproducción, cola,
  listas inteligentes ni dependencias; los episodios sin progreso se tratan
  como sin empezar.

**Rationale**: sigue la Regla Red-Green de la constitución para dominio,
datos y ViewModels, y añade Compose solo a componentes visuales reutilizables
y flujos críticos de esta feature. Permite ejecutar todos los gates sin
backend ni emulador para la lógica, reservando instrumentadas para UI.

**Alternativas consideradas**:
- Testear solo ViewModels: rechazado; el badge y la accesibilidad son el
  requisito visual principal y necesitan verificación Compose.
- Añadir tests instrumentados con Hilt/red: rechazado; el repositorio sigue el
  patrón de contenido stateless + tests de componentes.
