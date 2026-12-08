# Data Model

## EpisodeDownloadEntity (tabla `episode_downloads`, Room v9)

| Campo | Tipo | Restricción |
|-------|------|-------------|
| `serverId` | String | PK; no nulo; `""` solo en filas antiguas sin servidor |
| `episodeId` | Long | PK; no nulo |
| `downloadManagerId` | Long | no nulo; `-1` cuando el archivo ya está en `kept/` y no hay transferencia |
| `status` | DownloadStatus | no nulo; `RUNNING`, `COMPLETE`, `FAILED` |
| `localUri` | String? | solo con `COMPLETE` |
| `updatedAt` | Long | no nulo; ms; cambia al encolar y al terminar o fallar la transferencia, no al completar datos antiguos |
| `podcastId` | Long? | nulo en filas antiguas |
| `title` | String? | nulo hasta recuperarlo en filas antiguas |
| `podcastTitle` | String? | nulo si no se pudo obtener |
| `imageUrl` | String? | opcional |
| `durationSec` | Long? | opcional |
| `sizeBytes` | Long? | nulo si se desconoce; nunca negativo |

`DownloadRecord` refleja los mismos campos.

## Migración 8 → 9

Crear la tabla nueva, copiar las filas con `serverId` = servidor activo → predeterminado → `""`, borrar la anterior y renombrar. Los campos nuevos quedan nulos. No se pierde ninguna fila.

## DownloadItem (dominio, no persistido)

| Campo | Derivación |
|-------|------------|
| `record` | fila |
| `title` | `record.title` o «Episodio descargado» |
| `serverName` | alias del servidor; «Servidor eliminado» si no existe |
| `onActiveServer` | `record.serverId` = id del activo |
| `progress` | progreso efímero, si está en curso |

**DownloadLibrary**: `items` ordenados por `updatedAt` descendente y `totalBytes` = suma de `sizeBytes` de las filas `COMPLETE`.

## Transiciones

```text
(nueva) ──► RUNNING ──► COMPLETE
               │            │ archivo perdido
               ▼            ▼
             FAILED ◄───────┘
FAILED ──reintentar──► RUNNING
cualquiera ──eliminar / retención*──► (borrada)
* la retención solo afecta a COMPLETE
```

## Acciones permitidas

| Estado | Servidor activo | Otro servidor |
|--------|-----------------|---------------|
| `RUNNING` | eliminar | eliminar |
| `COMPLETE` | reproducir, eliminar | eliminar |
| `FAILED` | reintentar, eliminar | eliminar |
