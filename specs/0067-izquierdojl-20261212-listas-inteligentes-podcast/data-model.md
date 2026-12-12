# Data Model: Listas inteligentes de podcast (0067)

Modelo único serializable en `data/remote/dto/PodcastListDtos.kt` (research D2); la
misma forma sirve para leer respuestas y para construir el objeto completo de
create/edit/preview.

## SmartListRules

| Campo | Tipo | Default | Validación (contrato servidor; espejo cliente solo UX) |
|-------|------|---------|----------------------------------------------------------|
| `version` | Int | 1 | Obligatoria = 1 si se envían rules; sin campos desconocidos |
| `subscribedOnly` | Boolean | true | Si `podcastIds` no vacío, se ignora al evaluar |
| `podcastIds` | List<Long> | [] | ≤200, existentes; OR entre ellos |
| `categories` | List<String> | [] | ≤20, cada una 1–80; OR entre ellas |
| `q` | String? | null | ≤200 (título, sin acentos al evaluar) |
| `publishedWithinDays` | Int? | null | 1–365; ventana deslizante; sin fecha de publicación ⇒ fuera |
| `status` | String | "all" | all\|unplayed\|in_progress\|completed |
| `favoritesOnly` | Boolean | false | — |
| `minDurationSec` | Int? | null | ≥0; exige duración conocida |
| `maxDurationSec` | Int? | null | ≥0 y ≥ minDurationSec; exige duración conocida |
| `seasonNumber` | Int? | null | >0 |
| `sort` | String | "recent" | recent\|oldest\|title\|duration_desc\|duration_asc |
| `limit` | Int | 200 | 1..200 |

Combinación AND entre grupos, OR dentro de `podcastIds`/`categories` (semántica del
servidor; la app nunca la evalúa como resultado final).

**Plantillas** (solo precargan el borrador en el editor, al crear):

- «Novedades de la semana»: `publishedWithinDays=7`, `sort="recent"`, resto defaults.
- «Sin escuchar»: `status="unplayed"`, resto defaults (clarification 2026-12-12).

**Codificación**: el envío (create/PATCH/preview) MUST contener el objeto completo con
todos los campos (research D2: `@EncodeDefault` + test). Al leer, cualquier campo
ausente cae a su default (servidores antiguos o respuestas parciales).

## PodcastListSummary (ampliación)

Campos actuales sin cambio más:

| Campo | Tipo | Default | Nota |
|-------|------|---------|------|
| `kind` | String | "manual" | "manual"\|"smart"; ausente (servidor antiguo) ⇒ manual (FR-010) |
| `rules` | SmartListRules? | null | null en manual; objeto normalizado completo en smart |

`containsEpisode` sigue siendo opcional y solo presente si se pidió `?episodeId=`.

## PodcastList (ampliación)

Mismos dos campos añadidos (`kind`, `rules`) sobre la forma actual. `toSummary()` los
propaga. En smart, `episodeCount == items.size` (visibles tras sort+limit) y `items` es
el resultado evaluado ahora por el servidor.

## PodcastListPreview (nuevo)

| Campo | Tipo | Nota |
|-------|------|------|
| `totalCount` | Int | Coincidencias antes del `limit` |
| `limit` | Int | Límite aplicado (de las rules pedidas) |
| `items` | List<PodcastEpisode> | Primeros episodios tras sort+limit (la UI muestra 10, FR-005) |

Forma según [contracts/api-listas-inteligentes.md](contracts/api-listas-inteligentes.md):
cuerpo plano `{totalCount, limit, items}`. Si la verificación T002 de tasks.md
encontrase envoltura `{preview}` en el servidor real, el DTO se adapta a esa forma
exacta (test de serialización primero) y se anota el cambio en T009.

## Bodies de request (en `PodcastsApi.kt`, junto a los actuales)

| Body | Campos | Uso |
|------|--------|-----|
| `CreateListBody` | `name`, `description?`, `kind? = "manual"`, `rules?` | Amplía el actual: manual ⇒ sin `kind`/`rules` (como hoy); smart ⇒ `kind="smart"` + objeto rules completo |
| `UpdateListBody` | `name?`, `description?`, `rules?` | Manual: como hoy. Smart: solo `rules` (nombre/desc en solo lectura, clarification); `kind` nunca se envía |
| `PreviewListBody` | `rules` | `POST /podcasts/lists/preview`, no persiste |

## CachedPodcastList (Room v10 → v11)

| Columna | Tipo | Nota |
|---------|------|------|
| `kind` | TEXT NOT NULL DEFAULT 'manual' | Migración rellena las filas existentes como manuales |
| `rulesJson` | TEXT NULL | JSON de `SmartListRules` (solo smart); alimenta resumen/edición offline del índice, nunca el detalle |

Regla de persistencia (research D3): smart ⇒ `itemsJson = null` siempre (sin reutilizar
caché por `revision`); manual ⇒ comportamiento 0065 intacto.

## PodcastCapabilities (ampliación)

| Campo | Tipo | Nota |
|-------|------|------|
| `smartLists` | Boolean | `features.podcasts && features.podcastSmartLists == true` |

## Relaciones y transiciones

- `PodcastList.rules != null` ⇔ `kind == "smart"` (invariante del servidor; en cliente
  se trata `kind` como fuente del distintivo y `rules` puede ser null defensivamente ⇒
  editor precarga defaults y resumen vacío).
- `revision`: en smart solo cambia al cambiar las rules (la devuelve el servidor; la app
  no la incrementa nunca).
- Sin entidades Room nuevas ni tablas nuevas: solo dos columnas en `podcast_lists_cache`.
