# Bug Verification: Transferir a Chromecast la reproducción en curso

- **Slug**: 0073-izquierdojl-20261225-cast-no-transfiere-reproduccion
- **Tested**: 2026-12-25
- **Assessment**: ./assessment.md
- **Fix**: ./fix.md
- **Result**: verified

## Summary

El fallo se reprodujo con la versión instalada (1.38.1) en un móvil real (M2101K7AG, Android 17) contra
«Dormitorio principal», con radio y con podcast. Con la versión corregida, los mismos pasos transfieren
la reproducción al receptor y suena. No se han detectado regresiones en las pruebas realizadas.

## Checks Performed

| Check | Command / Action | Result | Notes |
|-------|------------------|--------|-------|
| Reproducción previa, radio (1.38.1) | RNE Radio 5 sonando → conectar | reproducido | Receptor abierto sin medio; app en `NONE`; desaparece el mini-player. |
| Reproducción previa, podcast (1.38.1) | Episodio en 13:11 → conectar | reproducido | Receptor sin medio; app en pausa en 13:23. |
| Contraste (1.38.1) | Conectar → pulsar play en la emisora | suena | El receptor recibe la URL pública; «En directo · Dormitorio principal». |
| Desconexión (1.38.1) | Detener envío | pass | La radio vuelve a sonar en el móvil. |
| Reproduction (post-fix), radio | RNE Radio 5 sonando → conectar | pass | `PLAYING` en el receptor ~10 s después de elegirlo; «En directo · Dormitorio principal». |
| Reproduction (post-fix), podcast | Episodio en 13:25 → conectar | pass | Continúa en el receptor; 13:36 en la primera lectura. |
| Podcast en pausa | Conectar en 13:45 → play | pass | Queda en `PAUSED` a 825,3 s y reanuda con play. |
| Episodio descargado | Descargar, reproducir en local → conectar | pass | Pide la URL firmada y continúa en 14:59. |
| Controles en Cast | Pausar; elegir otra emisora desde la pausa | pass | La nueva emisora arranca sola. |
| Desconexión | Detener envío con radio y con podcast en pausa | pass | La radio vuelve al móvil; el podcast, en pausa y en su posición. |
| Reapertura | Eliminar la tarea mientras emite, reabrir, otra emisora, desconectar y reconectar | pass | Mismo proceso; sigue sonando y acepta contenido nuevo. |
| Equivalente automatizado, episodio | `EpisodePlaybackControllerTest` | pass | 19 tests. El de conectar a mitad de episodio falló antes del fix. |
| Equivalente automatizado, radio | `CastHandoffControllerTest`, `CastHandoffPolicyTest` | pass | 4 + 4 tests, con `CastPlayerManager` simulado. Sin rojo previo: las clases son nuevas. |
| Otros tests actualizados | `ResolveEpisodePlaybackUseCaseTest`, `PlayerViewModelTest` | pass | 4 + 40 tests. |
| Regression suite | `./gradlew testDebugUnitTest --rerun` | pass | 1218 tests, 0 fallos. |
| Lint / type-check | `./gradlew detekt ktlintCheck lintDebug assembleDebug` | pass | Mismo código que en el fix: resultados `up-to-date`. |
| Arranque de la app | Emulador API 37 (durante el fix) | pass | Arranca y crea `RadioPlaybackService`. Sin receptor. |
| Receptor real | `LOAD` CASTV2 directos desde el PC (durante assess/fix) | pass | Suena con `autoplay=true`. No pasa por la app. |
| Receptor accesible hoy | `GET_STATUS` CASTV2 | pass | Libre, volumen 0,55, sin silenciar. |
| Tests instrumentados | `./gradlew connectedDebugAndroidTest` | not-run | No cubren Cast. |

## Output Excerpts

```
# 1.38.1, tras conectar con la emisora sonando
media VACÍO · sesión local state=NONE(0)
# corregida, mismos pasos
media PLAYING …/crtve/rne5/main/mp3/128/stream.mp3 · state=PLAYING(3)
media PLAYING …/podcasts/episodes/…/stream · 816.7 s
total 1218 fallos 0
```

El estado del receptor se leyó por CASTV2 desde un PC de la LAN, no solo en la interfaz de la app. Se probó
una compilación de depuración con otro `applicationId`, instalada junto a la app de release.

## Residual Risks

- No probado: pérdida de Wi-Fi, reanudación de sesión, el aviso a los 30 s ni una emisora no reproducible
  al conectar.
- Tras una breve arrancada, el receptor puede seguir llenando el búfer mientras la app ya muestra «En
  directo». La emisora probada tardó ~10 s, por encima de los 5 s de SC-002.
- Un episodio cuya carga falle en el receptor sigue sin mostrar error.
- `CastPlayerManager` sigue sin tests propios.
- No probada la compilación de release (minificada).

## Hallazgo ajeno a este bug

En una instalación nueva, tras añadir el primer servidor, la app siguió consultando la URL de ejemplo
(`radio.ejemplo.com`) y mostró «Sin conexión a internet» hasta reiniciarla. Se vio una vez, en una
compilación local sin `tolocha.baseUrl`; no se ha investigado.

## Recommendation

Cerrar el bug: verificado de extremo a extremo en móvil y receptor reales. Conviene una comprobación
rápida con el APK de release antes de publicar.
