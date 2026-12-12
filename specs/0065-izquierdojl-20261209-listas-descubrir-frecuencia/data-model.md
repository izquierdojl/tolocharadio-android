# Data Model: Listas de episodios y actividad de programas en Descubrir

Spec: [spec.md](spec.md) · Plan: [plan.md](plan.md)

## Entidades de dominio / red

### PodcastListSummary (lista personalizada)

| Campo | Tipo | Reglas |
|-------|------|--------|
| `id` | Long | identidad en el servidor |
| `name` | String | 1–100 caracteres tras `trim`; único por cuenta (`LIST_NAME_TAKEN`) |
| `description` | String? | ≤ 500 caracteres; vacío se trata como ausente |
| `revision` | Int | sube con cada cambio de contenido u orden; base del reordenado optimista |
| `episodeCount` | Int | ≥ 0 |
| `createdAt`, `updatedAt` | Long | epoch ms |
| `containsEpisode` | Boolean? | solo si se consultó con `episodeId` |

### PodcastList (detalle)

`PodcastListSummary` + `items: List<PodcastEpisode>` en el orden de la lista; un episodio aparece como máximo una vez (FR-012). `PodcastEpisode` ya existe y trae progreso e `isFavorite`.

### FixedList (solo UI)

`FAVORITES` y `DOWNLOADS`: no se persisten ni tienen id de servidor. Llevan nombre, icono, contador (favoritos / descargas) y ruta de destino. Siempre van delante de las personalizadas (FR-002) y no ofrecen editar, eliminar ni reordenar (FR-006).

### PodcastActivity (resultado de Descubrir)

Campos añadidos a `PodcastSearchResult`:

| Campo | Tipo | Notas |
|-------|------|-------|
| `latestEpisodeAt` | Long? | epoch ms; ≤ 0 o inválido → ausente; futuro → «hoy» |
| `episodeCount` | Int? | nulo si el directorio no lo da |
| `estimatedFrequency` | String? | `daily`, `several-per-week`, `weekly`, `biweekly`, `monthly`, `quarterly`, `sporadic`; otro valor → ausente |

Derivados (no se guardan): antigüedad relativa, etiqueta de frecuencia, `isStale` (último episodio > 365 días).

## Persistencia local (Room v10)

Tabla `podcast_lists_cache` (una fila por lista personalizada):

| Columna | Tipo | Notas |
|---------|------|-------|
| `id` | INTEGER, PK | id de la lista |
| `name` | TEXT | |
| `description` | TEXT, nulo | |
| `revision` | INTEGER | |
| `episodeCount` | INTEGER | |
| `position` | INTEGER | orden devuelto por el servidor (por nombre) |
| `itemsJson` | TEXT, nulo | episodios serializados; nulo si el detalle no se abrió nunca |
| `cachedAt` | INTEGER | epoch ms |

- Sustitución atómica de todo el resumen tras cada `GET /podcasts/lists` correcto; abrir el detalle actualiza `itemsJson` de su fila.
- No lleva `serverId`: la tabla pertenece siempre al servidor activo y se vacía en `CacheManager.clearAll()` al cambiar de servidor (FR-015); no contiene credenciales ni URLs firmadas.
- Migración `MIGRATION_9_10`: `CREATE TABLE podcast_lists_cache (…)`. Sin cambios en tablas existentes.

## Transiciones de estado

- **Lista**: `creada → (editada | episodios añadidos/quitados/reordenados)* → eliminada`. Cada cambio de contenido u orden incrementa `revision`.
- **Reordenado**: `orden local arrastrado → PUT order(baseRevision)` → éxito (nueva revisión) | `LIST_CONFLICT` (recarga y aviso) | error de red (se restaura el orden anterior).
- **Pantalla «Listas»**: `Cargando → Contenido | Error(reintento) | SinConexión(caché, solo lectura)`.
