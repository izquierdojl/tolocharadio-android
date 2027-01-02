# Data model

Sin persistencia ni cambios de DTO.

## ShareContent (dominio, efímero)

| Campo | Regla |
|---|---|
| `kind` | `EPISODE` o `PODCAST` |
| `subject` | título del episodio o del programa |
| `text` | según [contracts/share-content.md](./contracts/share-content.md) |

## ShareTarget (entrada de `LocalShare`)

- `Episode(episode: PodcastEpisode, podcast: PodcastSummary?)`
- `Podcast(podcast: PodcastSummary)`

## Flujo

pulsar → resolver programa (si falta) → componer → emitir una vez → abrir panel.
Una pulsación nueva cancela la anterior, para no abrir dos paneles.

---

# Entrega 2: enlaces compartidos

Sin persistencia. DTOs según [contracts/share-links-api.md](./contracts/share-links-api.md).

## SharedLink

| Campo | Regla |
|---|---|
| `id` | identificador para retirar |
| `kind` | `episode` o `podcast` |
| `podcastId`, `podcastTitle` | siempre |
| `episodeId`, `episodeTitle` | nulos en un podcast |
| `createdAt`, `expiresAt` | milisegundos desde 1970 |

## Estado del diálogo

`Oculto → Eligiendo(días = 30, posición opcional) → Creando → Creado(url, texto)`

- `Creando → Eligiendo(error)` si falla; si el error es de credenciales, ofrece «Revisar servidor».
- `Eligiendo` y `Creado` se pueden cerrar; `Creando` no.
- `días` ∈ {1, 7, 30, 90}.
- Confirmar fuera de `Eligiendo` no hace nada.

## Estado de «Enlaces compartidos»

`Cargando → Contenido(items) | Vacío | Error(mensaje, deCredenciales)`. Con `deCredenciales`, la acción abre la edición del servidor activo; si no, reintenta. Retirar: confirmar → borrar → recargar, también ante `SHARE_NOT_FOUND`.
