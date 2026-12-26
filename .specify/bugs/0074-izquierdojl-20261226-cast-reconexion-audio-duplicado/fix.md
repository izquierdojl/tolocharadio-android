# Bug Fix: audio duplicado y cola parada al emitir en Chromecast

- **Slug**: 0074-izquierdojl-20261226-cast-reconexion-audio-duplicado
- **Fixed**: 2026-12-26
- **Assessment**: ./assessment.md
- **Status**: applied

## Summary

Una suspensión de la sesión Cast ya no arranca el móvil: el receptor sigue siendo el dueño de la reproducción hasta que la sesión termina. La cola avanza al acabar un episodio en el receptor, y la CPU se mantiene despierta mientras este suena.

## Changes

| File | Change | Notes |
|------|--------|-------|
| `cast/CastSessionPolicy.kt` | added | Reglas puras: sesión retenida, final natural, móvil despierto |
| `cast/CastWakeLock.kt` | added | `WakeLock` parcial; suelta 30 s después de dejar de sonar o en el acto al acabar la sesión |
| `cast/CastPlayerManager.kt` | modified | `isCastActive`, órdenes diferidas durante la suspensión, límite de 5 min, `endedByUser`, `hasRemoteFinished()`, log del código de suspensión |
| `cast/CastRelayHold.kt` | added | Retiene la notificación y el primer plano entre dos episodios, con límite de 60 s |
| `domain/podcasts/EpisodePlaybackController.kt` | modified | No vuelve al móvil por suspensión; pérdida real = pausa; final por `IDLE` + `FINISHED`; URL firmada renovada al volver |
| `feature/player/PlaybackRecoveryManager.kt`, `RadioPlaybackService.kt`, `PlayerViewModel.kt`, `cast/CastHandoffController.kt`, `domain/podcasts/EpisodePlaybackUseCases.kt` | modified | `isCastConnected` -> `isCastActive`; el ViewModel difiere play, pausa y parada |
| `feature/player/RadioPlaybackService.kt` | modified | No retira la notificación durante el relevo (segunda corrección, tras la prueba en dispositivo) |
| `core/ui/navigation/TolochaNavGraph.kt` | modified | Aviso de pérdida también con un episodio cargado |
| `AndroidManifest.xml` | modified | Permiso normal `WAKE_LOCK` |

## Tests Added or Updated

- `CastPlayerManagerTest` (nuevo, SDK simulado) - suspensión, vuelta, órdenes diferidas, límite, aviso único y `WakeLock`.
- `CastSessionPolicyTest` (nuevo) - reglas puras.
- `CastRelayHoldTest` (nuevo) - retención entre episodios, margen al soltar y límite.
- `EpisodePlaybackControllerTest` - suspensión, pérdida, parada voluntaria, reconexión, cola, episodio elegido en suspensión y URL vencida.
- `CastHandoffControllerTest`, `PlayerViewModelTest`, `PlaybackRecoveryManagerTest`, `ResolveEpisodePlaybackUseCaseTest` - simulaciones adaptadas a `isCastActive`.

## Local Verification

- `./gradlew assembleDebug testDebugUnitTest detekt ktlintCheck lintDebug` -> todo en verde; 1247 tests, 0 fallos
- Al reintroducir los defectos iniciales fallan 10 tests; con el arreglo pasan todos.
- Manual checks: los de `test.md`, hechos con la primera corrección (`e25ad23`). **El relevo sin perder el primer plano falta por probar en dispositivo**.

## Deviations from Assessment

- **Primer plano entre episodios**: defecto no previsto, visto en la prueba en dispositivo. El receptor queda sin medio unos 2 s, Media3 retiraba la notificación y Android no dejaba recuperar el primer plano con la app en segundo plano.
- **Sin `WifiLock`**: `WIFI_MODE_FULL_HIGH_PERF` se sustituye en Android actual por `LOW_LATENCY`, que no actúa con la pantalla apagada, y el historial del móvil no muestra caídas del Wi-Fi.
- **Sin texto «Reconectando…»**: durante la suspensión la UI sigue mostrando lo que suena en el receptor.
- **Saltos durante la suspensión**: se ignoran; play, pausa, parada y cambio de medio sí se envían al volver.
- **Radio**: no se ha encontrado una ruta que la arranque en el móvil por una suspensión. Queda protegida por `isCastActive`, pero la causa concreta en radio no está confirmada.
- **Fuera de la lista prevista**: `TolochaNavGraph.kt`, `PlayerViewModel.kt`, `CastHandoffController.kt` y `EpisodePlaybackUseCases.kt`.

## Follow-ups

- Prueba en dispositivo con `/speckit-bug-test`: pantalla apagada más de 15 min y cola de dos o más episodios, con `adb logcat -s CastPlayerManager`.
- Un error de carga de un episodio en el receptor (`IDLE_REASON_ERROR`) sigue sin avisar ni avanzar la cola (ya ocurría antes).
