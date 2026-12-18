# UI Contracts: Insignia de episodios reproducidos y filtro por defecto

**Feature**: `0071-izquierdojl-20261218-played-badge-default-filter`

No hay cambios en la API HTTP ni en DTOs. Los contratos siguientes describen
las interfaces de UI y estado que deben respetar implementación y tests.

## 1. Insignia de reproducido (`EpisodePlayedBadge`)

| Aspecto | Contrato |
|---|---|
| Entrada | Sin estado de negocio; el contenedor decide mostrarlo si `episode.progress?.completed == true` |
| Visual | Icono de check (`Icons.Filled.CheckCircle`) visible, con tamaño y color de contraste del tema |
| Accesibilidad | `contentDescription = "Reproducido"`; no intercepta clics |
| Test tag | `TolochaTestTags.EPISODE_PLAYED_BADGE` |
| Superficies | `EpisodeRow` (cabecera, junto al título), `EpisodeCard` (fila de metadatos), `PreviewEpisodeRow` (cabecera/meta), `QueueCard` (cabecera), `QueueNowPlayingCard` (cabecera si está completado) |
| Estados | Presente si `completed == true`; ausente si `progress == null`, `positionSec == 0` sin completar, o parcial sin completar |
| Metadatos | No mostrar el texto «Completado» como único indicador; retirar el token duplicado de la meta |
| Actualización | Al cambiar el estado (marcar reproducido/pendiente o completar reproducción) debe reflejarse sin recargar manualmente la pantalla; la finalización de reproducción se propaga mediante `ProgressRepo.progressChanged` reenviado por `EpisodeActionsViewModel.progressChanged` |

Criterios de aceptación verificables:
- `EpisodeRow` y `EpisodeCard` con episodio completado contienen el nodo con
  `contentDescription = "Reproducido"` y tag `EPISODE_PLAYED_BADGE`.
- El mismo episodio sin empezar o en progreso no contiene ese nodo.
- El nodo de badge está dentro de los límites visibles de la fila/tarjeta y
  no sustituye ni oculta «Reproducir»/«Pausar», favorito, descarga o arrastre.

## 2. Control de filtro de episodios (`EpisodeFilterChips`)

| Aspecto | Contrato |
|---|---|
| Opciones | `Todos`, `Sin empezar`, `En progreso`, `Completados` en ese orden |
| Entrada | `selected: EpisodeFilter`, `onSelect: (EpisodeFilter) -> Unit` |
| Semántica | Cada opción es seleccionable; el lector de pantalla anuncia nombre y estado seleccionado |
| Test tags | `TolochaTestTags.EPISODE_FILTER_CHIPS` en el contenedor; tags por opción o texto visible |
| Consulta | Cambiar de opción llama a `onSelect` una vez; no origina peticiones de red en Inicio ni en búsqueda de Suscripciones |
| Visibilidad | Inicio: con contenido; Suscripciones: resultados del ámbito «Episodios»; Ficha: chips actuales sustituidos por el componente compartido |

Estados vacíos del filtro:
- Si hay episodios de origen pero ninguno cumple un filtro activo distinto de
  `EpisodeFilter.ALL`:
  - Texto: `No hay episodios para este filtro`.
  - Acción visible `Ver todos` que aplica `EpisodeFilter.ALL` en la visita
    actual.
  - No es un estado de error; no borra término de búsqueda ni navega fuera.
- Con el filtro `Todos` y sin episodios se conserva el estado vacío existente
  de cada pantalla, sin acción redundante «Ver todos».
- En Inicio se mantienen visibles `Tus podcasts` y el acceso a la cola.
- En Suscripciones, si no hay búsqueda activa, se mantiene la lista de
  podcasts; el filtro solo afecta a resultados de episodios.

## 3. Preferencia de filtro por defecto (`DefaultEpisodeFilterSection`)

| Aspecto | Contrato |
|---|---|
| Ubicación | Configuración (`SettingsScreen`), junto a ajustes de podcast |
| Etiqueta | «Filtro de episodios por defecto» |
| Opciones | `Todos`, `Sin empezar`, `En progreso`, `Completados` |
| Valor inicial | `EpisodeFilter.ALL` (`Todos`) en instalaciones nuevas y actualizadas |
| Ayuda | «Se aplica al abrir Inicio y los episodios de tus suscripciones.» |
| Persistencia | Inmediata al seleccionar, en DataStore local; sobrevive a reinicios |
| Accesibilidad | Opción seleccionada anunciada; tag `TolochaTestTags.DEFAULT_EPISODE_FILTER` |
| Aplicación | Al acceder a Inicio y a las listas de episodios de Suscripciones; un cambio manual posterior no modifica la preferencia |

## 4. Interacciones que NO deben cambiar

- Reproducción, cola, descargas, progreso de escucha, suscripciones y listas
  inteligentes mantienen su contrato actual.
- La pestaña Suscripciones sigue mostrando la lista de podcasts sin filtro por
  estado de episodios.
- Los filtros propios de las listas inteligentes no se sobrescriben con la
  preferencia global.
- La API y los DTOs no cambian.
