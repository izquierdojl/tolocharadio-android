# Contrato consumido (servidor >= 0.45.0, `/api/v1`)

Fuente de verdad: `apps/api/src/openapi.ts` del repo `tolocharadio`.

| Método y ruta | Entrada | Respuesta | Uso en Android |
|---|---|---|---|
| `GET /podcasts/queue` | — | `{queue:{revision,updatedAt,limit,current,items}}` | vista e insignia |
| `GET /podcasts/queue/current` | — | `{revision,current}` | restaurar y sincronizar; 404 = no soportado |
| `PUT /podcasts/queue/current` | `{episodeId, previous?}` | `{queue}` · 404 `EPISODE_NOT_FOUND` · 422 | al iniciar o reanudar |
| `DELETE /podcasts/queue/current?episodeId=N` | query obligatoria | `{queue}` | cierre explícito |
| `DELETE /podcasts/queue/{id}` | — | `{queue}` (también quita el actual) | quitar y fin de episodio |
| `DELETE /podcasts/queue` | — (ya sin `keepEpisodeId`) | `{queue}` | vaciar «a continuación» |
| `PUT /podcasts/queue/order` | `{baseRevision,episodeIds}` solo `items` | `{queue}` · 409 | arrastre |
| `POST /podcasts/queue` | `{episodeId,position}` | `{queue}`; sin cambios si es el actual | encolar |
| `PUT\|POST /podcasts/episodes/{id}/progress` | `{sessionId,sequence,positionSec,listenedMs,…}` | `{progress:{…,updatedAt}}`; `completed:true` retira de `current` e `items` | progreso |

`current` es un `PodcastEpisode` con `progress` (incluido `updatedAt`) o `null`;
nunca aparece en `items`.

# Contrato de UI (vista de cola)

| Estado | Pantalla |
|---|---|
| sin `current` ni `items` | «Cola vacía» |
| `current` sin `items` | cabecera + «No hay más episodios en cola» |
| `current` + `items` | «En reproducción» (reproducir/pausar, quitar, sin asa) y «A continuación» numerada desde 1, con «Vaciar cola» |
| sin `current`, con `items` (servidor antiguo o nada en reproducción) | solo «A continuación» |

Aviso al encolar el actual: «Ya está en reproducción».
