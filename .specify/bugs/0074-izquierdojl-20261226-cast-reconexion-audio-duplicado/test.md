# Bug Verification: audio duplicado y cola parada al emitir en Chromecast

- **Slug**: 0074-izquierdojl-20261226-cast-reconexion-audio-duplicado
- **Tested**: 2026-12-26
- **Assessment**: ./assessment.md
- **Fix**: ./fix.md
- **Result**: partial

## Summary

Un episodio emitido 19 min con la pantalla apagada y sin USB no se cortó ni sonó en el móvil. La cola pasó sola al siguiente episodio con la pantalla apagada, pero ese cambio deja la app sin servicio en primer plano ni notificación. Faltan por probar la radio en emisión larga y un corte real de la conexión.

## Checks Performed

| Check | Command / Action | Result | Notes |
|-------|------------------|--------|-------|
| Reproducción con episodio | Emisión manual al Chromecast «Dormitorio», 18:09:30-18:28:38 | pass | Versión `.bug0074` del commit `e25ad23`, Xiaomi M2101K7AG, Android 17 |
| Avance de la cola en Cast | Prueba manual, 18:32:33-18:37:19 | pass | Un cambio automático a las 18:35:51 con la pantalla apagada; el siguiente sonó 2 s después |
| Primer plano tras el cambio de episodio | Registro de la misma prueba | fail | Servicio y notificación retirados a las 18:35:51; Android rechaza recuperarlos |
| Radio en Cast | Prueba manual, 18:31:12-18:32:32 | not-run | Solo 80 s y con la pantalla encendida: no ejercita el fallo |
| Suspensión real (Wi-Fi) | Prueba manual | not-run | No hubo ninguna suspensión; esa ruta solo está cubierta por tests |
| Tests, regresión y análisis | `./gradlew assembleDebug testDebugUnitTest detekt ktlintCheck lintDebug` | pass | 1247 tests, 0 fallos, con la segunda corrección incluida |

## Output Excerpts

- `WakeLock` `tolocharadio:cast` retenido durante la emisión y soltado a las 18:29:08, 30 s después de la pausa.
- CPU dormida: 0 veces durante la emisión, con `device_idle=full` desde las 18:12:29. En el fallo original durmió 28 s seguidos antes del corte.
- Audio de la app en el móvil: ninguno. Sesiones suspendidas o terminadas: ninguna.
- Posición continua de 73 s a 1207 s; 49 respuestas del servidor, todas 200, con renovación de sesión a las 18:22.
- El final de esa emisión fue voluntario: pausa y parada desde la notificación.
- Cola: el primer episodio salió de la cola del servidor a las 18:35:51 y el segundo avanzó hasta 86 s sin saltos ni audio en el móvil.
- `18:35:53.060 Background started FGS: Disallowed [... uidState: SVC; BFGS denied: true ...]` y `startForegroundService() not allowed`, dos veces. El primer plano no volvió hasta las 18:37:19, con la app abierta.

## Residual Risks

- **Corregido, pendiente de repetir en dispositivo** (`CastRelayHold`, ver `fix.md`): al cargar el episodio siguiente, la línea de tiempo del receptor queda vacía unos 2 s, Media3 retira la notificación y el primer plano, y con la app en segundo plano Android no deja recuperarlos. La reproducción siguió 83 s así, pero el sistema puede cerrar la app y la cola se pararía.
- El `WakeLock` evitó el corte, así que no se ha visto en dispositivo qué ocurre si aun así se suspende la sesión.
- Consumo de batería al emitir durante horas sin medir.

## Recommendation

Hold: el síntoma original no se reproduce con episodios y la cola avanza, pero falta comprobar en dispositivo que el servicio sigue en primer plano al cambiar de episodio. Repetir la cola con tres episodios y la pantalla apagada, una emisora más de 15 min y un corte de Wi-Fi de unos 30 s.
