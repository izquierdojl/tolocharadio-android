# Bug Fix: Transferir a Chromecast la reproducción en curso

- **Slug**: 0073-izquierdojl-20261225-cast-no-transfiere-reproduccion
- **Fixed**: 2026-12-25
- **Assessment**: ./assessment.md
- **Status**: applied

## Summary

Al conectar a un Chromecast, la emisora o el episodio que sonaba en el móvil se envía ahora al
receptor y el audio local se detiene. Además, el gestor de Cast deja de inutilizarse al destruirse la
Activity y un envío que no arranca se muestra como error en vez de quedar en silencio.

## Changes

| File | Change | Notes |
|------|--------|-------|
| `cast/CastHandoffPolicy.kt` | added | Decide cuándo se transfiere la radio (sesión nueva / reanudada). |
| `cast/CastHandoffController.kt` | added | Ámbito de aplicación: precheck, parada local y envío de la radio. |
| `cast/CastPlayerManager.kt` | modified | Crea el `CastPlayer` antes de publicar `CONNECTED`; emite `handoffs`; «Cargando…» con límite de 30 s; `playWhenReady` antes del item; avisos en envíos descartados; se elimina `release()`. |
| `domain/podcasts/EpisodePlaybackController.kt` | modified | Transfiere el episodio con posición y pausa. |
| `domain/podcasts/EpisodePlaybackUseCases.kt` | modified | Emitiendo se omite la descarga local y se pide la URL firmada. |
| `feature/player/PlayerViewModel.kt` | modified | `onCleared()` ya no libera Cast; parar/cancelar descarta el envío pendiente. |
| `feature/player/RadioPlaybackService.kt` | modified | Arranca el controlador y suelta su `MediaSession` al destruirse. |
| `di/PlayerModule.kt` | modified | Inyecta el ámbito de aplicación. |

Rutas relativas a `app/src/main/java/com/izquierdojl/tolocharadio/`.

## Tests Added or Updated

- `EpisodePlaybackControllerTest` — conectar a mitad de episodio (posición), en pausa, con descarga,
  sin URL firmada y con el episodio ya en el receptor. El primero se ejecutó **en rojo** antes del fix.
- `CastHandoffControllerTest` — envío único con parada local previa, emisora no reproducible, precheck
  sin respuesta y parada durante el precheck.
- `CastHandoffPolicyTest` — qué estados se transfieren y cuándo no se recarga el receptor.
- `ResolveEpisodePlaybackUseCaseTest` — emitiendo no se devuelve `content://`.
- `PlayerViewModelTest` — parar descarta el envío pendiente.

## Local Verification

- `./gradlew testDebugUnitTest detekt ktlintCheck lintDebug assembleDebug` → correcto; 1218 tests, 0 fallos.
- Receptor real («Dormitorio principal»), con `LOAD` CASTV2 directos desde el PC: `autoplay=false` lo
  deja en `PAUSED` a 0 s; `autoplay=true` suena.
- Emulador (API 37): la app arranca, `RadioPlaybackService` se crea y no hay fallos en logcat (sin receptor Cast).
- La validación de extremo a extremo en móvil y receptor reales se hizo después: ver `test.md`.

## Deviations from Assessment

- **Nuevo**: `CONNECTED` se publicaba antes de crear el `CastPlayer`; un envío inmediato se descartaba.
- **Nuevo**: `RemoteCastPlayer` (Media3 1.11.1) devuelve siempre `null` en `getPlayerError()` y no emite
  `onPlayerError`, por lo que el aviso del bug 0028 no podía dispararse. Se cubre con el límite de 30 s.
- **Nuevo**: los episodios descargados enviaban al receptor un `content://` ilegible. Amplía el alcance a
  `EpisodePlaybackUseCases.kt`.
- `release()` se elimina en vez de dejar de llamarse, porque quedaba sin uso. No hay test específico de
  `onCleared()`: el método ya no existe.
- `CastPlayerManager` sigue sin tests propios (depende del SDK de Cast); la lógica de decisión está
  en `CastHandoffPolicy`.

## Follow-ups

- Comprobar el APK de release antes de publicar.
- Un episodio emitido no tiene el límite de 30 s: si su carga falla, el fallo sigue siendo mudo.
- Al suspenderse la sesión, el episodio se reanuda en local aunque el receptor pueda seguir sonando
  (comportamiento previo, no modificado).
