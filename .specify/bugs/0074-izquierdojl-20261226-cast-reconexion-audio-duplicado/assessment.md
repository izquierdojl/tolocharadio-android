# Bug Assessment: Cast se «desconecta» tras unos minutos y el audio suena a la vez en el móvil y en el Chromecast

- **Slug**: 0074-izquierdojl-20261226-cast-reconexion-audio-duplicado
- **Created**: 2026-12-26
- **Source**: pasted text
- **Verdict**: valid
- **Severity**: high

## Report (verbatim or summarized)

> En la última actualización corregimos problemas para enviar audio a Chromecast con un dispositivo «dormitorio». Funciona bien pero solo he descubierto un problema. Cuando el episodio o la emisora lleva un rato reproduciendo (unos minutos), se desconecta y continúa sonando tanto en el dispositivo como en Chromecast, lo que ocasiona un problema. Me gustaría que no sucediera o ponerle remedio, incluso que si hay varios episodios en cola siga reproduciendo en Chromecast sin mi atención.

Contexto: viene tras el bug 0073 (`cast-no-transfiere-reproduccion`, PR #72), que introdujo la transferencia al conectar.

## Symptom

Tras unos minutos de reproducción en Cast (radio o episodio), la app deja de considerar la sesión «conectada» y arranca el motor local, mientras el receptor sigue reproduciendo: audio duplicado. Esperado: mientras el receptor siga reproduciendo, la app debe seguir en modo Cast (también al pasar al siguiente episodio de la cola) sin arrancar audio local.

## Reproduction

1. Conectar al Chromecast «dormitorio» y reproducir un episodio (o una emisora) en Cast.
2. Dejar reproducir varios minutos, idealmente con la pantalla apagada/móvil en reposo o con una pequeña pérdida de Wi-Fi.
3. Observar que el móvil empieza a sonar a la vez que el receptor.

[NEEDS CLARIFICATION: ¿la pantalla estaba apagada? ¿el Wi-Fi del móvil y el Chromecast es la misma banda/red? ¿pasa en radio y en episodio por igual? ¿aparece el aviso «Se perdió la conexión con …»?] Sin logcat no se puede distinguir entre suspensión recuperable (`onSessionSuspended`) y fin real de sesión (`onSessionEnded`).

## Suspected Code Paths

- `cast/CastPlayerManager.kt:120` — `isCastConnected` es `true` **solo** en `CONNECTED`. Durante `RECONNECTING` (`onSessionSuspended` y `onSessionResuming`, líneas ~203-218 y ~236) se considera «no Cast», aunque el receptor sigue reproduciendo por su cuenta. Es la raíz del problema.
- `domain/podcasts/EpisodePlaybackController.kt:244-251` — el colector de `connectionState` ejecuta `resumeLocally(current)` en cuanto `!cast.isCastConnected && current.casting`. Una simple suspensión transitoria (`RECONNECTING`) lanza `loadLocally` + `playWhenReady = current.playing` → audio local con el receptor sonando. Al volver a `CONNECTED`, `handOffToCast` lo devuelve (si `isRemoteMedia`), pero entretanto hay doble audio; si la sesión termina de verdad el móvil se queda sonando.
- `feature/player/PlaybackRecoveryManager.kt:91,137,228,276,394,586,686` — la recuperación de radio usa `isCastConnected`; en `RECONNECTING` puede considerar que no hay Cast y reintentar/arrancar en local (también `RadioPlaybackService.kt:329,350`, que devuelve la sesión al player local).
- `cast/CastPlayerManager.kt:onSessionEnded` (~línea 170) — un fin no intencionado (`userInitiated=false`) no reanuda local (`DO_NOT_RESUME_LOCAL`), correcto para evitar duplicados, pero deja la app sin control y sin reintento automático de sesión (solo aviso «SessionLost»).
- `domain/podcasts/EpisodePlaybackController.kt:192` y `onPlayerIdle()` — **la cola no avanza en Cast**. El avance (`EpisodeSessionCoordinator.kt:521`) espera `STATE_ENDED`, pero `RemoteCastPlayer` de Media3 1.11.1 nunca lo emite: al acabar pasa a `STATE_IDLE` (`fetchPlaybackState`), y `onPlayerIdle()` lo ignora si hay Cast.
- `cast/CastOptionsProvider.kt` — sin `setResumeSavedSession`/`setStopReceiverApplicationWhenEndingSession` explícitos; opciones por defecto del SDK.
- La app no retiene `WakeLock` ni `WifiLock` mientras emite: el de ExoPlayer se suelta al parar el motor local en la transferencia.

## Evidencia del dispositivo (2026-12-25, `dumpsys batterystats --history`)

Xiaomi M2101K7AG, Android 17, app 1.38.2. El logcat ya no cubre ese día.

| Hecho | Caso 1 | Caso 2 |
|---|---|---|
| El motor local se detiene (inicio aproximado de la emisión) | 09:48:59 | ~10:02:46 |
| Última pantalla apagada | 09:58:47 | 10:03:11 |
| Último wakelock Cast de la app | 09:58:56 | 10:05:00 |
| CPU dormida antes del fallo | 28 s seguidos (09:59:00-09:59:28) | 327 s en total, el último tramo de 37 s |
| El móvil despierta | 09:59:32 | 10:10:45,83 |
| Arranca el motor local | 09:59:33,9 (audio) | 10:10:45,93 (wakelock de ExoPlayer) |

- El Wi-Fi no se desasoció en ninguno de los dos casos.
- El intervalo del caso 1 (~10,5 min) coincide con el «10 minutos o así» del reporte; el del caso 2 fue de ~8 min. No es un temporizador fijo.
- Descartado: el límite de 10 min de `MediaSessionService` (`DEFAULT_FOREGROUND_SERVICE_TIMEOUT_MS`). No consta salida de primer plano (`-fg`) antes de ninguno de los dos arranques.

## Root Cause Hypothesis

1. **Disparador**: con la pantalla apagada y sin bloqueos retenidos, la CPU se duerme y se interrumpe el tráfico con el receptor. Al despertar, el SDK da la conexión por perdida y suspende la sesión. Confianza: media-alta (la secuencia se repite en los dos casos; el callback y su código no se ven sin logcat).
2. **Defecto**: `RECONNECTING` se trata como «sin Cast» y `resumeLocally` arranca el móvil mientras el receptor sigue sonando. Confianza: alta para episodios. También se ejecuta en una pérdida real (`DISCONNECTED` no intencionado), contra la política del bug 0031. En radio no se ha confirmado qué ruta arranca el motor local.
3. **Cola**: defecto independiente; no avanza en Cast aunque no haya cortes. Confianza: alta por código, sin prueba en dispositivo.

## Cómo lo hacen otras apps (código fuente, 2026-12-23)

- **Pocket Casts** (`ef481ee`): en `onSessionSuspended` solo registra y actualiza un indicador de UI; no toca el player. Al reanudar crea otro `CastPlayer` y se sincroniza con lo que suena en el receptor (UUID del episodio en `customData`). Si la sesión termina, carga el episodio en local **sin reproducir**. El final lo detecta con `IDLE_REASON_FINISHED`, y la app carga el siguiente.
- **AntennaPod** (`e696b5c`): delega en el `CastPlayer.Builder` de Media3, que cambia a local también en la suspensión con la transferencia por defecto; no sirve de modelo para este fallo. Sí resuelve la cola: consulta `IDLE_REASON_FINISHED` en el SDK porque Media3 no emite `ENDED`, y mantiene el servicio iniciado mientras emite.
- En ninguna se ha encontrado un `WakeLock`/`WifiLock` específico para Cast: Pocket Casts tolera el corte en vez de evitarlo.

## Proposed Remediation

**Preferido**:

1. **No arrancar el móvil al suspenderse** (modelo Pocket Casts): distinguir sesión retenida (`CONNECTED` o `RECONNECTING`) de sin sesión. En `RECONNECTING`: motor local parado, última posición conservada y «Reconectando…». Revisar los usos de `isCastConnected` uno a uno, incluidos los de radio.
2. **Al reanudar**, volver a escuchar el `CastPlayer` y sincronizar episodio, posición y pausa desde el receptor, sin recargar si es el mismo medio.
3. **Pérdida real**: episodio cargado en local en pausa, con el aviso actual. Reanudar sonando solo si el usuario desconectó (política 0031/0032).
4. **Cola**: con Cast conectado, tratar `STATE_IDLE` + `IDLE_REASON_FINISHED` como final de episodio. Al reanudar tras una suspensión, comprobar también si terminó entretanto.
5. **Evitar el corte**: `WakeLock` parcial y `WifiLock` solo mientras el receptor reproduce, soltados al pausar, terminar o perder la sesión. Va más allá de las apps de referencia, pero sin él la app dormida no puede enviar el siguiente episodio. Coste de batería similar al de la reproducción local.

**Alternativas**:
- Pausar el motor local siempre que exista una sesión Cast (`connected || reconnecting`) y reintentar: más simple, pero deja al usuario sin sonido si la sesión realmente cae.
- Cola nativa en el receptor: avanza aunque el móvil duerma, sin bloqueos. Más compleja: las URL firmadas caducan y hay que reconciliar progreso y cola al reconectar.

**Files likely to change**:
- `app/src/main/java/com/izquierdojl/tolocharadio/cast/CastPlayerManager.kt`
- `app/src/main/java/com/izquierdojl/tolocharadio/domain/podcasts/EpisodePlaybackController.kt`
- `app/src/main/java/com/izquierdojl/tolocharadio/feature/player/PlaybackRecoveryManager.kt`
- `app/src/main/java/com/izquierdojl/tolocharadio/feature/player/RadioPlaybackService.kt`
- (opcional) nuevo `cast/CastWifiLock.kt` + `AndroidManifest.xml`
- Tests en `app/src/test/.../cast/` y `.../domain/podcasts/`

**Tests to add or update** (Red-Green, JUnit + MockK + Turbine):
- `EpisodePlaybackController`: con `connectionState` CONNECTED → RECONNECTING no llama a `resumeLocally`; CONNECTED → RECONNECTING → CONNECTED no recarga local; CONNECTED → DISCONNECTED sí.
- `CastPlayerManager`: `isCastSessionActive` por cada estado; `onSessionSuspended` no libera el `CastPlayer`.
- `PlaybackRecoveryManager`: en `RECONNECTING` no arranca recuperación local.
- Cola: `STATE_IDLE` + `FINISHED` en Cast con siguiente episodio → `connectToEpisode`; con `CANCELED`/`INTERRUPTED`/`ERROR` no avanza.
- Bloqueos: se adquieren al reproducir en Cast y se sueltan al pausar, terminar o perder la sesión.
- Política de reconexión (si se añade) con tiempo virtual.

## Risks & Considerations

- Si se suprime el audio local en `RECONNECTING` y la sesión nunca vuelve, el usuario queda sin audio: se necesita un límite de gracia y salida clara a `DISCONNECTED` (aviso existente).
- `WifiLock` consume batería: acotarlo a reproducción Cast activa.
- Cambiar el significado de `isCastConnected` rompería la semántica del bug 0073/0031; mejor introducir una propiedad nueva y revisar uno a uno los ~25 usos.
- Sin PII en logs: registrar solo razón/código de suspensión (`onSessionSuspended(reason)`).
- Verificar con dispositivo real (Chromecast «dormitorio»), no solo tests unitarios.

## Open Questions

- [NEEDS CLARIFICATION: código de `onSessionSuspended`. Hoy no se registra; añadir el log en el fix.]
- [RESUELTO 2026-12-26] Pantalla apagada: confirmado por el usuario y por el historial del dispositivo.
- Cola: se propone que la dirija la app (puntos 4 y 5); la cola nativa queda como alternativa.
