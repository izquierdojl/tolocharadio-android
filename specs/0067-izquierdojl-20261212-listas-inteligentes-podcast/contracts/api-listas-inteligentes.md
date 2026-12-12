# Contrato API consumido: listas inteligentes de podcast (0067)

Fuente de verdad: prompt de la feature (contrato del servidor TolochaRadio v0.49.0,
innegociable) y, como referencia secundaria, `GET /api/v1/openapi.json` del servidor.
Ante conflicto manda el prompt. Todas las rutas requieren `Authorization: Bearer` y
podcasts habilitados (si no: 403 `PODCASTS_DISABLED`). Errores:
`{error:{code,message,status}}`.

## Config

| Ruta | Respuesta relevante |
|------|---------------------|
| `GET /config` | `features.podcastSmartLists` anuncio de capacidad; límites reutilizados `podcastListsMax`=50, `podcastListItemsMax`=200 |

## Listas

| Ruta | Body / query | Respuesta | Errores |
|------|--------------|-----------|---------|
| `GET /podcasts/lists?episodeId=` | — | `200 {lists: PodcastListSummary[]}`; cada summary con `kind`, `rules` (null en manual; completo en smart), `revision`, `episodeCount`, fechas; `containsEpisode` solo con `episodeId` | 403 `PODCASTS_DISABLED` |
| `POST /podcasts/lists` | `{name, description?, kind?, rules?}` | `201 {list}` detalle | 400 `VALIDATION_ERROR` (rules en manual, nombre, reglas fuera de rango), 409 `LIST_NAME_TAKEN` (1–100 case-insensitive), 400 `LISTS_LIMIT_REACHED`, descripción >500 |
| `GET /podcasts/lists/{id}` | — | `200 {list}` con `kind`/`rules`; en smart `items` = resultado evaluado ahora (tras sort+limit) | 404 |
| `PATCH /podcasts/lists/{id}` | Manual: `{name?, description?}`. Smart: solo `{rules}` | `200 {list}`; en smart `revision` aumenta solo si las rules cambian de verdad | 400 `VALIDATION_ERROR` (incl. cambiar `kind` inmutable; sin modificar nada), 404, 409 `LIST_NAME_TAKEN` |
| `DELETE /podcasts/lists/{id}` | — | `200 {ok}` (igual manual y smart) | 404 |
| `POST /podcasts/lists/{id}/items` | `{episodeId}` | Solo manuales | 400 `LIST_SMART_READONLY` en smart (la UI ni lo intenta) |
| `DELETE /podcasts/lists/{id}/items/{episodeId}` | — | Solo manuales | 400 `LIST_SMART_READONLY` en smart |
| `PUT /podcasts/lists/{id}/order` | `{baseRevision, episodeIds}` | Solo manuales | 400 `LIST_SMART_READONLY` en smart |
| `POST /podcasts/lists/{id}/play` | — | `200 {queue}`; no modifica la lista | 400 `LIST_EMPTY`, 400 `QUEUE_LIMIT_REACHED`, 404 |

## Preview

| Ruta | Body | Respuesta |
|------|------|-----------|
| `POST /podcasts/lists/preview` | `{rules}` (objeto completo, `version=1`) | `{totalCount, limit, items}` — total antes del limit; no persiste. 400 `VALIDATION_ERROR` si las rules son inválidas |

## Reglas (SmartListRules)

Ver [data-model.md](../data-model.md): `subscribedOnly` (def true), `podcastIds`
(≤200 existentes; si no vacío entran aunque no haya suscripción), `categories` (≤20,
1–80), `q` (≤200, título sin acentos), `publishedWithinDays` (1–365, deslizante, sin
fecha ⇒ fuera), `status`, `favoritesOnly`, `min/maxDurationSec` (≥0, min≤max, exigen
duración conocida), `seasonNumber` (>0), `sort`, `limit` (1..200, def 200).
Combinación AND entre grupos, OR dentro de `podcastIds`/`categories`. Objeto estricto:
sin campos desconocidos; `version=1` obligatoria si se envían rules.

## Semántica que la app debe respetar

- `episodeCount` smart == `items.size` (visibles tras limit).
- `containsEpisode` smart = estar en el resultado **visible** tras sort+limit (no basta
  cumplir las reglas).
- `revision` smart cambia solo al cambiar las rules, NO al cambiar el contenido ⇒ la app
  refresca el detalle al abrir, en `onResume` y con pull-to-refresh, y nunca cachea el
  contenido por `revision`.
- Sin `kind` al crear = manual; `kind: smart` sin `rules` = defaults del servidor
  (válido); `rules` en una manual ⇒ 400.
