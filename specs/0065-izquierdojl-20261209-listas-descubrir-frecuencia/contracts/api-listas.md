# Contrato de API consumido: listas y actividad de programas

Fuente de verdad: `GET /api/v1/openapi.json` del servidor (repo `tolocharadio`, `apps/api/src/openapi.ts` y `routes/podcastLists.ts`). Todas las rutas requieren `Authorization: Bearer` y que el servidor tenga podcasts habilitados (si no: 403 `PODCASTS_DISABLED`). Errores: `{error:{code,message,status,details?}}`.

## Listas

| Método y ruta | Cuerpo | Respuesta | Errores |
|---------------|--------|-----------|---------|
| `GET /podcasts/lists?episodeId=` | — | `200 {lists: PodcastListSummary[]}` ordenadas por nombre; con `episodeId` cada una trae `containsEpisode` | 400 |
| `POST /podcasts/lists` | `{name, description?}` | `201 {list}` | 400 `VALIDATION_ERROR`/`LISTS_LIMIT_REACHED`, 409 `LIST_NAME_TAKEN` |
| `GET /podcasts/lists/{listId}` | — | `200 {list: PodcastList}` | 404 `LIST_NOT_FOUND` |
| `PATCH /podcasts/lists/{listId}` | `{name?, description?}` (al menos uno) | `200 {list}` | 400 `VALIDATION_ERROR`, 404 `LIST_NOT_FOUND`, 409 `LIST_NAME_TAKEN` |
| `DELETE /podcasts/lists/{listId}` | — | `200 {ok:true}` | 404 |
| `POST /podcasts/lists/{listId}/items` | `{episodeId}` | `201 {list}` si se añade; `200 {list}` si ya estaba | 404 `LIST_NOT_FOUND`/`EPISODE_NOT_FOUND`, 400 `LIST_ITEMS_LIMIT_REACHED` |
| `DELETE /podcasts/lists/{listId}/items/{episodeId}` | — | `200 {list}` (idempotente) | 404 `LIST_NOT_FOUND` |
| `PUT /podcasts/lists/{listId}/order` | `{baseRevision, episodeIds[]}` (permutación exacta) | `200 {list}` | 409 `LIST_CONFLICT`, 400 `LIST_MISMATCH` |
| `POST /podcasts/lists/{listId}/play` | — | `200 {queue: PodcastQueue}` | 400 `LIST_EMPTY`/`QUEUE_LIMIT_REACHED`, 404 `LIST_NOT_FOUND` |

### Esquemas

```text
PodcastListSummary {id:int, name:string, description:string|null, revision:int,
                    episodeCount:int, createdAt:int, updatedAt:int, containsEpisode?:bool}
PodcastList        = PodcastListSummary + {items: PodcastEpisode[]}
```

`PodcastEpisode` y `PodcastQueue` son los existentes (`PodcastDtos.kt`).

### Cómo llegan los errores al dominio

El servidor responde **400** (no 422) a los límites, `LIST_MISMATCH`, `LIST_EMPTY` y `VALIDATION_ERROR`, sin detalle por campo. El mapeo general de `mapHttpError` convierte un 400 en `DomainError.Unknown` y pierde el código (y `StatsRepoTest` depende de ello), así que las llamadas de listas usan `safeCodedCall`, que conserva el código como `DomainError.Rejected(code, message)`. 409 sigue siendo `Conflict` y 404 `NotFound`. La UI resuelve el mensaje por código en `toListMessage()` y nunca vuelca `message`.

### Mapeo de errores a la UI (español, sin volcar `message`)

| Código | Mensaje | Acción |
|--------|---------|--------|
| `LIST_NAME_TAKEN` | «Ya tienes una lista con ese nombre» | error junto al campo |
| `VALIDATION_ERROR` | detalle por campo | error junto al campo |
| `LISTS_LIMIT_REACHED` | «Has llegado al máximo de listas» | aviso |
| `LIST_ITEMS_LIMIT_REACHED` | «Esta lista está llena» | aviso |
| `LIST_CONFLICT` | «La lista cambió en otro dispositivo; se ha recargado» | recarga |
| `LIST_EMPTY` | «La lista no tiene episodios» | aviso, cola intacta |
| `LIST_NOT_FOUND` | «Esa lista ya no existe» | sale del detalle y recarga el índice |
| 401/403 | credenciales | reintento abre la edición del servidor (constitución IV) |
| red | «Sin conexión» | reintento |

## Actividad de programas (Descubrir)

`GET /podcasts/search` y `GET /podcasts/top` devuelven `items: PodcastSearchResult[]`:

```text
PodcastSearchResult {title, author?, feedUrl, imageUrl?, categories[], description?,
                     latestEpisodeAt: int(ms)|null, episodeCount: int|null,
                     estimatedFrequency: "daily"|"several-per-week"|"weekly"|"biweekly"|
                                         "monthly"|"quarterly"|"sporadic"|null}
```

- Los tres campos pueden ser `null` o faltar (servidor antiguo): la app los omite sin error.
- `estimatedFrequency` necesita ≥ 2 fechas de episodios; en resultados de Podcast Index puede ser `null`.
- Sin pedidos adicionales por elemento.

## Ejemplos para los tests de serialización (principio III)

```json
{"lists":[{"id":3,"name":"Para el coche","description":null,"revision":4,"episodeCount":2,"createdAt":1760000000000,"updatedAt":1760500000000}]}
```

```json
{"items":[{"title":"Programa","feedUrl":"https://example.org/feed.xml","categories":["Noticias"],"latestEpisodeAt":1760000000000,"episodeCount":120,"estimatedFrequency":"weekly"}]}
```
