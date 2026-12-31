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
