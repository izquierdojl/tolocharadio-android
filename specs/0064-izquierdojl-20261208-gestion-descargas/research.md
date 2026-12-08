# Research: Apartado de gestión de descargas

## D1. Destino de los archivos descargados

- **Decisión**: las descargas nuevas usan `setDestinationInExternalFilesDir(context, Environment.DIRECTORY_PODCASTS, "<serverId>-<episodeId>")`. Las antiguas no se mueven.
- **Motivo**: hoy `DownloadsRepo.download` no fija destino, así que el archivo va a la caché compartida de descargas, que el sistema puede borrar para liberar espacio ([DownloadManager.Request](https://developer.android.com/reference/android/app/DownloadManager.Request)). El directorio propio de la app no pide permisos en ningún nivel desde minSdk 26 y se borra al desinstalar.
- **Alternativas**: Descargas públicas (exige `WRITE_EXTERNAL_STORAGE` en API 26–28 y expone nombres internos); mantener la caché (no garantiza SC-005).
- **Resultado de T010 (2026-12-08, emulador API 37): la decisión NO sirve.** Se forzó `DownloadIdleService` con archivos completados:

  | Destino | Sin adelantar la fecha | 9 días después |
  |---|---|---|
  | Caché por defecto (código publicado) | se conserva | **borrado** |
  | Carpeta de la app (decisión de D1) | se conserva | **borrado** |
  | Descargas públicas | se conserva | se conserva |
  | Carpeta de la app, renombrado y retirado del gestor | se conserva | se conserva |

- **Elegido (2026-12-08)**: mover el archivo al terminar y retirar la transferencia del gestor (D10). Se descartan las Descargas públicas: exigen permiso en API 26–28, exponen los archivos y sobreviven a la desinstalación.

## D2. Identidad de la descarga

- **Decisión**: clave primaria `(serverId, episodeId)`; Room 8 → 9.
- **Motivo**: hoy la clave es solo `episodeId` y la tabla no se limpia al cambiar de servidor (`ServerRepository.switchTo`), así que `localUriFor` puede devolver el archivo de otro servidor (FR-012).
- **Atribución de las filas antiguas**: la propia migración toma el servidor activo de `saved_servers` (si no hay, el predeterminado; si no, cadena vacía).
- **Alternativas**: borrar la tabla al cambiar de servidor (pierde descargas, contradice FR-013).

## D3. Datos para mostrar sin conexión

- **Decisión**: guardar en la fila título, programa, imagen, duración y tamaño.
- **Origen**: el episodio que se descarga; el nombre del programa con `EpisodesRepo.detail(podcastId)`, a mejor esfuerzo (si falla, la descarga sigue).
- **Filas antiguas**: título desde `DownloadManager.COLUMN_TITLE` (ya se fijaba con `setTitle`) y tamaño desde `COLUMN_TOTAL_SIZE_BYTES`. El programa queda sin informar: la API no ofrece consultar un episodio por id.
- **Alternativas**: tabla aparte de episodios (un solo consumidor; YAGNI).

## D4. Vista del resto de la app

- **Decisión**: `records` y `progress` siguen indexados por `episodeId`, filtrados al servidor activo, derivados de los `Flow` de Room (descargas + servidores). Se añade la lista completa para el apartado.
- **Motivo**: las filas y fichas actuales no cambian y se actualizan solas al cambiar de servidor.

## D5. Reconciliación con el sistema

- **Decisión**: una sola consulta `setFilterById(ids…)` en `Dispatchers.IO` al abrir el apartado y en `refresh()`. Una fila en curso o completada que el sistema ya no conoce, o cuyo archivo no se puede abrir, pasa a fallida. Si la consulta devuelve `null`, no se cambia nada.
- **Motivo**: FR-011 y SC-004. Hoy una fila en curso desaparecida del sistema se queda así para siempre.

## D6. Borrar lo que está sonando

- **Decisión**: si el episodio está cargado desde el archivo local, sonando o en pausa (`State.Active.local`), llamar a `EpisodeSessionCoordinator.interrupt()` antes de borrar.
- **Motivo**: guarda la posición y deja el episodio en pausa; al reanudar se reproduce en línea.
- **Alternativa**: `dismiss()` libera además el episodio actual en el servidor, más de lo pedido.

## D7. Reintento

- **Decisión**: reutilizar `download()`; tras obtener la URL firmada, retirar la transferencia anterior antes de encolar la nueva.
- **Motivo**: si la emisión falla (sin red, episodio retirado), la entrada se conserva. Hoy la transferencia fallida queda huérfana.

## D8. Ubicación en la navegación

- **Decisión**: ruta `downloads`, fuera de `PODCAST_ROUTES`, con acceso desde el cajón y desde Configuración.
- **Motivo**: así no se expulsa de la pantalla cuando, sin conexión, las capacidades de podcast no se pueden leer. La barra de Podcasts ya tiene cinco destinos.

## D9. Reproducción local sin posición conocida

- **Decisión**: en `EpisodeSessionCoordinator.startFromList`, si la fuente es local, `loadProgress` devuelve `ApiResult.Err` y el episodio no trae progreso, la sesión no envía ningún informe (periódico, pausa, salto, segundo plano ni final). `Ok(null)` (sin progreso en el servidor) informa como siempre.
- **Motivo**: FR-015. La sesión empieza en 0 y, al volver la red, esa posición pisaría la guardada. Deducido del código; no reproducido en dispositivo.
- **Alternativas**: guardar el progreso en el dispositivo (amplía el alcance y exige resolver conflictos entre dispositivos); enviar solo al terminar (más reglas para poco valor).
- **Consecuencia**: lo escuchado en esa sesión no se guarda. La regla dura hasta cargar otro episodio o restaurar el del servidor.

## D10. Poner a salvo el archivo completado

- **Decisión**: la transferencia escribe en `Podcasts/` de la app; al terminar, el archivo se renombra a `Podcasts/kept/<serverId>-<episodeId>`, la fila guarda `file://…` con `downloadManagerId = -1` y se retira la transferencia. Lo dispara un receptor de `DOWNLOAD_COMPLETE`, y como respaldo `refresh()`, que se llama también al arrancar la app.
- **Descargas anteriores**: `refresh()` copia desde el gestor las que aún existan. Si la copia falla, la fila sigue apuntando al gestor y se reintenta más tarde.
- **Seguridad ante cortes**: la copia se escribe en `.part` y se renombra, así que un archivo en `kept/` siempre está completo.
- **Copia de seguridad**: `Podcasts/` se excluye del respaldo automático para no agotar su cuota.

**Verificado (T043, emulador API 37)**: con el proceso muerto, `DOWNLOAD_COMPLETE` arrancó la app para el receptor, el archivo pasó a `kept/` con `downloadManagerId = -1` y sobrevivió a `DownloadIdleService` con la fecha adelantada 9 días. No se ha probado en un dispositivo físico ni en API 26–28.
