# Bug Assessment: Al conectar a Chromecast no se transfiere la reproducción en curso

- **Slug**: 0073-izquierdojl-20261225-cast-no-transfiere-reproduccion
- **Created**: 2026-12-25
- **Source**: texto del usuario
- **Verdict**: valid
- **Severity**: high

## Report (verbatim or summarized)

> No termina de funcionar bien la reproducción por Chromecast. Tengo un dispositivo conectado a la
> red "Xiaomi Smart Lock" llamado "Dormitorio" que parece que conecta pero no llega a reproducir.

Dispositivo identificado por mDNS: «Dormitorio principal», modelo `X04G`, firmware Cast
`1.56.285116` (reloj con pantalla de Xiaomi; se entiende *Smart Clock*).

## Symptom

Con una emisora o un episodio sonando en el móvil, al elegir el Chromecast la sesión se establece,
pero el receptor no recibe ningún medio y queda en silencio. Lo esperado (spec 011, FR-004 y
SC-002) es que la reproducción actual pase al receptor en menos de 5 s.

## Reproduction

Deducida del código; **pendiente de confirmar en el móvil** (ver Evidence).

1. Reproducir una emisora en el móvil.
2. Pulsar el botón de Cast y elegir «Dormitorio principal».
3. La sesión conecta y se abre el Default Media Receiver, sin audio.
4. Contraste: con la sesión ya conectada, pulsar play en una emisora **sí** debería enviarla.

## Evidence

**Receptor (comprobado).** Se le enviaron `LOAD` CASTV2 directos desde un PC de la LAN, con el
Default Media Receiver (`CC1AD845`), la URL pública y el MIME que calcula la app. Las 9 fuentes de
muestra llegaron a `PLAYING` con la posición avanzando:

| Fuente | Resultado |
|--------|-----------|
| MP3 HTTPS (LOS40 Classic) | suena en ~2 s |
| MP3 HTTP con puerto (1000 HITS 80s) | suena en ~1 s |
| MP3 HTTP (Cadena 100) | suena, pero tras ~9 s de búfer |
| MP3 HTTP 56 kbps (esRadio) | suena, pero tras ~7 s de búfer |
| AAC declarado como `audio/mpeg` (Flaix FM, Catalunya Informació) | suena en ~4–5 s |
| HLS (RNE, Rock FM, Onda Cero Málaga) | suena en ~1–6 s |

- Quedan descartados como causa general, en esta muestra: dispositivo, red, HTTP en claro, HLS y MIME.
- Cadena 100 tardó lo mismo con `streamType` `LIVE` que con `BUFFERED`: cambiarlo no aporta nada.
- Las emisoras son una muestra pública de Radio Browser, no necesariamente las del usuario.
- El receptor se silenció durante la prueba y después se restauró (volumen 0,55, sin silenciar).

**App (solo análisis de código).** El móvil USB aparecía como `unauthorized` en adb durante toda la
investigación, así que no hay logcat. No se usó el emulador.

## Suspected Code Paths

- `app/src/main/java/com/izquierdojl/tolocharadio/cast/CastPlayerManager.kt` — `onSessionStarted()`
  llama a `createCastPlayer()`, que crea el `CastPlayer` vacío, cambia el player de la `MediaSession`
  y pide foco de audio, pero **no carga ningún medio**.
- `app/src/main/java/com/izquierdojl/tolocharadio/feature/player/PlayerViewModel.kt` —
  `startSource()` contiene la única llamada a `connectToStation()`, y solo se alcanza desde `play()`.
  `observeCastReconnection()` reenvía únicamente si hay `lostStation` (bug 0032).
- `app/src/main/java/com/izquierdojl/tolocharadio/domain/podcasts/EpisodePlaybackController.kt` — el
  `init` observa `connectionState` solo para volver a local; no contempla la conexión a mitad de un
  episodio. `connectToEpisode()` solo se llama desde `play()`.
- `app/src/main/java/com/izquierdojl/tolocharadio/feature/player/PlayerViewModel.kt:onCleared()` —
  llama a `castPlayerManager.release()` sobre un `@Singleton` (causa secundaria).
- `app/src/main/java/com/izquierdojl/tolocharadio/feature/player/PlayerUi.kt` — con Cast conectado,
  el estado remoto `Idle` oculta el mini-player.

## Root Cause Hypothesis

**Causa principal. Confianza: alta en el defecto; media en que sea el caso exacto del usuario**, que
no indicó si conecta antes o después de dar al play. La transferencia de FR-004 no está implementada,
aunque las tareas T007/T010 de la spec 011 figuran como hechas. Al conectar:

1. El `CastPlayer` nace sin cola y nadie le envía la emisora ni el episodio activos.
2. `requestAudioFocus()` pide `AUDIOFOCUS_GAIN`; el `ExoPlayer` local gestiona su propio foco
   (`HANDLE_AUDIO_FOCUS = true`) y previsiblemente se pausa: se callan móvil y receptor.
3. El `CastPlayer` está en `STATE_IDLE`, que se traduce a `PlayerState.Idle`: el mini-player
   desaparece y `toggle()` no hace nada en ese estado. No se muestra ningún error.

**Causa secundaria. Confianza: alta en el código, sin reproducir.** Si la Activity se destruye y el
proceso sobrevive (p. ej. por el servicio de reproducción), `release()` retira el listener de sesión,
libera el player y anula `castContext`, y nada los vuelve a inicializar. Además `_connectionState` no
se restablece. Hasta que muera el proceso:

- si había sesión, `isCastConnected` sigue en `true` con `castPlayer == null`, y
  `connectToStation()` retorna **en silencio**;
- si no la había, una conexión nueva no se detecta y el audio sigue en el móvil.

## Proposed Remediation

**Preferred**: transferir explícitamente al conectar.

1. **Radio**: al pasar a `CONNECTED` con una emisora activa en `PLAYING` o `BUFFERING`, resolver el
   precheck `playable` (FR-005), detener el motor local y llamar a `connectToStation()`. Capturar el
   estado **antes** de pedir el foco de audio, que puede pausar el player local. Debe vivir en un
   componente de ámbito de proceso, no en el ViewModel, para funcionar sin Activity.
2. **Episodio**: en `EpisodePlaybackController`, al conectar con `State.Active` y `casting = false`,
   llamar a `connectToEpisode()` con la posición local capturada, cambiar el listener y marcar
   `casting = true`. Si estaba en pausa, cargar sin autoplay.
3. **Reanudación de sesión**: en `onSessionResumed` no recargar si el receptor ya tiene medio.
4. **Ciclo de vida**: quitar `castPlayerManager.release()` de `PlayerViewModel.onCleared()`; el
   singleton vive lo que el proceso.
5. **Diagnóstico**: registrar los retornos tempranos de `connectToStation()`/`connectToEpisode()` sin
   URL ni PII, y mostrar «Cargando…» desde que se envía el medio, porque algunas emisoras tardan ~9 s.

**Alternativas**:
- `CastPlayer.Builder` de Media3 con player local, que incorpora un `TransferCallback`: menos código
  propio, pero los `MediaItem` difieren (local: proxy con Bearer; Cast: URL pública) y choca con
  `PlaybackEngine`, que intercambia el `ExoPlayer`. Refactor grande.
- Pedir al usuario que vuelva a pulsar play tras conectar: no cumple FR-004.

**Files likely to change**:
- `app/src/main/java/com/izquierdojl/tolocharadio/cast/CastPlayerManager.kt`
- `app/src/main/java/com/izquierdojl/tolocharadio/feature/player/PlayerViewModel.kt`
- `app/src/main/java/com/izquierdojl/tolocharadio/domain/podcasts/EpisodePlaybackController.kt`
- `app/src/test/java/com/izquierdojl/tolocharadio/feature/player/PlayerViewModelTest.kt`
- `app/src/test/java/com/izquierdojl/tolocharadio/domain/podcasts/EpisodePlaybackControllerTest.kt`
- Test nuevo del componente que decida la transferencia

**Tests to add or update** (Red-Green):
- Conectar con una emisora sonando la envía a Cast exactamente una vez y detiene el motor local.
- Conectar sin nada activo, o con la radio en pausa, no envía nada.
- Una emisora no reproducible no se envía y muestra el error.
- Conectar a mitad de un episodio lo envía con su posición y su estado de pausa.
- Reanudar la sesión con medio remoto cargado no lo recarga.
- `onCleared()` no libera el gestor de Cast.

## Risks & Considerations

- **Doble carga**: `observeCastReconnection()` (0032) ya llama a `play()` al reconectar; debe unificarse
  con la transferencia nueva.
- **Audio duplicado** (0031): detener el player local antes de enviar, sin alterar la política de
  vuelta a local, que depende de `activeStationHolder.playerState`.
- **Bucle de eventos en episodios**: la pérdida de foco marca el episodio en pausa; el orden importa.
- **Seguridad**: Cast sigue usando la URL pública o firmada, nunca `Authorization`. Si a una emisora le
  falta `url`, `castUriFor()` cae al proxy y el receptor recibirá 401.
- **SC-002**: el búfer inicial de algunas emisoras supera los 5 s aunque la transferencia funcione.
- **Cobertura**: `CastPlayerManager` no tiene tests propios; los existentes lo simulan.

## Open Questions

- [NEEDS CLARIFICATION: ¿se conecta con la emisora ya sonando, o se pulsa play después de conectar?
  Si falla también en el segundo caso, apunta a la causa secundaria o a la emisora concreta.]
- [NEEDS CLARIFICATION: ¿qué emisora o episodio se estaba usando?]
- [NEEDS CLARIFICATION: confirmar en el móvil con logcat cuando se autorice la depuración USB.]
