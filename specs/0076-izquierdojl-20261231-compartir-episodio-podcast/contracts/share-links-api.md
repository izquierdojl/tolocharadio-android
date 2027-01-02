# Contrato del servidor: enlaces compartidos

Entrada para el plan. Autenticado con el Bearer habitual.

## Disponibilidad

`GET /api/v1/config` → `features.podcastSharing`. Campo ausente = `false`.

## Endpoints

- `POST /api/v1/podcasts/shares`
  - Cuerpo: `{ "episodeId": 42 }` o `{ "podcastId": 7 }` (exactamente uno), con `expiresInDays` opcional (entero de 1 a 365).
  - `201`: `{ "share": Share, "token": "...", "path": "/compartido/<token>" }`
- `GET /api/v1/podcasts/shares` → `{ "items": [Share] }` (solo vigentes, más reciente primero)
- `DELETE /api/v1/podcasts/shares/{id}` → `{ "ok": true }`

`Share`: `id`, `kind` (`episode` | `podcast`), `podcastId`, `podcastTitle`, `episodeId`, `episodeTitle`, `createdAt`, `expiresAt` (fechas en milisegundos desde 1970).

## URL compartida

URL del servidor configurada en la app + `path`; para empezar en un momento, `?t=<segundos enteros>`. El `token` solo se devuelve al crear. Cada creación genera un enlace nuevo.

## Errores

`{ "error": { "code", "message", "status" } }`; se muestra `message`, salvo en 401 y 422, que usan el texto de la app.

| Estado | Código |
|---|---|
| 401 | renovar sesión como en el resto de la app |
| 403 | `SHARING_DISABLED`, `PODCASTS_DISABLED` |
| 404 | `EPISODE_NOT_FOUND`, `PODCAST_NOT_FOUND`, `SHARE_NOT_FOUND` |
| 409 | `SHARE_LIMIT_REACHED` (máximo 100 enlaces activos) |
| 422 | `VALIDATION_ERROR` |
