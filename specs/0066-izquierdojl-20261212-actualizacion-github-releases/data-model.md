# Data Model: Actualización desde GitHub Releases (0066)

Modelo de datos de la feature. Sin Room: la configuración vive en DataStore
(`InstancePrefs`) y el APK descargado es un fichero temporal en caché.

## Entidades

### VersionRelease (dominio, inmutable)

La release estable candidata a actualizar, tal como la publica GitHub.

| Campo | Tipo | Reglas |
|-------|------|--------|
| `tag` | String | `tag_name` de la respuesta, p. ej. `"v1.31.0"`; sin normalizar no es válido |
| `version` | String | Tripleta normalizada `X.Y.Z` derivada de `tag` (D3); `null` si el tag no parsea → respuesta descartada |
| `apkUrl` | String | `browser_download_url` del asset de nombre estable `tolocharadio.apk`; vacía/ausente → descartada |
| `sizeBytes` | Long | `size` del asset; `0` si ausente (el progreso usa el `Content-Length` real de la descarga) |
| `digestSha256` | String? | `digest` del asset sin el prefijo `sha256:`, en minúsculas; `null` si falta → descarga no instalable (FR-006) |

Construcción tolerante desde el DTO de red: cualquier campo mal formado
produce `null` (sin release), nunca una excepción hacia la UI.

### UpdatePreferences (persistida en DataStore vía `InstancePrefs`)

| Campo | Tipo | Defecto | Reglas |
|-------|------|---------|--------|
| `autoCheck` | Boolean | `true` | Clave `update_auto_check`; interruptor en Ajustes (FR-009) |
| `lastCheckMs` | Long | `0` (nunca) | Clave `update_last_check_ms`; solo se escribe tras recibir respuesta de la comprobación **automática** (bug 0069: la manual no lo toca). Un negativo se lee como `0`; un futuro se interpreta como «aún no toca» |
| `dismissedTag` | String? | `null` | Clave `update_dismissed_version`; etiqueta exacta (`vX.Y.Z`) con «No avisar de esta versión»; solo suprime esa versión |

Lectura tolerante (patrón de `InstancePrefs`): valor ausente o inválido →
defecto, sin romper el arranque.

### UpdateDownload (efímero, no persistido)

| Campo | Tipo | Reglas |
|-------|------|--------|
| `file` | File | `cacheDir/actualizacion/update.apk`; se borra al cancelar, al fallar y tras abrir el instalador |
| `bytesDownloaded` | Long | Acumulado del stream durante la descarga |
| `totalBytes` | Long | `sizeBytes` de la release o `Content-Length`; `-1` si desconocido |
| `sha256Hex` | String | Resumen calculado sobre el mismo stream que escribe el fichero (D1) |

### InstalledVersion (existente, reutilizada)

Ya existe como `AppBuildInfo.versionName` (`di/AppInfoModule.kt`), inyectada
en el controlador. La comparación normaliza también esta cadena (admite
`"1.0"` de builds locales). No se persiste nada nuevo.

## Estado de UI (`UpdateUiState`, sellado)

El controlador singleton expone un único `StateFlow<UpdateUiState>`:

| Estado | Significado | Consumido por |
|--------|-------------|---------------|
| `Idle` | Sin comprobar en esta sesión | — |
| `CheckingManual` | Comprobación manual en curso | «Acerca de» (botón con carga) |
| `UpToDate` | Sin versión más nueva (solo tras comprobar manual) | «Acerca de» |
| `Available(release)` | Hay versión nueva no descartada | Banner del shell si no aplica diferido (FR-004) + «Acerca de» |
| `Downloading(bytes, total)` | Descarga en curso | Diálogo de progreso (cancelable) |
| `Verifying` | Calculando/comparando la huella al terminar el stream | Diálogo |
| `ReadyToInstall(release, file)` | Descarga verificada, instalador por abrir o permiso pendiente | Diálogo → instalador del sistema |
| `Error(messageRes)` | Fallo visible (solo manual o de descarga/instalación) | «Acerca de» / diálogo, en español |

La comprobación automática **no** produce `CheckingManual`, `UpToDate` ni
`Error` visibles: éxito sin novedad vuelve a `Idle` (o deja el `Available`
previo si lo hubiera), y cualquier fallo vuelve a `Idle` en silencio.

## Transiciones

```text
Idle ──checkAutomatic/si toca──▶ (sin estado visible) ──nueva──▶ Available
Idle ──checkManual──▶ CheckingManual ──nueva──▶ Available
                                     ──al día──▶ UpToDate
                                     ──fallo───▶ Error (sin release conocida) o
                                                  Available + manualError
Available ──«Ahora no»──▶ Idle (solo sesión; la release se conserva para Acerca de)
Available ──«No avisar…»─▶ Idle + persistir dismissedTag
Available ──«Actualizar»─▶ (¿permiso?) ──no──▶ pedir permiso ──volver──▶ Available (sin reanudar)
                          └─sí─▶ Downloading ──cancelar/fallo──▶ Available/Error + borrar parcial
                                        └─fin─▶ Verifying ──digest ✗──▶ Error + borrar
                                                      └─digest ✓─▶ ReadyToInstall ──▶ instalador (sistema)
```

Reglas de concurrencia: una sola operación en curso (guarda de reentrada);
«Actualizar» y «Comprobar ahora» son no-op si ya hay comprobación o descarga
en marcha. El banner visible exige además: no descartada para la sesión
(«Ahora no») ni persistida (`dismissedTag`), full-player/cast inactivos.

## Relaciones

- `UpdatePreferences` 1:1 con el dispositivo (no por servidor: la
  actualización es de la app, no de la instancia configurada).
- `VersionRelease` se compara contra `AppBuildInfo.versionName` (instalada);
  gana solo si `comparar(release.version, instalada) > 0`.
- `UpdateDownload.sha256Hex` se compara contra `VersionRelease.digestSha256`
  de la misma respuesta de la que salió `apkUrl`.
